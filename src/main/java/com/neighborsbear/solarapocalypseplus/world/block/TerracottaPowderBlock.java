package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** 테라코타 가루: 부서진 테라코타가 더 갈라져 남은 가루. 모래처럼 떨어진다. */
public class TerracottaPowderBlock extends FallingBlock {
    public TerracottaPowderBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .strength(0.5F)
                .sound(SoundType.SAND));
    }
}
