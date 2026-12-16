package com.neighborsbear.solarapocalypseplus.platform.mixin.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.RestoreNebula;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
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
 * 같은 시간표로 줄고, 파란 태양을 서서히 겹치며, 성운 가스를 같은 코드(RestoreNebula)로 그린다. Ad Astra 가 있을 때만 적용 (AdAstraMixinPlugin). 클라이언트 전용.
 * <p>
 * Ad Astra 1.15 의 ModSkyRenderer 는 천체마다 renderSkyRenderable(본체) → setSkyRenderableColor(후광 색) →
 * renderSkyRenderable(후광, backlight.png) 순서로 부른다. 그래서 바로 앞에 그린 본체가 태양이었는지 기억해 후광을 알아본다.
 * Ad Astra 클래스는 컴파일 때 없어서 이름 문자열로 지정하고(@Pseudo), Ad Astra 자신의 이름이라 remap 하지 않는다.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.client.dimension.ModSkyRenderer", remap = false)
public abstract class AdAstraSkyMixin {
    /** 우리 태양을 나타내는 Ad Astra 그림 (대기 너머로 본 붉은·푸른 태양 포함). 다른 항성계 그림은 없다. */
    @Unique
    private static final ResourceLocation SAP_SUN = new ResourceLocation("ad_astra", "textures/environment/sun.png");
    @Unique
    private static final ResourceLocation SAP_RED_SUN = new ResourceLocation("ad_astra", "textures/environment/red_sun.png");
    @Unique
    private static final ResourceLocation SAP_BLUE_SUN = new ResourceLocation("ad_astra", "textures/environment/blue_sun.png");
    @Unique
    private static final ResourceLocation SAP_BACKLIGHT = new ResourceLocation("ad_astra", "textures/environment/backlight.png");
    /** 이 모드의 태양 그림은 32픽셀 중 가운데 8픽셀이 원판이라 (Ad Astra 그림은 원판이 가득), 같은 크기로 보이려면 4배 */
    @Unique
    private static final float SAP_TEXTURE_FILL = 4.0F;

    /** 바로 앞에 그린 본체가 우리 태양이었고 바꿨는가, 그때 실제로 곱한 크기 배율 */
    @Unique
    private boolean solarapocalypseplus$lastSun;
    @Unique
    private float solarapocalypseplus$lastRatio = 1.0F;
    /** 바꾼 값으로 다시 부르는 중 (자기 자신에 다시 걸리지 않게) */
    @Unique
    private boolean solarapocalypseplus$redrawing;

    @Shadow
    public abstract void renderSkyRenderable(BufferBuilder buffer, PoseStack poseStack, Vec3 localRotation,
                                             Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend);

    @Inject(method = "renderSkyRenderable", at = @At("HEAD"), cancellable = true)
    private void solarapocalypseplus$sun(BufferBuilder buffer, PoseStack poseStack, Vec3 localRotation,
                                         Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend,
                                         CallbackInfo ci) {
        if (solarapocalypseplus$redrawing) {
            return;
        }
        boolean sun = SAP_SUN.equals(texture) || SAP_RED_SUN.equals(texture) || SAP_BLUE_SUN.equals(texture);
        boolean glow = !sun && SAP_BACKLIGHT.equals(texture) && solarapocalypseplus$lastSun;
        solarapocalypseplus$lastSun = false;
        if (!(sun || glow) || !SkyEffects.spaceActive()) {
            return;
        }
        if (glow) {
            float newScale = scale * solarapocalypseplus$lastRatio;
            if (newScale != scale) {
                solarapocalypseplus$redraw(buffer, poseStack, localRotation, globalRotation, newScale, texture, blend);
                ci.cancel();
            }
            return;
        }
        // 보이는 원판 반지름 = Ad Astra 크기 × 단계 배율 (상한 없음: 화면을 가득 채워도 된다)
        float visible = scale * SkyEffects.spaceSunScale();
        solarapocalypseplus$lastRatio = visible / scale;
        solarapocalypseplus$lastSun = true;
        ResourceLocation ours = SkyEffects.spaceSunTexture();
        if (ours == null) {
            if (visible != scale) {
                solarapocalypseplus$redraw(buffer, poseStack, localRotation, globalRotation, visible, texture, blend);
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
            solarapocalypseplus$redraw(buffer, poseStack, localRotation, globalRotation, quad, ours, true);
        }
        if (blue > 0.0F) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, color[3] * blue);
            solarapocalypseplus$redraw(buffer, poseStack, localRotation, globalRotation, quad,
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
                    Minecraft.getInstance().getFrameTime());
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
        RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
        ci.cancel();
    }

    /** 바꾼 값으로 Ad Astra 의 그리기를 다시 부른다 (자기 자신에 다시 걸리지 않게). */
    @Unique
    private void solarapocalypseplus$redraw(BufferBuilder buffer, PoseStack poseStack, Vec3 localRotation,
                                            Vec3 globalRotation, float scale, ResourceLocation texture, boolean blend) {
        solarapocalypseplus$redrawing = true;
        try {
            renderSkyRenderable(buffer, poseStack, localRotation, globalRotation, scale, texture, blend);
        } finally {
            solarapocalypseplus$redrawing = false;
        }
    }

    /** 후광 색: 바로 앞 본체가 우리 태양이면 단계별로 붉게, 복원되면 파랗게. */
    @ModifyVariable(method = "setSkyRenderableColor", at = @At("HEAD"), argsOnly = true)
    private int solarapocalypseplus$glowColor(int color) {
        return solarapocalypseplus$lastSun && SkyEffects.spaceActive() ? SkyEffects.spaceSunGlow(color) : color;
    }
}
