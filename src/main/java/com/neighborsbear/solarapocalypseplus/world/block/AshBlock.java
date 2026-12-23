package com.neighborsbear.solarapocalypseplus.world.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** 재: 모래가 타고 남은 것. 떨어지는 블록이며 위를 걸으면 조금 느려진다. */
public class AshBlock extends FallingBlock {
    public AshBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GRAY)
                .strength(0.4F)
                .sound(SoundType.SAND)
                .speedFactor(0.8F)
                .jumpFactor(0.9F));
    }

    @Override
    protected MapCodec<AshBlock> codec() {
        return MapCodec.unit(this);
    }
}
