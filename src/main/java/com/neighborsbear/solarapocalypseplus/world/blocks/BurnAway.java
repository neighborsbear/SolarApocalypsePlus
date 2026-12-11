package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongComparator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * 일괄 소멸: 라스트부터(설정) 하늘 아래 발화 검사에 걸린 불에 타는 블록은 불이 붙는 대신,
 * 그 블록과 맞닿은(대각선 포함) 불에 타는 블록을 모두 찾아 한꺼번에 공기로 만든다. 아이템은 떨어지지 않는다.
 * 나무 한 그루, 맞닿은 옆 나무, 나무 집이 통째로 사라진다. 서버 스레드에서만.
 */
public final class BurnAway {
    public static final int DEFAULT_MAX_BLOCKS = 4096;

    private static volatile Stage startStage = Stage.LAST;
    private static volatile int maxBlocks = DEFAULT_MAX_BLOCKS;

    private BurnAway() {
    }

    public static void configure(Stage newStart, int newMax) {
        startStage = newStart;
        maxBlocks = newMax;
    }

    /** 이 단계에서 일괄 소멸이 켜져 있는가. */
    public static boolean active(int stage) {
        return maxBlocks > 0 && stage >= startStage.ordinal();
    }

    /**
     * start 와 맞닿은 불에 타는 블록을 모두(최대 maxBlocks) 지운다. 단계별 시작 높이 아래로는 퍼지지 않고,
     * 로드되지 않은 청크는 건너뛴다. 남은 것은 다음 검사 때 이어서 지워진다. 지웠으면 true.
     */
    public static boolean consume(ServerLevel level, BlockPos start, int stageMinY) {
        int limit = maxBlocks;
        if (limit <= 0 || !BlockSampler.burnable(level, start, level.getBlockState(start))) {
            return false;
        }
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongArrayList found = new LongArrayList();
        seen.add(start.asLong());
        queue.enqueue(start.asLong());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty() && found.size() < limit) {
            long packed = queue.dequeueLong();
            found.add(packed);
            pos.set(packed);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        near.setWithOffset(pos, dx, dy, dz);
                        if (near.getY() < stageMinY || near.getY() < level.getMinBuildHeight()
                                || near.getY() >= level.getMaxBuildHeight()) {
                            continue;
                        }
                        long key = near.asLong();
                        if (!seen.add(key) || !level.hasChunkAt(near)) {
                            continue;
                        }
                        if (BlockSampler.burnable(level, near, level.getBlockState(near))) {
                            queue.enqueue(key);
                        }
                    }
                }
            }
        }
        // 위에서부터 지워서 아래 블록을 지울 때 위의 받침 검사가 덜 일어나게 한다
        found.sort((LongComparator) (a, b) -> Integer.compare(BlockPos.getY(b), BlockPos.getY(a)));
        for (int i = 0; i < found.size(); i++) {
            pos.set(found.getLong(i));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return !found.isEmpty();
    }
}
