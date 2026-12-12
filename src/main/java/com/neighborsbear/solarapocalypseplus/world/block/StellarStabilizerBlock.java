package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.world.block.entity.StellarStabilizerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 항성 안정화 장치 (엔딩 장치, 22-5). 오버월드 밖에서 충전을 마치면 복원 상태가 된다. 동작은 StellarStabilizerBlockEntity. */
public class StellarStabilizerBlock extends EndingDeviceBlock {
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StellarStabilizerBlockEntity(pos, state);
    }
}
