package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.world.block.entity.SolarCollectorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 태양 집열기 (엔딩 장치, 22-4). 낮 동안 태양 전지를 충전한다. 동작은 SolarCollectorBlockEntity. */
public class SolarCollectorBlock extends EndingDeviceBlock {
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarCollectorBlockEntity(pos, state);
    }
}
