package com.neighborsbear.solarapocalypseplus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 네더·엔드 차단: 닫힌 차원으로 들어가는 이동을 막고, 그 차원문을 깨뜨린다 (엔드 포털 틀의 눈도 빠진다).
 * 닫힌 차원에서 나오는 이동은 막지 않는다. 복원되면 다시 열린다. 서버 스레드에서만 호출.
 * 삼켜진 행성: 적색거성에 삼켜진 차원(기본 Ad Astra 수성 1단계부터, 금성 2단계부터)은 들어갈 수 없고,
 * 그 안에 있으면 무엇을 해도 타 죽는다 (HeatSystem). 복원되면 다시 열린다.
 */
public final class DimensionLock {
    /** 지울 차원문 블록의 최대 개수 (바닐라 네더 차원문 최대 21×21) */
    private static final int MAX_PORTAL_BLOCKS = 21 * 21;
    /** 엔드 포털 블록에서 틀을 찾는 거리 */
    private static final int FRAME_RANGE = 2;

    private static volatile boolean netherEnabled = false;
    private static volatile boolean endEnabled = false;
    /** 삼켜지는 차원과 그 시작 단계 */
    private static volatile Map<ResourceLocation, Stage> engulfed = Map.of();

    private DimensionLock() {
    }

    public static void configure(boolean nether, boolean end) {
        netherEnabled = nether;
        endEnabled = end;
    }

    public static void configureEngulfed(Map<ResourceLocation, Stage> dimensions) {
        engulfed = Map.copyOf(dimensions);
    }

    /** 이 차원으로 들어가는 것이 막혀 있는가. */
    public static boolean isClosed(MinecraftServer server, ResourceKey<Level> dimension) {
        if (ApocalypseData.get(server).isRestored()) {
            return false;
        }
        return (dimension == Level.NETHER && !netherEnabled) || (dimension == Level.END && !endEnabled)
                || isEngulfed(server, dimension);
    }

    /** 지금 삼켜져 있는 차원 모두 (클라이언트 경고용, SkyPacket). */
    public static java.util.List<ResourceLocation> engulfedNow(MinecraftServer server) {
        if (engulfed.isEmpty() || ApocalypseData.get(server).isRestored()) {
            return java.util.List.of();
        }
        int stage = Apocalypse.current(server).stage().ordinal();
        java.util.List<ResourceLocation> list = new java.util.ArrayList<>();
        engulfed.forEach((id, start) -> {
            if (stage >= start.ordinal()) {
                list.add(id);
            }
        });
        list.sort(null);
        return list;
    }

    /** 이 차원이 지금 적색거성에 삼켜져 있는가 (시작 단계 이상, 복원 전). */
    public static boolean isEngulfed(MinecraftServer server, ResourceKey<Level> dimension) {
        Stage start = engulfed.get(dimension.location());
        if (start == null || ApocalypseData.get(server).isRestored()) {
            return false;
        }
        return Apocalypse.current(server).stage().ordinal() >= start.ordinal();
    }

    /** 막힌 이동: 엔티티가 서 있던 차원문을 지운다. 지웠으면 true. */
    public static boolean erasePortalAt(Entity entity) {
        Level level = entity.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos min = BlockPos.containing(entity.getBoundingBox().minX - 1, entity.getBoundingBox().minY - 1,
                entity.getBoundingBox().minZ - 1);
        BlockPos max = BlockPos.containing(entity.getBoundingBox().maxX + 1, entity.getBoundingBox().maxY + 1,
                entity.getBoundingBox().maxZ + 1);
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL)) {
                        erasePortal(level, pos.immutable(), state.getBlock());
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 이어진 차원문 블록을 모두 깨뜨린다 (깨지는 입자·소리). 엔드 포털이면 둘레 틀의 눈을 빼서 떨어뜨린다. */
    private static void erasePortal(Level level, BlockPos start, Block portal) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty() && seen.size() <= MAX_PORTAL_BLOCKS) {
            BlockPos pos = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!seen.contains(next) && level.getBlockState(next).is(portal)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        int id = Block.getId(portal.defaultBlockState());
        for (BlockPos pos : seen) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, id);
        }
        if (portal == Blocks.END_PORTAL) {
            for (BlockPos pos : seen) {
                removeEyesAround(level, pos);
            }
        }
    }

    private static void removeEyesAround(Level level, BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-FRAME_RANGE, 0, -FRAME_RANGE),
                center.offset(FRAME_RANGE, 0, FRAME_RANGE))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.END_PORTAL_FRAME) && state.getValue(EndPortalFrameBlock.HAS_EYE)) {
                level.setBlock(pos, state.setValue(EndPortalFrameBlock.HAS_EYE, false), Block.UPDATE_ALL);
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        new ItemStack(Items.ENDER_EYE));
            }
        }
    }
}
