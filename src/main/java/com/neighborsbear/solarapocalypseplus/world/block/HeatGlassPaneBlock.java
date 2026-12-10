package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 차열 판유리: 차열 유리처럼 하늘빛을 1 줄인다. */
public class HeatGlassPaneBlock extends IronBarsBlock {
    public HeatGlassPaneBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }
}
