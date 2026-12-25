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
    /** 채팅 등 먼저 그려진 HUD 보다 앞에 그리기 위한 깊이. 없으면 채팅 자리가 덮이지 않는다. */
    private static final float FRONT_Z = 1000.0f;

    /** 복원 섬광(22-7): 종말 섬광보다 짧다. 약 1.5초. */
    private static final int SHORT_RISE_TICKS = 3;
    private static final int SHORT_HOLD_TICKS = 4;
    private static final int SHORT_FADE_TICKS = 24;

    private static int age = -1;
    private static int rise = RISE_TICKS;
    private static int hold = HOLD_TICKS;
    private static int fade = FADE_TICKS;

    private FlashOverlay() {
    }

    public static void start() {
        play(RISE_TICKS, HOLD_TICKS, FADE_TICKS);
    }

    /** 항성 안정화 장치가 복원을 마칠 때의 짧은 섬광. 섬광 설정을 똑같이 따른다. */
    public static void startShort() {
        play(SHORT_RISE_TICKS, SHORT_HOLD_TICKS, SHORT_FADE_TICKS);
    }

    private static void play(int riseTicks, int holdTicks, int fadeTicks) {
        if (!SapConfig.CLIENT.flashEnabled.get()) {
            return;
        }
        rise = riseTicks;
        hold = holdTicks;
        fade = fadeTicks;
        age = 0;
    }

    public static void tick() {
        if (age >= 0 && ++age > rise + hold + fade) {
            age = -1;
        }
    }

    public static final IGuiOverlay OVERLAY = (gui, graphics, partialTick, width, height) -> {
        if (age < 0) {
            return;
        }
        float t = age + partialTick;
        float alpha;
        if (t < rise) {
            alpha = t / rise;
        } else if (t < rise + hold) {
            alpha = 1.0f;
        } else {
            alpha = 1.0f - (t - rise - hold) / fade;
        }
        alpha = Mth.clamp(alpha, 0.0f, 1.0f);

        alpha *= SapConfig.CLIENT.flashMaxOpacity.get().floatValue();
        if (Minecraft.getInstance().options.hideLightningFlash().get()) {
            alpha *= REDUCED_ALPHA;
        }

        int a = (int) (alpha * 255.0f);
        if (a > 0) {
            graphics.pose().pushPose();
            graphics.pose().translate(0.0f, 0.0f, FRONT_Z);
            graphics.fill(0, 0, width, height, (a << 24) | 0xFFFFFF);
            graphics.pose().popPose();
        }
    };
}