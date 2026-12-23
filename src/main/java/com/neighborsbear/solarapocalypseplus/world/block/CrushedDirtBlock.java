package com.neighborsbear.solarapocalypseplus.world.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/** 마른 흙: 거친 흙이 더 메말라 부서진 흙. 모래처럼 떨어진다. */
public class CrushedDirtBlock extends FallingBlock {
    public CrushedDirtBlock() {
        super(Properties.of()
                .mapColor(MapColor.DIRT)
                .strength(0.6F)
                .sound(SoundType.GRAVEL));
    }

    @Override
    protected MapCodec<CrushedDirtBlock> codec() {
        return MapCodec.unit(this);
    }
}
