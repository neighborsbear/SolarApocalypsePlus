package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 시야 맨 바깥 청크에서 떨어지는 블록을 엔티티 없이 바로 바닥에 놓는다.
 * 그 청크들은 블록은 변하지만 엔티티는 움직이지 않아서, 낙하 엔티티가 공중에 멈춘 채 수만 개까지 쌓인다.
 */
public final class InstantFall {
    private InstantFall() {
    }

    /**
     * 새 낙하 엔티티가 월드에 들어오기 직전에 부른다 (원래 자리의 블록은 이미 지워져 있다).
     * true 면 여기서 처리했으므로 엔티티를 넣지 않는다.
     */
    public static boolean handle(ServerLevel level, FallingBlockEntity entity) {
        BlockState state = entity.getBlockState();
        boolean dripstone = state.is(Blocks.POINTED_DRIPSTONE);
        // 블록 엔티티 자료가 든 것과 다른 모드의 특별한 낙하 블록은 건드리지 않는다
        if ((!dripstone && !(state.getBlock() instanceof FallingBlock)) || entity.blockData != null
                || !changing(level) || level.isPositionEntityTicking(entity.blockPosition())) {
            return false;
        }
        // 뾰족한 점적석은 떨어지면 부서지므로 놓지 않는다
        if (!dripstone) {
            land(level, entity.blockPosition(), state);
        }
        return true;
    }

    /** 이 모드가 지금 이 차원의 블록을 바꾸고 있는가. */
    private static boolean changing(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (PlanetClimate.blockPlanet(level) == null || ApocalypseData.get(server).isRestored()) {
            return false;
        }
        Stage stage = PlanetClimate.blockStage(level, Apocalypse.current(server).stage());
        return stage != null && BlockSampler.minY(stage) < BlockSampler.OFF;
    }

    /** 바닥까지 내려가 놓는다. 월드 아래로 빠지거나, 바닥이 꽉 찬 높이가 아니면(횃불·반 블록 등) 사라진다. */
    private static void land(ServerLevel level, BlockPos start, BlockState state) {
        BlockPos.MutableBlockPos below = start.mutable().move(Direction.DOWN);
        BlockState floor = level.getBlockState(below);
        while (FallingBlock.isFree(floor)) {
            if (level.isOutsideBuildHeight(below)) {
                return;
            }
            below.move(Direction.DOWN);
            floor = level.getBlockState(below);
        }
        BlockPos pos = below.above();
        if (floor.getCollisionShape(level, below).max(Direction.Axis.Y) >= 1
                && level.getBlockState(pos).canBeReplaced()) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
        }
    }
}
