package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/** 화면 전체를 하얗게 덮었다가 서서히 사라지는 섬광. 클라이언트 전용. */
public final class FlashOverlay {
    private static final int RISE_TICKS = 6;    // 0.3초 동안 밝아짐
    private static final int HOLD_TICKS = 10;   // 0.5초 유지
    private static final int FADE_TICKS = 100;  // 5초 동안 사라짐
    private static final float REDUCED_ALPHA = 0.2f; // '번개 번쩍임 숨기기' 사용 시

    private static int age = -1;

    private FlashOverlay() {
    }

    public static void start() {
        if (!SapConfig.CLIENT.flashEnabled.get()) {
            return;
        }
        age = 0;
    }

    public static void tick() {
        if (age >= 0 && ++age > RISE_TICKS + HOLD_TICKS + FADE_TICKS) {
            age = -1;
        }
    }

    public static final IGuiOverlay OVERLAY = (gui, graphics, partialTick, width, height) -> {
        if (age < 0) {
            return;
        }
        float t = age + partialTick;
        float alpha;
        if (t < RISE_TICKS) {
            alpha = t / RISE_TICKS;
        } else if (t < RISE_TICKS + HOLD_TICKS) {
            alpha = 1.0f;
        } else {
            alpha = 1.0f - (t - RISE_TICKS - HOLD_TICKS) / FADE_TICKS;
        }
        alpha = Mth.clamp(alpha, 0.0f, 1.0f);

        alpha *= SapConfig.CLIENT.flashMaxOpacity.get().floatValue();
        if (Minecraft.getInstance().options.hideLightningFlash().get()) {
            alpha *= REDUCED_ALPHA;
        }

        int a = (int) (alpha * 255.0f);
        if (a > 0) {
            graphics.fill(0, 0, width, height, (a << 24) | 0xFFFFFF);
        }
    };
}