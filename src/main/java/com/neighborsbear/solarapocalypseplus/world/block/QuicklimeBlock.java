package com.neighborsbear.solarapocalypseplus.world.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * 생석회: 방해석·점적석이 열에 분해되어 남은 하얀 가루. 모래처럼 떨어진다.
 * 놓일 자리가 없으면 아이템 없이 흩어진다 (점적석 동굴에서 아이템 수천 개가 쌓여 서버가 느려지지 않게).
 */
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

    @Override
    protected void falling(FallingBlockEntity entity) {
        entity.dropItem = false;
    }
}
