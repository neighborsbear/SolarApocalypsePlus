package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * 서버에서 받은 진행 상태로 하늘 연출 값을 정한다. 클라이언트 전용.
 * 오버월드에서만 적용하고, 상태를 받기 전(또는 연출을 끈 경우)에는 바닐라 그대로다.
 */
public final class SkyEffects {
    /** 단계별 태양 텍스처. 유예는 바닐라 태양 (null). 리소스팩으로 바꿀 수 있다. */
    private static final ResourceLocation[] SUN_TEXTURES = new ResourceLocation[Stage.values().length];
    private static final ResourceLocation SUN_RESTORED = sun("restored");

    static {
        for (Stage stage : Stage.values()) {
            SUN_TEXTURES[stage.ordinal()] = stage == Stage.GRACE ? null : sun(stage.id());
        }
    }

    private static volatile Stage stage = null;
    private static volatile float progress = 0.0f;
    private static volatile boolean restored = false;

    private SkyEffects() {
    }

    private static ResourceLocation sun(String name) {
        return SolarApocalypsePlus.id("textures/environment/sun_" + name + ".png");
    }

    public static void update(int stageOrdinal, float newProgress, boolean newRestored) {
        Stage[] stages = Stage.values();
        stage = stageOrdinal >= 0 && stageOrdinal < stages.length ? stages[stageOrdinal] : null;
        progress = Mth.clamp(newProgress, 0.0f, 1.0f);
        restored = newRestored;
    }

    /** 서버에서 나갈 때: 바닐라 하늘로. */
    public static void reset() {
        stage = null;
        progress = 0.0f;
        restored = false;
    }

    private static boolean active() {
        if (stage == null || !SapConfig.CLIENT.skyEffectsEnabled.get()) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD;
    }

    /** 태양 크기 배율. 1 = 바닐라. 복원되면 원래 크기. */
    public static float sunScale() {
        if (!active() || restored) {
            return 1.0f;
        }
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.sunSizeStart[i].get().floatValue();
        float end = SapConfig.CLIENT.sunSizeEnd[i].get().floatValue();
        return Mth.lerp(progress, start, end);
    }

    /** 태양 텍스처. null = 바닐라 태양. */
    public static ResourceLocation sunTexture() {
        if (!active()) {
            return null;
        }
        return restored ? SUN_RESTORED : SUN_TEXTURES[stage.ordinal()];
    }
}
