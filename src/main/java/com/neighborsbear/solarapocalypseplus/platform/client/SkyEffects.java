package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.RestoreTimeline;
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
    /** 복원 연출의 성운 가스 */
    public static final ResourceLocation NEBULA = SolarApocalypsePlus.id("textures/environment/restore_nebula.png");

    static {
        for (Stage stage : Stage.values()) {
            SUN_TEXTURES[stage.ordinal()] = stage == Stage.GRACE ? null : sun(stage.id());
        }
    }

    private static volatile Stage stage = null;
    private static volatile float progress = 0.0f;
    private static volatile boolean restored = false;
    private static volatile boolean end = false;
    /** 복원된 게임 틱. -1 = 모름 (연출 없음) */
    private static volatile long restoredAt = -1L;
    /** 서버가 정한 지금 단계의 별똥별 분당 개수와 최대 길이 배율 */
    private static volatile float starsPerMinute = 0.0f;
    private static volatile float starMaxLength = 1.0f;

    private SkyEffects() {
    }

    private static ResourceLocation sun(String name) {
        return SolarApocalypsePlus.id("textures/environment/sun_" + name + ".png");
    }

    public static void update(int stageOrdinal, float newProgress, boolean newRestored, boolean newEnd,
                              long newRestoredAt, float newStarsPerMinute, float newStarMaxLength) {
        end = newEnd;
        restoredAt = newRestoredAt;
        starsPerMinute = Math.max(0.0f, newStarsPerMinute);
        starMaxLength = Math.max(1.0f, newStarMaxLength);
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

    /** 서버가 정한 별똥별 분당 개수 (지금 단계) */
    public static float starsPerMinute() {
        return starsPerMinute;
    }

    /** 서버가 정한 별똥별 최대 길이 배율 */
    public static float starMaxLength() {
        return starMaxLength;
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
        restoredAt = -1L;
        starsPerMinute = 0.0f;
        starMaxLength = 1.0f;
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
        if (!active()) {
            return 1.0f;
        }
        if (restored) {
            float t = restoreProgress();
            return t < 0.0f ? 1.0f : RestoreTimeline.sunScale(t, stageSunScale());
        }
        return stageSunScale();
    }

    /** 단계·진행률에 따른 태양 크기 (복원과 무관) */
    private static float stageSunScale() {
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.sunSizeStart[i].get().floatValue();
        float end = SapConfig.CLIENT.sunSizeEnd[i].get().floatValue();
        return Mth.lerp(progress, start, end);
    }

    /**
     * 복원 연출의 경과 비율 0~1. 복원 상태가 아니거나, 연출이 꺼졌거나, 시작 시각을 모르거나, 이미 끝났으면 -1.
     */
    public static float restoreProgress() {
        if (!restored || restoredAt < 0L || !SapConfig.CLIENT.restoreAnimation.get()) {
            return -1.0f;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return -1.0f;
        }
        double elapsed = level.getGameTime() - restoredAt + minecraft.getFrameTime();
        double duration = SapConfig.CLIENT.restoreSeconds.get() * 20.0;
        if (elapsed < 0.0 || elapsed >= duration) {
            return -1.0f;
        }
        return (float) (elapsed / duration);
    }

    /** 성운 가스 투명도 0~1 (설정 불투명도 포함). 0 = 그리지 않음. */
    public static float nebulaAlpha() {
        if (!active()) {
            return 0.0f;
        }
        float t = restoreProgress();
        return t < 0.0f ? 0.0f : RestoreTimeline.gasAlpha(t) * SapConfig.CLIENT.nebulaOpacity.get().floatValue();
    }

    /** 복원 연출을 보여 주는 곳인가 (오버월드, 하늘 연출 켬). 연출 중인지는 restoreProgress 로. */
    public static boolean nebulaActive() {
        return active();
    }

    /** 복원 연출 중 겹쳐 그릴 파란 태양 비율 0~1 (원래 태양은 1 - 이 값만큼). 연출 중이 아니면 0. */
    public static float blueSunAmount() {
        if (!active()) {
            return 0.0f;
        }
        float t = restoreProgress();
        return t < 0.0f ? 0.0f : RestoreTimeline.blueAmount(t);
    }

    /** 파란 태양 텍스처 */
    public static ResourceLocation restoredSunTexture() {
        return SUN_RESTORED;
    }

    /** 성운 가스 크기 (태양 사각형 반지름 대비 배율, 지금 태양 크기 포함) */
    public static float nebulaScale() {
        return sunScale() * SapConfig.CLIENT.nebulaSize.get().floatValue();
    }

    /** 복원 연출 중 하늘·달 붉은 정도에 곱할 값. 연출 중이 아니면 0 (복원) */
    private static float restoreSkyFactor() {
        float t = restoreProgress();
        return t < 0.0f ? 0.0f : RestoreTimeline.skyFactor(t);
    }

    /** 하늘·안개·노을의 붉은 정도 0~1. 0 = 바닐라. 복원되면 0. */
    public static float redness() {
        if (!active()) {
            return 0.0f;
        }
        float factor = restored ? restoreSkyFactor() : 1.0f;
        if (factor <= 0.0f) {
            return 0.0f;
        }
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.rednessStart[i].get().floatValue();
        float end = SapConfig.CLIENT.rednessEnd[i].get().floatValue();
        return Mth.clamp(Mth.lerp(progress, start, end), 0.0f, 1.0f) * factor;
    }

    /** 달의 붉은 정도 0~1. 0 = 바닐라. 복원되면 0. */
    public static float moonRedness() {
        if (!active()) {
            return 0.0f;
        }
        float factor = restored ? restoreSkyFactor() : 1.0f;
        if (factor <= 0.0f) {
            return 0.0f;
        }
        int i = stage.ordinal();
        float start = SapConfig.CLIENT.moonRednessStart[i].get().floatValue();
        float end = SapConfig.CLIENT.moonRednessEnd[i].get().floatValue();
        return Mth.clamp(Mth.lerp(progress, start, end), 0.0f, 1.0f) * factor;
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
        if (restored) {
            // 연출 중에는 원래 태양을 두고 파란 태양을 겹쳐 그린다 (blueSunAmount)
            return restoreProgress() < 0.0f ? SUN_RESTORED : SUN_TEXTURES[stage.ordinal()];
        }
        return SUN_TEXTURES[stage.ordinal()];
    }
}
