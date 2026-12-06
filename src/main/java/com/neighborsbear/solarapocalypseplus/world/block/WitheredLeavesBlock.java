package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * 시든 잎: 통과할 수 있고 불이 아주 잘 붙는다.
 * 기본 상태를 persistent=true 로 두어, 규칙으로 바뀐 뒤 저절로 사라지지(잎 소멸) 않게 한다.
 */
public class WitheredLeavesBlock extends LeavesBlock {
    public WitheredLeavesBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .strength(0.2F)
                .sound(SoundType.GRASS)
                .noCollission()
                .noOcclusion()
                .ignitedByLava()
                .isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false));
        registerDefaultState(stateDefinition.any()
                .setValue(DISTANCE, 7)
                .setValue(PERSISTENT, true)
                .setValue(WATERLOGGED, false));
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}