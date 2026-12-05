package com.neighborsbear.solarapocalypseplus.world;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 더위 상태이상. 단계(Ⅰ~Ⅲ)마다 이동 속도 -10%. */
public class HeatEffect extends MobEffect {
    private static final String SPEED_MODIFIER_UUID = "7d9a3a52-1b8e-4f0e-9a51-3c1f2b6e8a41";

    public HeatEffect() {
        super(MobEffectCategory.HARMFUL, 0xFF8C1A);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, SPEED_MODIFIER_UUID, -0.10,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}