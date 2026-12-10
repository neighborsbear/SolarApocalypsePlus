package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 하늘 그리기: 태양 크기·텍스처와 달 색을 바꾼다. 클라이언트 전용.
 * renderSky 안에서 30.0F 는 태양 사각형의 반지름 하나뿐이고 (달은 20.0F),
 * setShaderTexture 는 0번째가 태양, 1번째가 달이다 (1.20.1 기준).
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    private static final String SET_SHADER_TEXTURE =
            "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V";

    @ModifyConstant(method = "renderSky", constant = @Constant(floatValue = 30.0F))
    private float solarapocalypseplus$sunSize(float size) {
        return size * SkyEffects.sunScale();
    }

    @ModifyArg(method = "renderSky", at = @At(value = "INVOKE", target = SET_SHADER_TEXTURE, ordinal = 0), index = 1)
    private ResourceLocation solarapocalypseplus$sunTexture(ResourceLocation texture) {
        ResourceLocation sun = SkyEffects.sunTexture();
        return sun != null ? sun : texture;
    }

    /**
     * 달 텍스처를 고르기 직전: 셰이더 색을 붉게 한다. 투명도(비 올 때 흐려짐)는 바닐라 값 그대로.
     * 달을 그린 뒤 바닐라가 별·하늘 색을 다시 정하므로 되돌리지 않아도 된다.
     */
    @Inject(method = "renderSky", at = @At(value = "INVOKE", target = SET_SHADER_TEXTURE, ordinal = 1))
    private void solarapocalypseplus$tintMoon(PoseStack poseStack, Matrix4f projection, float partialTick,
                                              Camera camera, boolean foggy, Runnable setupFog, CallbackInfo ci) {
        float amount = SkyEffects.moonRedness();
        if (amount <= 0.0f) {
            return;
        }
        float[] color = SkyEffects.moonColor(amount);
        float alpha = RenderSystem.getShaderColor()[3];
        RenderSystem.setShaderColor(color[0], color[1], color[2], alpha);
    }
}
