package com.neighborsbear.solarapocalypseplus.platform.mixin.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.RestoreNebula;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import com.neighborsbear.solarapocalypseplus.platform.client.SpaceEarth;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ad Astra 하늘 (37-1): 목록의 차원에서 우리 태양을 오버월드처럼 단계별로 키우고 이 모드의 태양 그림으로 바꾸며,
 * 뒤의 후광도 같은 비율로 키우고 붉게(복원되면 파랗게) 한다. 복원 연출은 오버월드와 같다:
 * 같은 시간표로 줄고, 파란 태양을 서서히 겹치며, 성운 가스를 같은 코드(RestoreNebula)로 그린다.
 * 지구(37-3)는 단계별 모습(SpaceEarth)으로 바꾸고 후광 색도 맞춘다. Ad Astra 가 있을 때만 적용 (AdAstraMixinPlugin). 클라이언트 전용.
 * <p>
 * Ad Astra 1.16 의 ModSkyRenderer 는 천체마다 renderSkyRenderable(본체) → setSkyRenderableColor(후광 색) →
 * renderSkyRenderable(후광, backlight.png) 순서로 부른다. 그래서 바로 앞에 그린 본체가 태양이었는지 기억해 후광을 알아본다.
 * Ad Astra 클래스는 컴파일 때 없어서 이름 문자열로 지정하고(@Pseudo), Ad Astra 자신의 이름이라 remap 하지 않는다.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.client.dimension.ModSkyRenderer", remap = false)
public abstract class AdAstraSkyMixin {
    /** 우리 태양을 나타내는 Ad Astra 그림 (대기 너머로 본 붉은·푸른 태양 포함). 다른 항성계 그림은 없다. */
    @Unique
    private static final ResourceLocation SAP_SUN = ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/sun.png");
    @Unique
    private static final ResourceLocation SAP_RED_SUN = ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/red_sun.png");
    @Unique
    private static final ResourceLocation SAP_BLUE_SUN = ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/blue_sun.png");
    @Unique
    private static final ResourceLocation SAP_BACKLIGHT = ResourceLocation.fromNamespaceAndPath("ad_astra", "textures/environment/backlight.png");
    /** 이 모드의 태양 그림은 32픽셀 중 가운데 8픽셀이 원판이라 (Ad Astra 그림은 원판이 가득), 같은 크기로 보이려면 4배 */
    @Unique
    private static final float SAP_TEXTURE_FILL = 4.0F;

    /** 바로 앞에 그린 본체: 0 그 밖, 1 우리 태양, 2 지구 (뒤따르는 후광을 알아보려고) */
    @Unique
    private static final int SAP_BODY_SUN = 1;
    @Unique
    private static final int SAP_BODY_EARTH = 2;
    @Unique
    private int solarapocalypseplus$lastBody;
    /** 바로 앞 태양 본체에 실제로 곱한 크기 배율 */
    @Unique
    private float solarapocalypseplus$lastRatio = 1.0F;
    /** 바꾼 값으로 다시 부르는 중 (자기 자신에 다시 걸리지 않게) */
    @Unique
    private boolean solarapocalypseplus$redrawing;

    @Shadow
    public abstract void renderSkyRenderable(Tesselator tesselator, PoseStack poseStack, Vec3 localRotation,
                                             Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend);

    @Inject(method = "renderSkyRenderable", at = @At("HEAD"), cancellable = true)
    private void solarapocalypseplus$sun(Tesselator tesselator, PoseStack poseStack, Vec3 localRotation,
                                         Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend,
                                         CallbackInfo ci) {
        if (solarapocalypseplus$redrawing) {
            return;
        }
        boolean sun = SAP_SUN.equals(texture) || SAP_RED_SUN.equals(texture) || SAP_BLUE_SUN.equals(texture);
        boolean earth = SpaceEarth.AD_ASTRA_EARTH.equals(texture);
        boolean glow = !sun && SAP_BACKLIGHT.equals(texture) && solarapocalypseplus$lastBody == SAP_BODY_SUN;
        solarapocalypseplus$lastBody = 0;
        if (!(sun || glow || earth) || !SkyEffects.spaceActive()) {
            return;
        }
        if (earth) {
            solarapocalypseplus$lastBody = SAP_BODY_EARTH;
            solarapocalypseplus$earth(tesselator, poseStack, localRotation, globalRotation, scale, texture, blend, ci);
            return;
        }
        if (glow) {
            float newScale = scale * solarapocalypseplus$lastRatio;
            if (newScale != scale) {
                solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, newScale, texture, blend);
                ci.cancel();
            }
            return;
        }
        // 보이는 원판 반지름 = Ad Astra 크기 × 단계 배율 (상한 없음: 화면을 가득 채워도 된다)
        float visible = scale * SkyEffects.spaceSunScale();
        solarapocalypseplus$lastRatio = visible / scale;
        solarapocalypseplus$lastBody = SAP_BODY_SUN;
        ResourceLocation ours = SkyEffects.spaceSunTexture();
        if (ours == null) {
            if (visible != scale) {
                solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, visible, texture, blend);
                ci.cancel();
            }
            return;
        }
        // 이 모드 그림은 둘레가 투명한 빛이라 바닐라처럼 빛 더하기로 그린다 (Ad Astra 가 끝에서 혼합을 끈다)
        float quad = visible * SAP_TEXTURE_FILL;
        float[] color = RenderSystem.getShaderColor().clone();
        // 복원 연출: 오버월드처럼 원래 태양을 옅게 하며 파란 태양을 같은 비율로 겹친다
        float blue = SkyEffects.spaceBlueAmount();
        if (blue < 1.0F) {
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * (1.0F - blue));
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, quad, ours, true);
        }
        if (blue > 0.0F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, color[3] * blue);
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, quad,
                    SkyEffects.restoredSunTexture(), true);
        }
        // 성운 가스: Ad Astra 가 천체를 놓는 것과 같은 회전을 만든 뒤 오버월드와 같은 코드로 그린다
        float gas = SkyEffects.spaceNebulaAlpha();
        if (gas > 0.0F) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees((float) globalRotation.x));
            poseStack.mulPose(Axis.YP.rotationDegrees((float) globalRotation.y));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) globalRotation.z));
            poseStack.translate(0.0F, RestoreNebula.HEIGHT, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees((float) localRotation.x));
            poseStack.mulPose(Axis.YP.rotationDegrees((float) localRotation.y));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) localRotation.z));
            poseStack.translate(0.0F, -RestoreNebula.HEIGHT, 0.0F);
            RenderSystem.enableBlend();
            RestoreNebula.draw(poseStack, quad * SapConfig.CLIENT.nebulaSize.get().floatValue(), gas, color[3],
                    Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
        RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        ci.cancel();
    }

    /**
     * 우주에서 본 지구 (37-3): 지금 모습의 그림으로 그리고, 다음 모습을 진행률만큼 겹친다.
     * 달·궤도처럼 불투명하게 그리는 곳은 바탕을 그대로 그린 뒤 일반 반투명 혼합으로 겹치고,
     * 화성·금성처럼 빛 더하기로 그리는 곳은 두 그림을 (1 − 비율)과 비율로 나눠 더한다.
     */
    @Unique
    private void solarapocalypseplus$earth(Tesselator tesselator, PoseStack poseStack, Vec3 localRotation,
                                           Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend,
                                           CallbackInfo ci) {
        SpaceEarth.Look look = SpaceEarth.look();
        if (look == null) {
            return;
        }
        ResourceLocation base = SpaceEarth.texture(look.base());
        float mix = look.next() < 0 ? 0.0F : look.mix();
        if (mix <= 0.0F) {
            if (!base.equals(texture)) {
                solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, scale, base, blend);
                ci.cancel();
            }
            return;
        }
        ResourceLocation next = SpaceEarth.texture(look.next());
        float[] color = RenderSystem.getShaderColor().clone();
        if (blend) {
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * (1.0F - mix));
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, scale, base, true);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * mix);
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, scale, next, true);
        } else {
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, scale, base, false);
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3] * mix);
            solarapocalypseplus$redraw(tesselator, poseStack, localRotation, globalRotation, scale, next, true);
            // 하늘 천체에 쓰는 혼합(빛 더하기)으로 되돌린다
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        }
        RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        ci.cancel();
    }

    /** 바꾼 값으로 Ad Astra 의 그리기를 다시 부른다 (자기 자신에 다시 걸리지 않게). */
    @Unique
    private void solarapocalypseplus$redraw(Tesselator tesselator, PoseStack poseStack, Vec3 localRotation,
                                            Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend) {
        solarapocalypseplus$redrawing = true;
        try {
            renderSkyRenderable(tesselator, poseStack, localRotation, globalRotation, scale, texture, blend);
        } finally {
            solarapocalypseplus$redrawing = false;
        }
    }

    /** 후광 색: 바로 앞 본체가 우리 태양이면 단계별로 붉게(복원되면 파랗게), 지구면 지구 모습에 맞춰. */
    @ModifyVariable(method = "setSkyRenderableColor", at = @At("HEAD"), argsOnly = true)
    private int solarapocalypseplus$glowColor(int color) {
        if (solarapocalypseplus$lastBody == 0 || !SkyEffects.spaceActive()) {
            return color;
        }
        if (solarapocalypseplus$lastBody == SAP_BODY_SUN) {
            return SkyEffects.spaceSunGlow(color);
        }
        SpaceEarth.Look look = SpaceEarth.look();
        return look != null ? SpaceEarth.glow(color, look) : color;
    }
}
