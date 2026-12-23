package com.neighborsbear.solarapocalypseplus.world.block;

import org.jetbrains.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 증기: 물이 증발한 자리에 남는 보이지 않는 블록.
 * 공기처럼 동작하지만(충돌·선택 없음, 빛 통과, 블록을 놓을 수 있음) 물이 흘러들어 올 수 없다.
 * 바닐라 FlowingFluid 는 LiquidBlockContainer 가 canPlaceLiquid 를 거부하면 그 칸으로 흐르지 않는다.
 * 그래서 남은 물 옆의 증발 자리가 보이지 않는 벽이 되어, 흐르는 물이 연쇄로 퍼지는 것을 막는다.
 * 무작위 틱에 옆(동서남북)과 위에 물이 없으면 공기가 된다. 증발이 진행 중인 경계에만 남는다.
 */
public class SteamBlock extends Block implements LiquidBlockContainer {
    private static final Direction[] WATER_SIDES = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP
    };

    public SteamBlock() {
        super(Properties.of()
                .air()
                .replaceable()
                .noCollission()
                .noLootTable()
                .noOcclusion()
                .randomTicks()
                .pushReaction(PushReaction.DESTROY));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** 흐르는 물이 들어올 수 없다. */
    @Override
    public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    /** 양동이로 붓는 경우: 바닐라 양동이는 이 메서드를 부르므로, 물을 그대로 놓아 양동이 물이 사라지지 않게 한다. */
    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        level.setBlock(pos, fluid.createLegacyBlock(), Block.UPDATE_ALL);
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!touchesWater(level, pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** 옆(동서남북)이나 위에 물이 있는가. 아래 물은 위로 흐르지 않으므로 보지 않는다. */
    public static boolean touchesWater(LevelAccessor level, BlockPos pos) {
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (Direction dir : WATER_SIDES) {
            near.setWithOffset(pos, dir);
            if (level.hasChunkAt(near) && level.getFluidState(near).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }
}
