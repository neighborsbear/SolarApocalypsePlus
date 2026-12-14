package com.neighborsbear.solarapocalypseplus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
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
import java.util.Set;

/**
 * 네더·엔드 차단: 닫힌 차원으로 들어가는 이동을 막고, 그 차원문을 깨뜨린다 (엔드 포털 틀의 눈도 빠진다).
 * 닫힌 차원에서 나오는 이동은 막지 않는다. 복원되면 다시 열린다. 서버 스레드에서만 호출.
 */
public final class DimensionLock {
    /** 지울 차원문 블록의 최대 개수 (바닐라 네더 차원문 최대 21×21) */
    private static final int MAX_PORTAL_BLOCKS = 21 * 21;
    /** 엔드 포털 블록에서 틀을 찾는 거리 */
    private static final int FRAME_RANGE = 2;

    private static volatile boolean netherEnabled = false;
    private static volatile boolean endEnabled = false;

    private DimensionLock() {
    }

    public static void configure(boolean nether, boolean end) {
        netherEnabled = nether;
        endEnabled = end;
    }

    /** 이 차원으로 들어가는 것이 막혀 있는가. */
    public static boolean isClosed(MinecraftServer server, ResourceKey<Level> dimension) {
        if (ApocalypseData.get(server).isRestored()) {
            return false;
        }
        return (dimension == Level.NETHER && !netherEnabled) || (dimension == Level.END && !endEnabled);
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
