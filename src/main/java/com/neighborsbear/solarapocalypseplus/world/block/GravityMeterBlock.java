package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.world.block.entity.GravityMeterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 중력 측정기 (엔딩 장치, 22-3). 오버월드 최심층에서 지구 좌표를 만든다. 동작은 GravityMeterBlockEntity. */
public class GravityMeterBlock extends EndingDeviceBlock {
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GravityMeterBlockEntity(pos, state);
    }
}
