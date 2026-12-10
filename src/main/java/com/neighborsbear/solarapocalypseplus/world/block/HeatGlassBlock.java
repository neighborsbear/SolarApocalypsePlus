package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 차열 유리: 하늘빛을 1 줄여(15 → 14) 그 아래를 하늘에 드러난 것으로 치지 않게 한다 (바닐라 canSeeSky 기준).
 * 노출면 블록 변화·햇빛 물 증발은 SunShield가 지붕 태그(sun_shields)로 막는다.
 */
public class HeatGlassBlock extends AbstractGlassBlock {
    public HeatGlassBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }
}
