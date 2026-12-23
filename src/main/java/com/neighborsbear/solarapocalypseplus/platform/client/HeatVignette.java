package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 열기 비네트: 열기가 시작 값을 넘으면 화면 가장자리가 붉어지고, 열기 100에서 최대 불투명도.
 * 더위 Ⅳ(열사병)이면 심장 박동처럼 천천히 맥동한다 (설정으로 끔). 열기 값은 HeatHud가 받은 것을 쓴다. 클라이언트 전용.
 */
public final class HeatVignette {
    private static final ResourceLocation TEXTURE = SolarApocalypsePlus.id("textures/misc/heat_vignette.png");
    /** 더위 Ⅳ 의 amplifier (HeatModel.STROKE_AMPLIFIER와 같은 값) */
    private static final int STROKE_AMPLIFIER = 3;
    /** 맥동 한 번의 길이 (틱) */
    private static final float PULSE_TICKS = 20.0f;
    /** 맥동이 가장 옅을 때의 배율 */
    private static final float PULSE_LOW = 0.6f;
    private static final float MAX_HEAT = 100.0f;

    private HeatVignette() {
    }

    public static final LayeredDraw.Layer OVERLAY = (graphics, deltaTracker) -> {
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        SapConfig.Client config = SapConfig.CLIENT;
        int heat = HeatHud.heat();
        if (!config.heatVignette.get() || heat < 0 || !HeatHud.survivalHud()) {
            return;
        }
        float start = config.heatVignetteStart.get();
        if (heat <= start) {
            return;
        }
        float strength = Mth.clamp((heat - start) / Math.max(1.0f, MAX_HEAT - start), 0.0f, 1.0f);
        float alpha = strength * config.heatVignetteMaxOpacity.get().floatValue();
        if (HeatHud.amplifier() >= STROKE_AMPLIFIER && config.heatVignettePulse.get()) {
            float t = (Minecraft.getInstance().gui.getGuiTicks() + partialTick) / PULSE_TICKS * Mth.TWO_PI;
            float wave = 0.5f + 0.5f * Mth.cos(t);
            alpha *= PULSE_LOW + (1.0f - PULSE_LOW) * wave;
        }
        if (alpha <= 0.0f) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        graphics.setColor(1.0f, 1.0f, 1.0f, alpha);
        graphics.blit(TEXTURE, 0, 0, -90, 0.0f, 0.0f, width, height, width, height);
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    };
}
