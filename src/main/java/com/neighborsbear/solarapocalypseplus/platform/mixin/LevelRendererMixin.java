package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 하늘 그리기: 태양 크기와 텍스처를 바꾼다. 클라이언트 전용.
 * renderSky 안에서 30.0F 는 태양 사각형의 반지름 하나뿐이고 (달은 20.0F),
 * setShaderTexture 는 0번째가 태양, 1번째가 달이다 (1.20.1 기준).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @ModifyConstant(method = "renderSky", constant = @Constant(floatValue = 30.0F))
    private float solarapocalypseplus$sunSize(float size) {
        return size * SkyEffects.sunScale();
    }

    @ModifyArg(method = "renderSky",
            at = @At(value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V",
                    ordinal = 0),
            index = 1)
    private ResourceLocation solarapocalypseplus$sunTexture(ResourceLocation texture) {
        ResourceLocation sun = SkyEffects.sunTexture();
        return sun != null ? sun : texture;
    }
}
