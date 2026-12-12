package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.world.block.entity.SunObserverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 태양 관측기 (엔딩 장치, 22-2). 낮 동안 태양을 추적해 태양 좌표를 만든다. 동작은 SunObserverBlockEntity. */
public class SunObserverBlock extends EndingDeviceBlock {
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SunObserverBlockEntity(pos, state);
    }
}
