package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 더위 상태이상. 단계(Ⅰ~Ⅲ)마다 이동 속도 -10%. */
public class HeatEffect extends MobEffect {
    private static final ResourceLocation SPEED_MODIFIER = SolarApocalypsePlus.id("effect.heat");

    public HeatEffect() {
        super(MobEffectCategory.HARMFUL, 0xFF8C1A);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, -0.10,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}