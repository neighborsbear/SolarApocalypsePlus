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
    private static volatile boolean end = false;

    private SkyEffects() {
    }

    private static ResourceLocation sun(String name) {
        return SolarApocalypsePlus.id("textures/environment/sun_" + name + ".png");
    }

    public static void update(int stageOrdinal, float newProgress, boolean newRestored, boolean newEnd) {
        end = newEnd;
        Stage[] stages = Stage.values();
        stage = stageOrdinal >= 0 && stageOrdinal < stages.length ? stages[stageOrdinal] : null;
        progress = Mth.clamp(newProgress, 0.0f, 1.0f);
        restored = newRestored;
    }

    /** 서버가 보낸 지금 단계. 아직 못 받았으면 null. */
    @org.jetbrains.annotations.Nullable
    public static Stage stage() {
        return stage;
    }

    /** 복원(엔딩) 상태인가 */
    public static boolean restored() {
        return restored;
    }

    /** 서버에서 나갈 때: 바닐라 하늘로. */
    public static void reset() {
        stage = null;
        progress = 0.0f;
        restored = false;
        end = false;
    }

    /** 종말 END 가 진행 중이고 오버월드에 있는가 (불·하얀 화면 연출). 하늘 연출 설정과 무관. */
    public static boolean endActive() {
        if (stage == null || !end) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD;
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

    /** 하늘·안개·노을의 붉은 정도 0~1. 0 = 바닐라. 복원되면 0. */
    public static float redness() {
        if (!active() || restored) {
            return 0.0f;
        }
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.rednessStart[i].get().floatValue();
        float end = SapConfig.CLIENT.rednessEnd[i].get().floatValue();
        return Mth.clamp(Mth.lerp(progress, start, end), 0.0f, 1.0f);
    }

    /** 달의 붉은 정도 0~1. 0 = 바닐라. 복원되면 0. */
    public static float moonRedness() {
        if (!active() || restored) {
            return 0.0f;
        }
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.moonRednessStart[i].get().floatValue();
        float end = SapConfig.CLIENT.moonRednessEnd[i].get().floatValue();
        return Mth.clamp(Mth.lerp(progress, start, end), 0.0f, 1.0f);
    }

    /** 달에 곱할 색 {r, g, b}: 흰색에서 moonTint 쪽으로 amount 만큼. */
    public static float[] moonColor(float amount) {
        int tint = SapConfig.parseColor(SapConfig.CLIENT.moonTint.get(), 0xFF6A46);
        return new float[] {
                Mth.lerp(amount, 1.0f, ((tint >> 16) & 0xFF) / 255.0f),
                Mth.lerp(amount, 1.0f, ((tint >> 8) & 0xFF) / 255.0f),
                Mth.lerp(amount, 1.0f, (tint & 0xFF) / 255.0f)};
    }

    public static int skyTint() {
        return SapConfig.parseColor(SapConfig.CLIENT.skyTint.get(), 0xD2643C);
    }

    public static int fogTint() {
        return SapConfig.parseColor(SapConfig.CLIENT.fogTint.get(), 0xB45A3C);
    }

    public static int sunsetTint() {
        return SapConfig.parseColor(SapConfig.CLIENT.sunsetTint.get(), 0xFF2814);
    }

    /**
     * 밝기는 그대로 두고 색조만 tint 쪽으로 amount 만큼 섞는다 (밤은 어두운 채로).
     * @return {r, g, b} 0~1
     */
    public static float[] tintKeepBrightness(float r, float g, float b, int tint, float amount) {
        float tr = ((tint >> 16) & 0xFF) / 255.0f;
        float tg = ((tint >> 8) & 0xFF) / 255.0f;
        float tb = (tint & 0xFF) / 255.0f;
        float tintLum = luminance(tr, tg, tb);
        if (tintLum > 0.0f) {
            float scale = luminance(r, g, b) / tintLum;
            tr = Math.min(1.0f, tr * scale);
            tg = Math.min(1.0f, tg * scale);
            tb = Math.min(1.0f, tb * scale);
        }
        return new float[] {Mth.lerp(amount, r, tr), Mth.lerp(amount, g, tg), Mth.lerp(amount, b, tb)};
    }

    /** 노을 색 배열(r, g, b, a)의 색만 tint 쪽으로 섞는다. 알파는 그대로. */
    public static void tintSunset(float[] color, float amount) {
        int tint = sunsetTint();
        color[0] = Mth.lerp(amount, color[0], ((tint >> 16) & 0xFF) / 255.0f);
        color[1] = Mth.lerp(amount, color[1], ((tint >> 8) & 0xFF) / 255.0f);
        color[2] = Mth.lerp(amount, color[2], (tint & 0xFF) / 255.0f);
    }

    private static float luminance(float r, float g, float b) {
        return r * 0.3f + g * 0.59f + b * 0.11f;
    }

    /** 태양 텍스처. null = 바닐라 태양. */
    public static ResourceLocation sunTexture() {
        if (!active()) {
            return null;
        }
        return restored ? SUN_RESTORED : SUN_TEXTURES[stage.ordinal()];
    }
}
