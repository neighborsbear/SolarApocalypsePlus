package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.world.gen.PreviewChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 받침 재검사 목록. 이웃 갱신 없이 블록을 바꾼 곳(물 증발, 새 청크 생성·로드)에서 위쪽 위치를 넣어 두면,
 * 서버 틱에서 주변 청크가 로드된 위치부터 꺼내 더 버틸 수 없는 블록(받침 잃은 사탕수수·선인장·식물 등)을
 * 아이템을 떨어뜨리며 부순다 (뾰족한 점적석은 아이템 없이). 생성 작업 스레드에서도 넣을 수 있다 (동시성 큐).
 * 위치마다 차원을 기억해, 그 차원의 틱에서만 꺼내 검사한다 (39-3: 행성에서도 블록이 바뀜).
 */
public final class SupportCheck {
    /** 목록 상한. 넘치면 새 위치는 버린다. */
    private static final int MAX = 65536;
    /** 주변 청크가 로드되지 않은 위치를 다시 넣는 최대 횟수 (틱마다 한 번, 약 10초) */
    private static final int MAX_TRIES = 200;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private record Entry(ResourceKey<Level> dimension, long pos, int tries) {
    }

    private static final ConcurrentLinkedQueue<Entry> QUEUE = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger SIZE = new AtomicInteger();

    private SupportCheck() {
    }

    private static void add(ResourceKey<Level> dimension, long pos, int tries) {
        if (SIZE.get() >= MAX) {
            return;
        }
        SIZE.incrementAndGet();
        QUEUE.add(new Entry(dimension, pos, tries));
    }

    /** getter 의 차원. 월드나 로드된 청크가 아니면(새 청크 생성 중, 오버월드만) 오버월드. */
    private static ResourceKey<Level> dimensionOf(BlockGetter getter) {
        if (getter instanceof Level level) {
            return level.dimension();
        }
        if (getter instanceof LevelChunk chunk) {
            return chunk.getLevel().dimension();
        }
        return Level.OVERWORLD;
    }

    /**
     * pos 의 블록이 바뀌었다: 바로 위를 다시 검사한다. 물이 사라졌으면(water) 옆 칸들의 위도 (사탕수수는 옆에 물이 필요).
     * getter 로 pos 와 같은 청크 안의 위치를 미리 보고, 비었거나 유체거나 꽉 찬 블록(돌 등)이면 넣지 않는다.
     */
    public static void changed(BlockGetter getter, BlockPos pos, boolean water) {
        // 미리보기용 청크: 월드의 같은 위치와 상관없다
        if (getter instanceof PreviewChunk) {
            return;
        }
        offer(getter, pos, pos.above());
        if (water) {
            for (Direction dir : HORIZONTAL) {
                offer(getter, pos, pos.relative(dir).above());
            }
        }
    }

    private static void offer(BlockGetter getter, BlockPos origin, BlockPos pos) {
        if ((pos.getX() >> 4) == (origin.getX() >> 4) && (pos.getZ() >> 4) == (origin.getZ() >> 4)) {
            BlockState state = getter.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.isSolidRender(getter, pos)) {
                return;
            }
        }
        add(dimensionOf(getter), pos.asLong(), 0);
    }

    /** 서버 스레드에서 틱마다 호출. 지금 들어 있는 만큼만 꺼낸다. 시간 예산을 다 쓰면 멈춘다. */
    static void process(ServerLevel level) {
        int count = SIZE.get();
        BlockPos.MutableBlockPos from = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos to = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            if ((i & 31) == 0 && BlockSampler.outOfTime()) {
                return;
            }
            Entry entry = QUEUE.poll();
            if (entry == null) {
                return;
            }
            SIZE.decrementAndGet();
            if (entry.dimension() != level.dimension()) {
                // 다른 차원의 위치는 그 차원의 틱에서 (횟수는 그대로)
                add(entry.dimension(), entry.pos(), entry.tries());
                continue;
            }
            BlockPos pos = BlockPos.of(entry.pos());
            from.setWithOffset(pos, -1, -1, -1);
            to.setWithOffset(pos, 1, 1, 1);
            if (!level.hasChunksAt(from, to)) {
                if (entry.tries() < MAX_TRIES) {
                    add(entry.dimension(), entry.pos(), entry.tries() + 1);
                }
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getFluidState().isEmpty() && !state.canSurvive(level, pos)) {
                // 뾰족한 점적석은 아이템 없이 (동굴이 무너질 때 수천 개가 쌓이지 않게)
                level.destroyBlock(pos, !state.is(Blocks.POINTED_DRIPSTONE));
            }
        }
    }
}
