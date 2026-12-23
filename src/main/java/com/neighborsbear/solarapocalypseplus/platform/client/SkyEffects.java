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
    /** 복원 성운 그림: 0 = 처음 그림, 1 = 붉은 먼지, 2 = 파란 가스, 3 = 보라에서 파랑. 겹마다 무작위 (RestoreNebula). */
    public static final ResourceLocation[] NEBULAS = {
            SolarApocalypsePlus.id("textures/environment/restore_nebula.png"),
            SolarApocalypsePlus.id("textures/environment/restore_nebula_1.png"),
            SolarApocalypsePlus.id("textures/environment/restore_nebula_2.png"),
            SolarApocalypsePlus.id("textures/environment/restore_nebula_3.png")};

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
    /** 서버가 알려 준 지금 삼켜진 행성 차원 (Ad Astra 착륙 경고) */
    private static volatile java.util.Set<ResourceLocation> engulfed = java.util.Set.of();
    /** 서버 설정의 Ad Astra 행성별 태양 크기 (차원 → 배율) */
    private static volatile java.util.Map<String, Float> sunScales = java.util.Map.of();
    /** 서버가 알려 준 행성별 별똥별 배율 (39-5). 오버월드는 1, 목록에 없는 곳은 0. */
    private static volatile java.util.Map<String, Float> starRates = java.util.Map.of();
    /** 서버가 알려 준 대기 없는 행성: 별똥별이 낮에도 보인다 */
    private static volatile java.util.Set<String> airless = java.util.Set.of();
    /** 서버가 알려 준 행성별 최대 단계 (차원 → Stage 순번, 40-1) */
    private static volatile java.util.Map<String, Integer> maxStages = java.util.Map.of();

    private SkyEffects() {
    }

    private static ResourceLocation sun(String name) {
        return SolarApocalypsePlus.id("textures/environment/sun_" + name + ".png");
    }

    public static void update(int stageOrdinal, float newProgress, boolean newRestored, boolean newEnd,
                              long newRestoredAt, float newStarsPerMinute, float newStarMaxLength,
                              java.util.List<ResourceLocation> newEngulfed, java.util.Map<String, Float> newSunScales,
                              java.util.Map<String, Float> newStarRates, java.util.List<String> newAirless,
                              java.util.Map<String, Integer> newMaxStages) {
        maxStages = java.util.Map.copyOf(newMaxStages);
        engulfed = java.util.Set.copyOf(newEngulfed);
        sunScales = java.util.Map.copyOf(newSunScales);
        starRates = java.util.Map.copyOf(newStarRates);
        airless = java.util.Set.copyOf(newAirless);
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

    /**
     * 지금 있는 곳이 겪는 단계 (40-1): 오버월드는 지금 단계, 행성 기후 목록의 곳은 최대 단계까지.
     * 그 밖의 차원이거나 아직 못 받았으면 null (재·환경음 없음).
     */
    @org.jetbrains.annotations.Nullable
    public static Stage localStage() {
        ClientLevel level = Minecraft.getInstance().level;
        Stage now = stage;
        if (level == null || now == null || level.dimension() == Level.OVERWORLD) {
            return level == null ? null : now;
        }
        Integer max = maxStages.get(level.dimension().location().toString());
        if (max == null) {
            return null;
        }
        return Stage.values()[Mth.clamp(max, 0, now.ordinal())];
    }

    /** 서버가 정한 별똥별 분당 개수 (지금 단계) */
    public static float starsPerMinute() {
        return starsPerMinute;
    }

    /** 서버가 정한 별똥별 최대 길이 배율 */
    public static float starMaxLength() {
        return starMaxLength;
    }

    /** 이 차원이 지금 적색거성에 삼켜져 착륙할 수 없는가 (서버가 알려 준 값) */
    public static boolean engulfed(ResourceLocation dimension) {
        return engulfed.contains(dimension);
    }

    /** 지금 단계 안 진행률 0~1 (서버가 보낸 값) */
    public static float stageProgress() {
        return progress;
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
        engulfed = java.util.Set.of();
        sunScales = java.util.Map.of();
        starRates = java.util.Map.of();
        airless = java.util.Set.of();
        maxStages = java.util.Map.of();
    }

    /**
     * 지금 있는 차원의 별똥별 배율 (39-5): 오버월드 1, 행성 기후 목록의 곳은 메테오 배율, 그 밖 0.
     * 단계는 오버월드 단계를 그대로 쓴다 (행성 최대 단계와 무관). 하늘 연출이 꺼져 있으면 0.
     */
    public static float shootingStarRate() {
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null || stage == null || !SapConfig.CLIENT.skyEffectsEnabled.get()) {
            return 0.0f;
        }
        if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            return 1.0f;
        }
        return starRates.getOrDefault(level.dimension().location().toString(), 0.0f);
    }

    /** 지금 있는 곳에 대기가 없는가 (별똥별이 낮에도 보임). */
    public static boolean airless() {
        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && airless.contains(level.dimension().location().toString());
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
        double elapsed = level.getGameTime() - restoredAt + minecraft.getTimer().getGameTimeDeltaPartialTick(false);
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

    // ---- Ad Astra 하늘 (37-1): 목록의 차원에서 우리 태양을 오버월드와 같은 단계별 크기·텍스처로 ----

    /** 복원된 뒤 태양 후광이 향하는 색 */
    private static final int RESTORED_GLOW = 0x6FA0FF;

    /** Ad Astra 하늘에서 우리 태양을 바꾸는가: 상태를 받았고, 하늘 연출·Ad Astra 연동을 켰고, 지금 차원이 목록에 있다. */
    public static boolean spaceActive() {
        if (stage == null || !SapConfig.CLIENT.skyEffectsEnabled.get() || !SapConfig.CLIENT.adAstraSky.get()) {
            return false;
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && SapConfig.CLIENT.adAstraDimensions.get().contains(level.dimension().location().toString());
    }

    /**
     * Ad Astra 하늘의 태양 크기 배율 (오버월드와 같은 단계별 값, 복원 중에는 같은 시간표로 줄어듦)
     * × 행성별 배율 (서버 설정 compat.adAstraSunScales, 서버가 보냄, 기본 화성 1/3).
     */
    public static float spaceSunScale() {
        float scale;
        if (restored) {
            float t = restoreProgress();
            scale = t < 0.0f ? 1.0f : RestoreTimeline.sunScale(t, stageSunScale());
        } else {
            scale = stageSunScale();
        }
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? scale : scale * sunScales.getOrDefault(level.dimension().location().toString(), 1.0f);
    }

    /**
     * Ad Astra 하늘의 원래(단계) 태양 텍스처. null = Ad Astra 그림 그대로 (유예).
     * 복원 연출 중에는 단계 태양 위에 파란 태양을 spaceBlueAmount 만큼 겹치고, 연출이 끝나면 파란 태양.
     */
    @org.jetbrains.annotations.Nullable
    public static ResourceLocation spaceSunTexture() {
        if (restored && restoreProgress() < 0.0f) {
            return SUN_RESTORED;
        }
        return SUN_TEXTURES[stage.ordinal()];
    }

    /** Ad Astra 하늘의 파란 태양 비율 0~1 (오버월드와 같은 시간표). 복원 전 0, 연출이 끝나면 1. */
    public static float spaceBlueAmount() {
        if (!restored) {
            return 0.0f;
        }
        float t = restoreProgress();
        return t < 0.0f ? 1.0f : RestoreTimeline.blueAmount(t);
    }

    /** Ad Astra 하늘의 성운 가스 투명도 0~1 (설정 불투명도 포함). 연출 중이 아니면 0. */
    public static float spaceNebulaAlpha() {
        float t = restoreProgress();
        return t < 0.0f ? 0.0f : RestoreTimeline.gasAlpha(t) * SapConfig.CLIENT.nebulaOpacity.get().floatValue();
    }

    /** Ad Astra 태양 후광 색: 단계별 하늘 붉은 정도만큼 adAstraSunGlowTint 쪽으로, 복원되면 파랑 쪽으로. 알파는 그대로. */
    public static int spaceSunGlow(int original) {
        int target;
        float amount;
        if (restored) {
            float t = restoreProgress();
            target = RESTORED_GLOW;
            amount = t < 0.0f ? 1.0f : RestoreTimeline.blueAmount(t);
        } else {
            target = SapConfig.parseColor(SapConfig.CLIENT.adAstraSunGlowTint.get(), 0xFF3C14);
            int i = stage.ordinal();
            float start = SapConfig.CLIENT.rednessStart[i].get().floatValue();
            float end = SapConfig.CLIENT.rednessEnd[i].get().floatValue();
            amount = Mth.clamp(Mth.lerp(progress, start, end), 0.0f, 1.0f);
        }
        if (amount <= 0.0f) {
            return original;
        }
        int r = (int) Mth.lerp(amount, (original >> 16) & 0xFF, (target >> 16) & 0xFF);
        int g = (int) Mth.lerp(amount, (original >> 8) & 0xFF, (target >> 8) & 0xFF);
        int b = (int) Mth.lerp(amount, original & 0xFF, target & 0xFF);
        return (original & 0xFF000000) | (r << 16) | (g << 8) | b;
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
