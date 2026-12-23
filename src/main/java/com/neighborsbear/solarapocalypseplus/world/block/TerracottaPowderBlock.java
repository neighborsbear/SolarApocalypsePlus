package com.neighborsbear.solarapocalypseplus.world.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** 테라코타 가루: 부서진 테라코타가 더 갈라져 남은 가루. 모래처럼 떨어진다. */
public class TerracottaPowderBlock extends FallingBlock {
    public TerracottaPowderBlock() {
        this(MapColor.COLOR_ORANGE);
    }

    /** 색 테라코타 가루: 지도 색은 원래 테라코타와 같다. */
    public TerracottaPowderBlock(MapColor mapColor) {
        super(Properties.of()
                .mapColor(mapColor)
                .strength(0.5F)
                .sound(SoundType.SAND));
    }

    @Override
    protected MapCodec<TerracottaPowderBlock> codec() {
        return MapCodec.unit(this);
    }
}
