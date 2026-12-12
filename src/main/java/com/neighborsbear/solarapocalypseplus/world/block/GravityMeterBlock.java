package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.world.block.entity.CoordinateDeviceBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.GravityMeterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 중력 측정기 (엔딩 장치, 22-3). 오버월드 최심층에서 지구 좌표를 만든다. 동작은 GravityMeterBlockEntity. */
public class GravityMeterBlock extends CoordinateDeviceBlock {
    @Override
    protected BlockEntityType<? extends CoordinateDeviceBlockEntity> blockEntityType() {
        return ModBlockEntities.GRAVITY_METER.get();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GravityMeterBlockEntity(pos, state);
    }
}
