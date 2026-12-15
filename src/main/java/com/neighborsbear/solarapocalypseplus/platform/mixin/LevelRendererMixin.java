package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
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
 * 하늘 그리기: 태양 크기·텍스처와 달 색을 바꾸고, 복원 연출 중에는 파란 태양을 서서히 겹치고 태양 둘레에 성운 가스를 그린다.
 * 클라이언트 전용.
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

    /** 바닐라 태양의 투명도 (비 올 때 흐려짐). 원래 태양을 옅게 한 뒤 되돌릴 때 쓴다. */
    private float solarapocalypseplus$sunAlpha = 1.0F;

    /** 태양 텍스처를 고르기 직전: 복원 연출 중이면 원래 태양을 파란 태양 비율만큼 옅게 한다. */
    @Inject(method = "renderSky", at = @At(value = "INVOKE", target = SET_SHADER_TEXTURE, ordinal = 0))
    private void solarapocalypseplus$fadeSun(PoseStack poseStack, Matrix4f projection, float partialTick,
                                             Camera camera, boolean foggy, Runnable setupFog, CallbackInfo ci) {
        float[] color = RenderSystem.getShaderColor();
        solarapocalypseplus$sunAlpha = color[3];
        float blue = SkyEffects.blueSunAmount();
        if (blue > 0.0F) {
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * (1.0F - blue));
        }
    }

    /** 바닐라 태양 사각형 반지름 */
    private static final float SUN_RADIUS = 30.0F;
    /** 바닐라 태양 사각형의 높이 (하늘 구 위) */
    private static final float SUN_HEIGHT = 100.0F;
    /** 성운 가스 겹: 회전 속도(도/틱), 크기 배율, 흔들림 위상 */
    private static final float[][] NEBULA_LAYERS = {
            {0.05F, 1.0F, 0.0F},
            {-0.08F, 0.8F, 2.1F},
            {0.12F, 1.2F, 4.3F}};

    /**
     * 태양을 그린 뒤, 달 텍스처를 고르기 직전 (한 곳에서 순서대로):
     * 1. 옅게 했던 원래 태양의 투명도를 되돌리고, 파란 태양을 남은 비율만큼 같은 자리에 겹쳐 그린다 (빛 더하기).
     * 2. 성운 가스를 여러 겹 그린다. 일반 반투명 혼합으로 태양을 가리고, 겹마다 다르게 돌며
     *    투명도와 위치가 제멋대로 흔들려 태양이 가려졌다 보였다 한다. 그린 뒤 바닐라 하늘 혼합으로 되돌린다.
     * 3. 달 색을 붉게 한다. 투명도(비 올 때 흐려짐)는 바닐라 값 그대로.
     *    달을 그린 뒤 바닐라가 별·하늘 색을 다시 정하므로 되돌리지 않아도 된다.
     * 이때 PoseStack 은 태양과 같은 회전이다.
     */
    @Inject(method = "renderSky", at = @At(value = "INVOKE", target = SET_SHADER_TEXTURE, ordinal = 1))
    private void solarapocalypseplus$afterSun(PoseStack poseStack, Matrix4f projection, float partialTick,
                                              Camera camera, boolean foggy, Runnable setupFog, CallbackInfo ci) {
        float[] color = RenderSystem.getShaderColor().clone();
        float alpha = solarapocalypseplus$sunAlpha;
        RenderSystem.setShaderColor(color[0], color[1], color[2], alpha);
        solarapocalypseplus$drawBlueSun(poseStack, alpha);
        solarapocalypseplus$drawNebula(poseStack, partialTick, alpha);
        RenderSystem.setShaderColor(color[0], color[1], color[2], alpha);
        float amount = SkyEffects.moonRedness();
        if (amount > 0.0f) {
            float[] moon = SkyEffects.moonColor(amount);
            RenderSystem.setShaderColor(moon[0], moon[1], moon[2], alpha);
        }
    }

    private static void solarapocalypseplus$drawBlueSun(PoseStack poseStack, float alpha) {
        float blue = SkyEffects.blueSunAmount();
        if (blue <= 0.0F) {
            return;
        }
        float size = SUN_RADIUS * SkyEffects.sunScale();
        Matrix4f matrix = poseStack.last().pose();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, SkyEffects.restoredSunTexture());
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha * blue);
        solarapocalypseplus$quad(matrix, size, 0.0F, 0.0F);
    }

    private static void solarapocalypseplus$drawNebula(PoseStack poseStack, float partialTick, float sunAlpha) {
        float alpha = SkyEffects.nebulaAlpha();
        if (alpha <= 0.0f) {
            return;
        }
        float base = SUN_RADIUS * SkyEffects.nebulaScale();
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        float time = level != null ? (level.getGameTime() % 72000L) + partialTick : 0.0F;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, SkyEffects.NEBULA);
        RenderSystem.defaultBlendFunc();
        for (float[] layer : NEBULA_LAYERS) {
            float phase = layer[2];
            // 서로 맞지 않는 주기의 사인 둘을 더해 불규칙하게
            float wobble = (float) (Math.sin(time * 0.031F + phase) * 0.6F + Math.sin(time * 0.0173F + phase * 1.7F) * 0.4F);
            float layerAlpha = alpha * (0.65F + 0.35F * wobble);
            if (layerAlpha <= 0.0F) {
                continue;
            }
            float size = base * layer[1];
            float driftX = (float) Math.sin(time * 0.013F + phase * 2.3F) * size * 0.15F;
            float driftZ = (float) Math.cos(time * 0.011F + phase * 0.9F) * size * 0.15F;
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(time * layer[0] + phase * 57.0F));
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, sunAlpha * Math.min(1.0F, layerAlpha));
            solarapocalypseplus$quad(poseStack.last().pose(), size, driftX, driftZ);
            poseStack.popPose();
        }
        // 바닐라 renderSky 가 태양·달·별에 쓰는 혼합으로 되돌린다
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }

    /** 태양 자리(하늘 구 위 SUN_HEIGHT)에 반지름 size 사각형 하나. 셰이더·텍스처·색은 미리 정해 둔다. */
    private static void solarapocalypseplus$quad(Matrix4f matrix, float size, float offsetX, float offsetZ) {
        BufferBuilder builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.vertex(matrix, offsetX - size, SUN_HEIGHT, offsetZ - size).uv(0.0F, 0.0F).endVertex();
        builder.vertex(matrix, offsetX + size, SUN_HEIGHT, offsetZ - size).uv(1.0F, 0.0F).endVertex();
        builder.vertex(matrix, offsetX + size, SUN_HEIGHT, offsetZ + size).uv(1.0F, 1.0F).endVertex();
        builder.vertex(matrix, offsetX - size, SUN_HEIGHT, offsetZ + size).uv(0.0F, 1.0F).endVertex();
        BufferUploader.drawWithShader(builder.end());
    }
}
