package com.neighborsbear.solarapocalypseplus.world.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** 생석회: 방해석·점적석이 열에 분해되어 남은 하얀 가루. 모래처럼 떨어진다. */
public class QuicklimeBlock extends FallingBlock {
    public QuicklimeBlock() {
        super(Properties.of()
                .mapColor(MapColor.SNOW)
                .strength(0.5F)
                .sound(SoundType.SAND));
    }

    @Override
    protected MapCodec<QuicklimeBlock> codec() {
        return MapCodec.unit(this);
    }
}
