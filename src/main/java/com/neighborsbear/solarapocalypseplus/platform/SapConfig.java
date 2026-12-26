package com.neighborsbear.solarapocalypseplus.platform;

import net.minecraftforge.fml.ModList;
import com.neighborsbear.solarapocalypseplus.core.TemperatureSystem;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.DangerTable;
import com.neighborsbear.solarapocalypseplus.core.DoomMode;
import com.neighborsbear.solarapocalypseplus.core.HeatModel;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.CharredRules;
import com.neighborsbear.solarapocalypseplus.world.EntityHeat;
import com.neighborsbear.solarapocalypseplus.world.DimensionLock;
import com.neighborsbear.solarapocalypseplus.world.HeatGear;
import com.neighborsbear.solarapocalypseplus.world.MeteorFall;
import com.neighborsbear.solarapocalypseplus.world.MeteorHeat;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorGen;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import com.neighborsbear.solarapocalypseplus.world.block.entity.GravityMeterBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SolarCollectorBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.StellarStabilizerBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SunObserverBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.RelayFlames;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.apache.commons.lang3.tuple.Pair;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/**
 * config 파일 정의.
 * common: config/solarapocalypseplus/common.toml (게임 전체)
 * client: config/solarapocalypseplus/client.toml (각 플레이어, 접근성)
 * server: saves/<월드>/serverconfig/solarapocalypseplus-server.toml (월드별)
 */
public final class SapConfig {
    /** 열기 HUD를 언제 보여 줄지 */
    public enum HeatHudMode { ALWAYS, WHEN_HOT, OFF }

    public static final Common COMMON;
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Client CLIENT;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Server SERVER;
    public static final ForgeConfigSpec SERVER_SPEC;

    static {
        Pair<Common, ForgeConfigSpec> common = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = common.getLeft();
        COMMON_SPEC = common.getRight();

        Pair<Client, ForgeConfigSpec> client = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();

        Pair<Server, ForgeConfigSpec> server = new ForgeConfigSpec.Builder().configure(Server::new);
        SERVER = server.getLeft();
        SERVER_SPEC = server.getRight();
    }

    private SapConfig() {
    }

    /** "#RRGGBB" 형식인가. */
    /** 소리 이름 (namespace:path) 형식인가 */
    /** TaN: 더위 단계(0 = Ⅰ … 3 = Ⅳ)가 올리는 체온 단계 수. 서버 설정을 아직 받지 않았으면 0. */
    public static int tanSteps(int amplifier) {
        if (!SERVER_SPEC.isLoaded() || amplifier < 0) {
            return 0;
        }
        return SERVER.tanSteps[Math.min(amplifier, SERVER.tanSteps.length - 1)].get();
    }

    /**
     * TaN: 열기 1 이 깎는 목마름 칸 수. 장비 보호(0~1)에 따라 장비 없음 값에서 보호 최대 값으로 곱셈으로 옮겨 간다:
     * 없음 × (최대 / 없음) ^ (보호 ^ 곡선). 서버 설정을 아직 받지 않았으면 0 (목마름 연동 없음).
     */
    public static double tanThirstPerHeat(double protection) {
        if (!SERVER_SPEC.isLoaded()) {
            return 0.0;
        }
        double bare = SERVER.tanThirstPerHeat.get();
        if (bare <= 0) {
            return 0.0;
        }
        double geared = SERVER.tanThirstPerHeatGeared.get();
        double t = Math.pow(Math.max(0, Math.min(1, protection)), SERVER.tanThirstGearCurve.get());
        return bare * Math.pow(geared / bare, t);
    }

    /** TaN: 목마름 0 칸일 때 더위가 한 단계 오르내리는 간격(초) */
    public static int tanHeatStepSeconds() {
        return SERVER_SPEC.isLoaded() ? SERVER.tanHeatStepSeconds.get() : 10;
    }

    /** TaN: 내열 장비 4부위면 체온 상한 WARM 인가 */
    public static boolean tanArmorCap() {
        return !SERVER_SPEC.isLoaded() || SERVER.tanArmorCap.get();
    }

    /** Curios 연동이 켜져 있는가. 서버 설정을 아직 받지 않았으면 켬으로 본다. */
    public static boolean curiosEnabled() {
        return !SERVER_SPEC.isLoaded() || SERVER.curiosEnabled.get();
    }

    /** Distant Horizons 미리보기를 지금 단계의 모습으로 보여 주는가. */
    public static boolean dhPreviews() {
        return SERVER_SPEC.isLoaded() && SERVER.dhPreviews.get();
    }

    public static int dhMaxTickMillis() {
        return SERVER.dhMaxTickMillis.get();
    }

    public static int dhCacheMegabytes() {
        return SERVER.dhCacheMegabytes.get();
    }

    /** 허리띠 칸의 수통을 키로 마실 수 있는가. Curios 연동이 꺼져 있으면 칸을 찾지 못해 함께 꺼진다. */
    public static boolean beltDrink() {
        return !SERVER_SPEC.isLoaded() || SERVER.beltDrink.get();
    }

    private static boolean isSoundName(Object value) {
        return value instanceof String s && net.minecraft.resources.ResourceLocation.tryParse(s) != null;
    }

    private static boolean isColor(Object value) {
        return value instanceof String s && s.matches("#[0-9A-Fa-f]{6}");
    }

    /**
     * 서버 설정의 Ad Astra 행성별 태양 크기 표 (차원 → 배율). 행성과 그 궤도는 같은 값. SkyPacket 으로 보낸다.
     * 우리 태양계만 (글라시오 같은 다른 항성계는 태양을 바꾸지 않는다).
     */
    public static java.util.Map<String, Float> adAstraSunScales() {
        java.util.Map<String, Float> table = new java.util.TreeMap<>();
        float earth = SERVER.sunScaleEarthOrbit.get().floatValue();
        float moon = SERVER.sunScaleMoon.get().floatValue();
        float mars = SERVER.sunScaleMars.get().floatValue();
        float venus = SERVER.sunScaleVenus.get().floatValue();
        float mercury = SERVER.sunScaleMercury.get().floatValue();
        table.put("ad_astra:earth_orbit", earth);
        table.put("ad_astra:moon", moon);
        table.put("ad_astra:moon_orbit", moon);
        table.put("ad_astra:mars", mars);
        table.put("ad_astra:mars_orbit", mars);
        table.put("ad_astra:venus", venus);
        table.put("ad_astra:venus_orbit", venus);
        table.put("ad_astra:mercury", mercury);
        table.put("ad_astra:mercury_orbit", mercury);
        return table;
    }

    /** "dimension=stage" 항목인가 (삼켜진 행성 설정) */
    private static boolean isEngulfedEntry(Object value) {
        return value instanceof String text && parseEngulfedEntry(text) != null;
    }

    /** "dimension=stage" 를 읽는다. 틀리면 null. */
    @org.jetbrains.annotations.Nullable
    static java.util.Map.Entry<ResourceLocation, Stage> parseEngulfedEntry(String text) {
        int eq = text.indexOf('=');
        if (eq <= 0) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(text.substring(0, eq).trim());
        String stageId = text.substring(eq + 1).trim();
        if (id == null) {
            return null;
        }
        for (Stage stage : Stage.values()) {
            if (stage.id().equals(stageId)) {
                return java.util.Map.entry(id, stage);
            }
        }
        return null;
    }

    /** "#RRGGBB"를 0xRRGGBB로. 형식이 틀리면 fallback. */
    public static int parseColor(String value, int fallback) {
        if (value == null || !value.matches("#[0-9A-Fa-f]{6}")) {
            return fallback;
        }
        return Integer.parseInt(value.substring(1), 16);
    }

    public static final class Common {
        public final ForgeConfigSpec.ConfigValue<String> commandAlias;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            commandAlias = builder
                    .comment("Short alias for /solarapocalypseplus (lowercase letters, digits, _).",
                            "Leave empty to disable the alias. Requires a game restart.")
                    .define("commandAlias", "sap",
                            value -> value instanceof String s && s.matches("[a-z0-9_]*"));
            builder.pop();
        }
    }

    public static final class Client {
        public final ForgeConfigSpec.BooleanValue flashEnabled;
        public final ForgeConfigSpec.BooleanValue stabilizerStarAnimation;
        public final ForgeConfigSpec.DoubleValue flashMaxOpacity;
        public final ForgeConfigSpec.BooleanValue endEffectEnabled;
        public final ForgeConfigSpec.DoubleValue endWhiteOpacity;
        public final ForgeConfigSpec.BooleanValue skyEffectsEnabled;
        public final ForgeConfigSpec.DoubleValue[] sunSizeStart = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.DoubleValue[] sunSizeEnd = new ForgeConfigSpec.DoubleValue[Stage.values().length];

        /** 태양 크기 기본값 (유예~종말). 레거시 수치(최대 13배)를 새 단계에 옮긴 것. */
        private static final double[] DEFAULT_SUN_SIZE_START = {1.0, 1.1, 2.5, 9.5, 10.2, 13.0, 13.0};
        private static final double[] DEFAULT_SUN_SIZE_END = {1.0, 2.5, 9.5, 10.2, 13.0, 13.0, 13.0};

        public final ForgeConfigSpec.DoubleValue[] rednessStart = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.DoubleValue[] rednessEnd = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.ConfigValue<String> skyTint;
        public final ForgeConfigSpec.ConfigValue<String> fogTint;
        public final ForgeConfigSpec.ConfigValue<String> sunsetTint;
        public final ForgeConfigSpec.DoubleValue[] moonRednessStart = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.DoubleValue[] moonRednessEnd = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.ConfigValue<String> moonTint;
        public final ForgeConfigSpec.BooleanValue adAstraSky;
        public final ForgeConfigSpec.ConfigValue<String> adAstraSunGlowTint;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> adAstraDimensions;
        public final ForgeConfigSpec.BooleanValue adAstraEarth;
        /** 지구 후광 색: 1단계 … 종말, 복원 (유예는 Ad Astra 색 그대로) */
        @SuppressWarnings("unchecked")
        public final ForgeConfigSpec.ConfigValue<String>[] adAstraEarthGlow = new ForgeConfigSpec.ConfigValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue restoreAnimation;
        public final ForgeConfigSpec.IntValue restoreSeconds;
        public final ForgeConfigSpec.DoubleValue nebulaOpacity;
        public final ForgeConfigSpec.DoubleValue nebulaSize;
        public final ForgeConfigSpec.DoubleValue nebulaMaxSize;
        public final ForgeConfigSpec.ConfigValue<List<? extends Integer>> nebulaVariants;
        public final ForgeConfigSpec.BooleanValue shootingStars;
        public final ForgeConfigSpec.DoubleValue shootingStarBrightness;
        public final ForgeConfigSpec.BooleanValue restoreSounds;
        public final ForgeConfigSpec.DoubleValue restoreSoundVolume;
        public final ForgeConfigSpec.ConfigValue<String> restoreStartSound;
        public final ForgeConfigSpec.ConfigValue<String> restoreHumSound;
        public final ForgeConfigSpec.ConfigValue<String> restoreCollapseSound;
        public final ForgeConfigSpec.ConfigValue<String> restoreEndSound;
        public final ForgeConfigSpec.EnumValue<HeatHudMode> heatHud;
        public final ForgeConfigSpec.IntValue heatHudOffsetX;
        public final ForgeConfigSpec.IntValue heatHudOffsetY;
        public final ForgeConfigSpec.BooleanValue heatVignette;
        public final ForgeConfigSpec.IntValue heatVignetteStart;
        public final ForgeConfigSpec.DoubleValue heatVignetteMaxOpacity;
        public final ForgeConfigSpec.BooleanValue heatVignettePulse;
        public final ForgeConfigSpec.BooleanValue heatHaze;
        public final ForgeConfigSpec.IntValue heatHazeStartLevel;
        public final ForgeConfigSpec.DoubleValue heatHazeMaxStrength;
        public final ForgeConfigSpec.BooleanValue heatHazeMotion;
        public final ForgeConfigSpec.BooleanValue ashParticles;
        public final ForgeConfigSpec.IntValue ashRadius;
        public final ForgeConfigSpec.DoubleValue[] ashPerTick = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue steamParticles;
        public final ForgeConfigSpec.DoubleValue steamPerPuff;
        public final ForgeConfigSpec.BooleanValue heartbeat;
        public final ForgeConfigSpec.DoubleValue heartbeatVolume;
        public final ForgeConfigSpec.BooleanValue sweat;
        public final ForgeConfigSpec.DoubleValue umbrellaArmSwing;
        public final ForgeConfigSpec.BooleanValue canteenDrinkPose;
        public final ForgeConfigSpec.BooleanValue wind;
        public final ForgeConfigSpec.ConfigValue<String> windSound;
        public final ForgeConfigSpec.DoubleValue[] windVolume = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue crackle;
        public final ForgeConfigSpec.ConfigValue<String> crackleSound;
        public final ForgeConfigSpec.DoubleValue[] cracklePerSecond = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue rumble;
        public final ForgeConfigSpec.ConfigValue<String> rumbleSound;
        public final ForgeConfigSpec.EnumValue<Stage> rumbleStage;
        public final ForgeConfigSpec.IntValue rumbleInterval;

        /** 행성별 화면 효과 (40-1), Server.PLANETS 순서: 지구 궤도, 달, 달 궤도, 화성, 화성 궤도 */
        private static final double[] DEFAULT_PLANET_ASH = {0.0, 0.3, 0.0, 0.5, 0.0};
        /** 바람·타닥 소리: 공기가 있는 화성만 */
        private static final double[] DEFAULT_PLANET_WIND = {0.0, 0.0, 0.0, 0.5, 0.0};
        private static final double[] DEFAULT_PLANET_CRACKLE = {0.0, 0.0, 0.0, 0.5, 0.0};
        /** 울림: 땅으로 전해지므로 땅이 있는 달·화성만 */
        private static final boolean[] DEFAULT_PLANET_RUMBLE = {false, true, false, true, false};
        public final ForgeConfigSpec.BooleanValue[] planetHaze = new ForgeConfigSpec.BooleanValue[Server.PLANETS.length];
        public final ForgeConfigSpec.DoubleValue[] planetAshRate = new ForgeConfigSpec.DoubleValue[Server.PLANETS.length];
        public final ForgeConfigSpec.DoubleValue[] planetWindRate = new ForgeConfigSpec.DoubleValue[Server.PLANETS.length];
        public final ForgeConfigSpec.DoubleValue[] planetCrackleRate = new ForgeConfigSpec.DoubleValue[Server.PLANETS.length];
        public final ForgeConfigSpec.BooleanValue[] planetRumble = new ForgeConfigSpec.BooleanValue[Server.PLANETS.length];

        /** 바람 크기·타닥 소리 초당 횟수 기본값 (유예~종말) */
        private static final double[] DEFAULT_WIND_VOLUME = {0.0, 0.0, 0.0, 0.3, 0.5, 0.7, 0.9};
        private static final double[] DEFAULT_CRACKLE_PER_SECOND = {0.0, 0.0, 0.0, 0.2, 0.5, 1.0, 1.5};

        /** 재 입자 틱당 개수 기본값 (유예~종말) */
        private static final double[] DEFAULT_ASH_PER_TICK = {0.0, 0.0, 0.0, 1.0, 3.0, 6.0, 10.0};

        /** 하늘·안개·노을의 붉은 정도 기본값 (유예~종말). */
        private static final double[] DEFAULT_REDNESS_START = {0.0, 0.0, 0.1, 0.25, 0.4, 0.55, 0.7};
        private static final double[] DEFAULT_REDNESS_END = {0.0, 0.1, 0.25, 0.4, 0.55, 0.7, 0.7};

        Client(ForgeConfigSpec.Builder builder) {
            builder.comment("Accessibility settings. PHOTOSENSITIVITY WARNING:",
                    "this mod shows a full-screen white flash once when the apocalypse begins.");
            builder.push("accessibility");
            flashEnabled = builder
                    .comment("Show the full-screen flash. Set to false to disable it completely.")
                    .define("flashEnabled", true);
            flashMaxOpacity = builder
                    .comment("Maximum opacity of the flash (0.0 = invisible, 1.0 = fully white).",
                            "The vanilla 'Hide Lightning Flashes' option further reduces it to 20%.")
                    .defineInRange("flashMaxOpacity", 1.0, 0.0, 1.0);
            endEffectEnabled = builder
                    .comment("Doom END death effect: a big fire rises from the bottom of the screen as you lose health,",
                            "and the screen turns white when you die.")
                    .define("endEffectEnabled", true);
            endWhiteOpacity = builder
                    .comment("Doom END: opacity of the white light when you die (0.0 = none, 1.0 = fully white).",
                            "Turning on vanilla 'Hide Lightning Flashes' reduces it (and the fire) to 20%.")
                    .defineInRange("endWhiteOpacity", 1.0, 0.0, 1.0);
            heatHazeMotion = builder
                    .comment("Heat haze: the screen wobbles while you are hot. PHOTOSENSITIVITY / motion sickness:",
                            "set to false to turn it off completely.")
                    .define("heatHazeMotion", true);
            stabilizerStarAnimation = builder
                    .comment("Stellar stabilizer screen: the stars in the background drift slowly and twinkle.",
                            "Set to false for still stars.")
                    .define("stabilizerStarAnimation", true);
            builder.pop();

            builder.comment("Sky effects in the Overworld. Shader packs may ignore them.");
            builder.push("sky");
            skyEffectsEnabled = builder
                    .comment("Change the sun's size and texture and redden the sky, fog, sunset and moon as the stages advance.",
                            "false = vanilla sky.")
                    .define("skyEffectsEnabled", true);
            builder.comment("Sun size at the start of each stage (1.0 = vanilla).",
                    "Within a stage the size moves from the start value to the end value.",
                    "After restoration the sun returns to vanilla size.");
            builder.push("sunSizeStart");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                sunSizeStart[i] = builder.defineInRange(stage.id(), DEFAULT_SUN_SIZE_START[i], 0.1, 50.0);
            }
            builder.pop();
            builder.comment("Sun size at the end of each stage (1.0 = vanilla).");
            builder.push("sunSizeEnd");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                sunSizeEnd[i] = builder.defineInRange(stage.id(), DEFAULT_SUN_SIZE_END[i], 0.1, 50.0);
            }
            builder.pop();
            builder.comment("How far the daytime sky, fog and sunset move toward their tint colors at the start of each stage",
                    "(0.0 = vanilla, 1.0 = the tint color). Within a stage it moves from the start value to the end value.",
                    "Sky and fog keep their brightness, so nights stay dark. After restoration the sky returns to vanilla.");
            builder.push("rednessStart");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                rednessStart[i] = builder.defineInRange(stage.id(), DEFAULT_REDNESS_START[i], 0.0, 1.0);
            }
            builder.pop();
            builder.comment("Redness at the end of each stage (0.0 = vanilla, 1.0 = the tint color).");
            builder.push("rednessEnd");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                rednessEnd[i] = builder.defineInRange(stage.id(), DEFAULT_REDNESS_END[i], 0.0, 1.0);
            }
            builder.pop();
            skyTint = builder
                    .comment("Tint color of the daytime sky (#RRGGBB). Only the hue is used; the brightness stays vanilla.")
                    .define("skyTint", "#D2643C", SapConfig::isColor);
            fogTint = builder
                    .comment("Tint color of the fog (#RRGGBB). Only the hue is used. Not applied under water, lava or powder snow.")
                    .define("fogTint", "#B45A3C", SapConfig::isColor);
            sunsetTint = builder
                    .comment("Tint color of sunrise and sunset (#RRGGBB).")
                    .define("sunsetTint", "#FF2814", SapConfig::isColor);
            builder.comment("How far the moon moves from white toward moonTint at the start of each stage",
                    "(0.0 = vanilla, 1.0 = the tint color), as if lit by the reddening sun.",
                    "Within a stage it moves from the start value to the end value. After restoration the moon is white.");
            builder.push("moonRednessStart");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                moonRednessStart[i] = builder.defineInRange(stage.id(), DEFAULT_REDNESS_START[i], 0.0, 1.0);
            }
            builder.pop();
            builder.comment("Moon redness at the end of each stage (0.0 = vanilla, 1.0 = the tint color).");
            builder.push("moonRednessEnd");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                moonRednessEnd[i] = builder.defineInRange(stage.id(), DEFAULT_REDNESS_END[i], 0.0, 1.0);
            }
            builder.pop();
            moonTint = builder
                    .comment("Tint color of the moon (#RRGGBB). The moon texture is multiplied by it, so dark parts stay dark.")
                    .define("moonTint", "#FF6A46", SapConfig::isColor);
            builder.pop();

            builder.comment("Ad Astra skies (only when Ad Astra is installed): in the listed dimensions our sun grows and reddens",
                    "with the stages like in the Overworld (sunSizeStart/End, sun textures, no size limit, it may fill the sky),",
                    "and the restoration animation (blue sun, nebula, sounds) plays the same as in the Overworld.",
                    "Other star systems are not listed. Needs skyEffectsEnabled.");
            builder.push("adAstra");
            adAstraSky = builder
                    .comment("Change our sun in Ad Astra skies.")
                    .define("adAstraSky", true);
            adAstraSunGlowTint = builder
                    .comment("Color the glow around the sun moves toward as the stages advance (#RRGGBB), as far as the sky redness.",
                            "After restoration the glow turns blue.")
                    .define("adAstraSunGlowTint", "#FF3C14", SapConfig::isColor);
            adAstraDimensions = builder
                    .comment("Dimensions whose sky shows our sun (Ad Astra: orbit, Moon, Mars, Venus, Mercury).",
                            "Add planets of our solar system from data packs here.")
                    .defineListAllowEmpty(List.of("adAstraDimensions"), () -> List.of(
                                    "ad_astra:earth_orbit", "ad_astra:moon", "ad_astra:moon_orbit",
                                    "ad_astra:mars", "ad_astra:mars_orbit", "ad_astra:venus", "ad_astra:venus_orbit",
                                    "ad_astra:mercury", "ad_astra:mercury_orbit"),
                            o -> o instanceof String);
            adAstraEarth = builder
                    .comment("Earth seen from space (Ad Astra Earth texture) changes with the stages: yellowing, browning and clouds,",
                            "steam clouds and wildfires, white like Venus (stage 4), burnt rock with glowing cracks (last),",
                            "a lava ball (doom), and after restoration mostly the old Earth with a few scars. Grace keeps Ad Astra's Earth.",
                            "Made from Ad Astra's texture at runtime; a resource pack can give",
                            "solarapocalypseplus:textures/environment/earth_<stage_1..doom|restored>.png instead.")
                    .define("adAstraEarth", true);
            builder.comment("Glow behind Earth for each look (grace keeps Ad Astra's blue). Blended with the stage progress.");
            builder.push("adAstraEarthGlow");
            String[] earthGlowKeys = {"stage_1", "stage_2", "stage_3", "stage_4", "last", "doom", "restored"};
            String[] earthGlowDefaults = {"#4F86C8", "#8AA8C8", "#D0D8E0", "#FFFFF0", "#FF4020", "#FF8A20", "#3C7CDA"};
            for (int i = 0; i < earthGlowKeys.length; i++) {
                adAstraEarthGlow[i] = builder.define(earthGlowKeys[i], earthGlowDefaults[i], SapConfig::isColor);
            }
            builder.pop();
            builder.pop();

            builder.comment("Restoration animation in the Overworld: the sun shrinks slowly inside a nebula-like gas,",
                    "then shrinks suddenly and turns blue, and the sky returns to its normal color.",
                    "The server sends only the start time. Needs skyEffectsEnabled.");
            builder.push("restore");
            restoreAnimation = builder
                    .comment("Play the restoration animation. false = the blue sun appears at once.")
                    .define("restoreAnimation", true);
            restoreSeconds = builder
                    .comment("Length of the restoration animation in seconds.")
                    .defineInRange("restoreSeconds", 40, 1, 600);
            nebulaOpacity = builder
                    .comment("Opacity of the nebula gas around the sun.")
                    .defineInRange("nebulaOpacity", 0.8, 0.0, 1.0);
            nebulaSize = builder
                    .comment("Size of the nebula gas compared to the sun.")
                    .defineInRange("nebulaSize", 3.0, 0.5, 10.0);
            nebulaMaxSize = builder
                    .comment("Largest radius of one gas layer, in sky units (the gas sits 100 units away; 250 is about 68 degrees),",
                            "so the round edge of the gas stays inside the sky even around a huge sun instead of a wall over the horizon.")
                    .defineInRange("nebulaMaxSize", 250.0, 10.0, 2000.0);
            nebulaVariants = builder
                    .comment("Nebula gas pictures to use. Each of the 3 gas layers picks one at random when the animation starts.",
                            "0 = first picture (dusty pink), 1 = red dust, 2 = blue gas, 3 = violet to blue. Empty = 0 only.",
                            "Pictures: textures/environment/restore_nebula.png, restore_nebula_1.png … _3.png (resource packs can replace them).")
                    .defineListAllowEmpty(List.of("nebulaVariants"), () -> List.of(0, 1, 2, 3),
                            o -> o instanceof Integer n && n >= 0 && n <= 3);
            restoreSounds = builder
                    .comment("Play sounds with the restoration animation (vanilla Ambient/Environment volume).")
                    .define("restoreSounds", true);
            restoreSoundVolume = builder
                    .comment("Volume of the restoration sounds.")
                    .defineInRange("restoreSoundVolume", 1.0, 0.0, 1.0);
            restoreStartSound = builder
                    .comment("Sound name when the animation starts.")
                    .define("restoreStartSound", "minecraft:block.beacon.activate", SapConfig::isSoundName);
            restoreHumSound = builder
                    .comment("Sound name of the low hum that rises while the sun shrinks slowly (looped).")
                    .define("restoreHumSound", "minecraft:block.beacon.ambient", SapConfig::isSoundName);
            restoreCollapseSound = builder
                    .comment("Sound name when the sun starts to shrink suddenly.")
                    .define("restoreCollapseSound", "minecraft:block.conduit.deactivate", SapConfig::isSoundName);
            restoreEndSound = builder
                    .comment("Sound name when the sun has turned blue.")
                    .define("restoreEndSound", "minecraft:block.conduit.activate", SapConfig::isSoundName);
            builder.pop();

            builder.comment("Shooting stars in the night sky of the Overworld before restoration (a warning of meteors).",
                    "Everyone sees the same ones; how many and how long are in the server config (meteor.shootingStars).",
                    "They follow the vanilla star brightness: none in the day, dimmer in rain. Needs skyEffectsEnabled.");
            builder.push("shootingStars");
            shootingStars = builder
                    .comment("Show shooting stars.")
                    .define("shootingStars", true);
            shootingStarBrightness = builder
                    .comment("Brightness of the shooting stars.")
                    .defineInRange("shootingStarBrightness", 1.0, 0.0, 1.0);
            builder.pop();

            builder.comment("Heat number above the hotbar (between the health and food rows, one row up).",
                    "Its color shows the heat effect level. Hidden in creative and spectator mode.");
            builder.push("hud");
            heatHud = builder
                    .comment("When to show it: ALWAYS, WHEN_HOT (heat above 0) or OFF.")
                    .defineEnum("heatHud", HeatHudMode.OFF);
            heatHudOffsetX = builder
                    .comment("Moves it right (negative = left), in GUI pixels.")
                    .defineInRange("heatHudOffsetX", 0, -1000, 1000);
            heatHudOffsetY = builder
                    .comment("Moves it up (negative = down), in GUI pixels.")
                    .defineInRange("heatHudOffsetY", 0, -1000, 1000);
            builder.pop();

            builder.comment("Heat vignette: the screen edges turn red as your heat rises. Hidden in creative and spectator mode.");
            builder.push("vignette");
            heatVignette = builder
                    .comment("Show the heat vignette.")
                    .define("heatVignette", true);
            heatVignetteStart = builder
                    .comment("Heat (0-100) above which the vignette starts to show. It is strongest at 100.")
                    .defineInRange("heatVignetteStart", 40, 0, 99);
            heatVignetteMaxOpacity = builder
                    .comment("Opacity of the vignette at heat 100 (0.0 = invisible, 1.0 = full).")
                    .defineInRange("heatVignetteMaxOpacity", 0.6, 0.0, 1.0);
            heatVignettePulse = builder
                    .comment("Slowly pulse like a heartbeat during heat stroke (heat IV). PHOTOSENSITIVITY: set to false to keep it steady.")
                    .define("heatVignettePulse", true);
            builder.pop();

            builder.comment("Heat haze: the world on screen wobbles sideways, more toward the bottom, while you are hot.",
                    "No flashing. Overworld and planets (see planetEffects), hidden in creative and spectator mode and after restoration.",
                    "Shader packs may ignore it. See also accessibility.heatHazeMotion.");
            builder.push("haze");
            heatHaze = builder
                    .comment("Show the heat haze.")
                    .define("heatHaze", true);
            heatHazeStartLevel = builder
                    .comment("Heat effect level (1-4 = I-IV) at which the haze starts. It is strongest at IV.")
                    .defineInRange("heatHazeStartLevel", 2, 1, 4);
            heatHazeMaxStrength = builder
                    .comment("Strength of the haze at heat IV (0.0 = none, 1.0 = default, 2.0 = double).")
                    .defineInRange("heatHazeMaxStrength", 1.0, 0.0, 2.0);
            builder.pop();

            builder.comment("Ash particles drifting in the air around you, only where the sky is visible (overworld and planets, see planetEffects; before restoration).",
                    "Follows the vanilla particle setting: Decreased = half, Minimal = none.");
            builder.push("ash");
            ashParticles = builder
                    .comment("Show ash particles.")
                    .define("ashParticles", true);
            ashRadius = builder
                    .comment("Horizontal distance from you in which ash appears (blocks).")
                    .defineInRange("ashRadius", 16, 4, 64);
            builder.comment("Ash particles per tick in each stage (fractions are a chance).");
            builder.push("ashPerTick");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                ashPerTick[i] = builder.defineInRange(stage.id(), DEFAULT_ASH_PER_TICK[i], 0.0, 100.0);
            }
            builder.pop();
            builder.pop();

            builder.comment("Steam: white puffs where water evaporates (the server sends a sample of places per chunk).",
                    "Follows the vanilla particle setting: Decreased = half, Minimal = none.");
            builder.push("steam");
            steamParticles = builder
                    .comment("Show steam puffs.")
                    .define("steamParticles", true);
            steamPerPuff = builder
                    .comment("Particles per evaporated place sent by the server (fractions are a chance).")
                    .defineInRange("steamPerPuff", 3.0, 0.0, 20.0);
            builder.pop();

            builder.comment("Heat feedback for yourself: a heartbeat during heat stroke (heat IV) and sweat drops from heat II",
                    "(third person only). Not in creative, spectator or water.");
            builder.push("heatFeedback");
            heartbeat = builder
                    .comment("Play a heartbeat every second during heat stroke.")
                    .define("heartbeat", true);
            heartbeatVolume = builder
                    .comment("Heartbeat volume (also scaled by the vanilla Players volume).")
                    .defineInRange("heartbeatVolume", 0.6, 0.0, 1.0);
            sweat = builder
                    .comment("Show sweat drops around your head from heat II (third person only).")
                    .define("sweat", true);
            builder.pop();

            builder.comment("How players holding an umbrella look in third person.");
            builder.push("umbrellaPose");
            umbrellaArmSwing = builder
                    .comment("How much the arm holding an umbrella swings while walking, compared to an empty hand.",
                            "0.0 = still, 0.5 = like any other item.")
                    .defineInRange("umbrellaArmSwing", 0.1, 0.0, 1.0);
            builder.pop();

            builder.comment("How players drinking from a canteen look in third person.");
            builder.push("canteenPose");
            canteenDrinkPose = builder
                    .comment("Raise the arm to the mouth when drinking a held canteen (item tag solarapocalypseplus:belt_drinks).",
                            "Vanilla has no third person drinking pose. Drinking from the belt always shows it.")
                    .define("canteenDrinkPose", true);
            builder.pop();

            builder.comment("Ambient sounds in the overworld and on planets (see planetEffects) before restoration (vanilla Ambient/Environment volume).",
                    "Sound names can be any sound event, e.g. from a resource pack or another mod.");
            builder.push("ambient");
            wind = builder
                    .comment("A looping wind sound where the sky is visible. It fades out indoors and underground.")
                    .define("wind", true);
            windSound = builder
                    .comment("Sound name of the wind loop.")
                    .define("windSound", "minecraft:ambient.basalt_deltas.loop", SapConfig::isSoundName);
            builder.comment("Wind volume in each stage (0.0 = none).");
            builder.push("windVolume");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                windVolume[i] = builder.defineInRange(stage.id(), DEFAULT_WIND_VOLUME[i], 0.0, 1.0);
            }
            builder.pop();
            crackle = builder
                    .comment("Crackling sounds around you where the sky is visible.")
                    .define("crackle", true);
            crackleSound = builder
                    .comment("Sound name of the crackling.")
                    .define("crackleSound", "minecraft:block.campfire.crackle", SapConfig::isSoundName);
            builder.comment("Crackles per second in each stage (on average).");
            builder.push("cracklePerSecond");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                cracklePerSecond[i] = builder.defineInRange(stage.id(), DEFAULT_CRACKLE_PER_SECOND[i], 0.0, 20.0);
            }
            builder.pop();
            rumble = builder
                    .comment("A low rumble now and then where the sky is not visible (underground, indoors).")
                    .define("rumble", true);
            rumbleSound = builder
                    .comment("Sound name of the rumble.")
                    .define("rumbleSound", "minecraft:ambient.basalt_deltas.additions", SapConfig::isSoundName);
            rumbleStage = builder
                    .comment("First stage with the rumble.")
                    .defineEnum("rumbleStage", Stage.LAST);
            rumbleInterval = builder
                    .comment("Average seconds between rumbles.")
                    .defineInRange("rumbleInterval", 20, 1, 3600);
            builder.pop();

            builder.comment("Screen and sound effects on other places of our solar system (Ad Astra), before restoration.",
                    "They follow that world's stage (capped at the server's planetMaxStage) and the haze, ash and ambient",
                    "settings above; these values are multiplied on top (Overworld = 1). Other dimensions have none.");
            builder.push("planetEffects");
            for (int i = 0; i < Server.PLANETS.length; i++) {
                builder.comment(Server.PLANETS[i][0]);
                builder.push(Server.PLANETS[i][1]);
                planetHaze[i] = builder
                        .comment("Show the heat haze here while you are hot.")
                        .define("planetHaze", true);
                planetAshRate[i] = builder
                        .comment("Ash particle count multiplier. 0 = none.")
                        .defineInRange("planetAshRate", DEFAULT_PLANET_ASH[i], 0.0, 10.0);
                planetWindRate[i] = builder
                        .comment("Wind volume multiplier (the result is at most 1). 0 = none.")
                        .defineInRange("planetWindRate", DEFAULT_PLANET_WIND[i], 0.0, 10.0);
                planetCrackleRate[i] = builder
                        .comment("Crackling frequency multiplier. 0 = none.")
                        .defineInRange("planetCrackleRate", DEFAULT_PLANET_CRACKLE[i], 0.0, 10.0);
                planetRumble[i] = builder
                        .comment("Play the rumble here where the sky is not visible.")
                        .define("planetRumble", DEFAULT_PLANET_RUMBLE[i]);
                builder.pop();
            }
            builder.pop();
        }

        /** Server.PLANETS 에서 이 차원의 순번. 없으면 -1. */
        private static int planetIndex(ResourceKey<Level> dimension) {
            String id = dimension.location().toString();
            for (int i = 0; i < Server.PLANETS.length; i++) {
                if (Server.PLANETS[i][0].equals(id)) {
                    return i;
                }
            }
            return -1;
        }

        /** 이 차원의 배율: 오버월드 1, 행성은 설정, 그 밖 0. */
        private static double planetRate(ForgeConfigSpec.DoubleValue[] rates, ResourceKey<Level> dimension) {
            if (dimension == Level.OVERWORLD) {
                return 1.0;
            }
            int i = planetIndex(dimension);
            return i < 0 ? 0.0 : rates[i].get();
        }

        /** 이 차원에서 켜져 있는가: 오버월드 켬, 행성은 설정, 그 밖 끔. */
        private static boolean planetFlag(ForgeConfigSpec.BooleanValue[] flags, ResourceKey<Level> dimension) {
            if (dimension == Level.OVERWORLD) {
                return true;
            }
            int i = planetIndex(dimension);
            return i >= 0 && flags[i].get();
        }

        public boolean hazeIn(ResourceKey<Level> dimension) {
            return planetFlag(planetHaze, dimension);
        }

        public boolean rumbleIn(ResourceKey<Level> dimension) {
            return planetFlag(planetRumble, dimension);
        }

        public double ashRate(ResourceKey<Level> dimension) {
            return planetRate(planetAshRate, dimension);
        }

        public double windRate(ResourceKey<Level> dimension) {
            return planetRate(planetWindRate, dimension);
        }

        public double crackleRate(ResourceKey<Level> dimension) {
            return planetRate(planetCrackleRate, dimension);
        }
    }

    public static final class Server {
        /** 별똥별 분당 평균 개수 기본값 (유예~종말). 3단계는 메테오(4단계)보다 한 단계 앞선 예고 */
        private static final double[] DEFAULT_SHOOTING_STARS_PER_MINUTE = {0.0, 0.0, 0.0, 10.0, 40.0, 120.0, 300.0};
        public final ForgeConfigSpec.DoubleValue[] shootingStarsPerMinute = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.DoubleValue shootingStarMaxLength;
        public final ForgeConfigSpec.BooleanValue curiosEnabled;
        public final ForgeConfigSpec.BooleanValue beltDrink;
        public final ForgeConfigSpec.BooleanValue dhPreviews;
        public final ForgeConfigSpec.IntValue dhMaxTickMillis;
        public final ForgeConfigSpec.IntValue dhCacheMegabytes;
        public final ForgeConfigSpec.DoubleValue sunScaleEarthOrbit;
        public final ForgeConfigSpec.DoubleValue sunScaleMoon;
        public final ForgeConfigSpec.DoubleValue sunScaleMars;
        public final ForgeConfigSpec.DoubleValue sunScaleVenus;
        public final ForgeConfigSpec.DoubleValue sunScaleMercury;
        public final ForgeConfigSpec.EnumValue<TemperatureSystem> temperatureSystem;
        public final ForgeConfigSpec.IntValue[] tanSteps = new ForgeConfigSpec.IntValue[4];
        public final ForgeConfigSpec.DoubleValue tanStrokeDamage;
        public final ForgeConfigSpec.DoubleValue tanThirstPerHeat;
        public final ForgeConfigSpec.DoubleValue tanThirstPerHeatGeared;
        public final ForgeConfigSpec.DoubleValue tanThirstGearCurve;
        public final ForgeConfigSpec.IntValue tanHeatStepSeconds;
        public final ForgeConfigSpec.BooleanValue tanArmorCap;
        public final ForgeConfigSpec.BooleanValue rememberHighestDay;
        public final ForgeConfigSpec.IntValue stage1StartDay;
        public final ForgeConfigSpec.IntValue stage2StartDay;
        public final ForgeConfigSpec.IntValue stage3StartDay;
        public final ForgeConfigSpec.IntValue stage4StartDay;
        public final ForgeConfigSpec.IntValue lastStartDay;
        public final ForgeConfigSpec.IntValue doomStartDay;
        public final ForgeConfigSpec.BooleanValue doomEnabled;
        public final ForgeConfigSpec.EnumValue<DoomMode> doomMode;
        public final ForgeConfigSpec.DoubleValue endDamage;

        public final ForgeConfigSpec.DoubleValue[] sunRate = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue[] ambientMinY = new ForgeConfigSpec.IntValue[Stage.values().length];
        public final ForgeConfigSpec.DoubleValue[] ambientRate = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue[] fireSky = new ForgeConfigSpec.BooleanValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue[] fireMinY = new ForgeConfigSpec.IntValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue[] rainAllowed = new ForgeConfigSpec.BooleanValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue[] heatStroke = new ForgeConfigSpec.BooleanValue[Stage.values().length];

        public final ForgeConfigSpec.BooleanValue interpolateWithinStage;
        public final ForgeConfigSpec.DoubleValue shadeCooling;
        public final ForgeConfigSpec.DoubleValue rainCooling;
        public final ForgeConfigSpec.DoubleValue waterCooling;
        public final ForgeConfigSpec.IntValue level1;
        public final ForgeConfigSpec.IntValue level2;
        public final ForgeConfigSpec.IntValue level3;
        public final ForgeConfigSpec.IntValue level4;
        public final ForgeConfigSpec.DoubleValue heatStrokeDamage;
        public final ForgeConfigSpec.IntValue drinkSmall;
        public final ForgeConfigSpec.IntValue drinkMedium;
        public final ForgeConfigSpec.IntValue drinkLarge;

        public final ForgeConfigSpec.BooleanValue charredConversion;
        public final ForgeConfigSpec.DoubleValue[] charredSpawnChance = new ForgeConfigSpec.DoubleValue[Stage.values().length];

        public final ForgeConfigSpec.BooleanValue entitiesEnabled;
        public final ForgeConfigSpec.EnumValue<Stage> entitiesStartStage;
        public final ForgeConfigSpec.IntValue entityCheckInterval;
        public final ForgeConfigSpec.IntValue[] itemWarningTime = new ForgeConfigSpec.IntValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue[] objectWarningTime = new ForgeConfigSpec.IntValue[Stage.values().length];
        public final ForgeConfigSpec.BooleanValue projectilesSpreadFire;

        public final ForgeConfigSpec.BooleanValue relayFlameEnabled;
        public final ForgeConfigSpec.BooleanValue netherEnabled;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> engulfedDimensions;
        public final ForgeConfigSpec.DoubleValue engulfedDamage;
        /** Ad Astra 행성별 기후: 차원 id, 설정 키, 위험도, 최대 단계, 추위 없어지는 단계 */
        public static final String[][] PLANETS = {
                {"ad_astra:earth_orbit", "planetEarthOrbit"}, {"ad_astra:moon", "planetMoon"},
                {"ad_astra:moon_orbit", "planetMoonOrbit"}, {"ad_astra:mars", "planetMars"},
                {"ad_astra:mars_orbit", "planetMarsOrbit"}};
        private static final double[] PLANET_DANGER = {0.9, 0.6, 0.5, 0.2, 0.1};
        private static final Stage[] PLANET_MAX = {Stage.DOOM, Stage.LAST, Stage.LAST, Stage.STAGE_1, Stage.STAGE_1};
        private static final Stage[] PLANET_NO_COLD = {Stage.STAGE_1, Stage.STAGE_1, Stage.STAGE_1, Stage.LAST,
                Stage.LAST};
        /**
         * 행성별 배율 (39-3·39-5·39-7): 풍화, 발화, 용융, 물 증발, 메테오, 별똥별. 대기가 없으면 풍화·증발은 빠르고 불은 덜 붙고,
         * 메테오가 타서 없어지지 않아 더 많이 떨어진다.
         */
        private static final String[] PLANET_RATE_KEYS = {"weatheringRate", "burningRate", "meltingRate",
                "evaporationRate", "meteorRate", "shootingStarRate"};
        private static final double[][] PLANET_RATES = {
                {1.5, 0.5, 1.0, 2.0, 2.0, 2.0}, {1.5, 0.5, 1.0, 2.0, 20.0, 2.0}, {1.5, 0.5, 1.0, 2.0, 20.0, 2.0},
                {1.2, 0.5, 1.0, 1.5, 1.0, 1.0}, {1.5, 0.5, 1.0, 2.0, 1.0, 1.0}};
        /** 대기가 없는 곳: 별똥별이 낮에도 보인다. 달·궤도는 켬, 화성은 끔. */
        private static final boolean[] PLANET_AIRLESS = {true, true, true, false, true};
        public final ForgeConfigSpec.BooleanValue[] planetAirless = new ForgeConfigSpec.BooleanValue[PLANETS.length];
        public final ForgeConfigSpec.DoubleValue[][] planetRates =
                new ForgeConfigSpec.DoubleValue[PLANETS.length][PLANET_RATE_KEYS.length];
        public final ForgeConfigSpec.DoubleValue[] planetDanger = new ForgeConfigSpec.DoubleValue[PLANETS.length];
        @SuppressWarnings("unchecked")
        public final ForgeConfigSpec.EnumValue<Stage>[] planetMaxStage = new ForgeConfigSpec.EnumValue[PLANETS.length];
        @SuppressWarnings("unchecked")
        public final ForgeConfigSpec.EnumValue<Stage>[] planetNoColdFrom = new ForgeConfigSpec.EnumValue[PLANETS.length];
        public final ForgeConfigSpec.IntValue comfortTemperature;
        public final ForgeConfigSpec.DoubleValue scorchingDamage;
        public final ForgeConfigSpec.IntValue scorchingRange;
        public final ForgeConfigSpec.BooleanValue fallEnabled;
        public final ForgeConfigSpec.DoubleValue[] fallInterval = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue[] sizeWeight = new ForgeConfigSpec.IntValue[MeteorSize.values().length];
        public final ForgeConfigSpec.DoubleValue[] explosionPower = new ForgeConfigSpec.DoubleValue[MeteorSize.values().length];
        public final ForgeConfigSpec.IntValue minDistance;
        public final ForgeConfigSpec.BooleanValue smashEntities;
        public final ForgeConfigSpec.DoubleValue entityDamage;
        public final ForgeConfigSpec.IntValue compassSearchRadius;
        public final ForgeConfigSpec.IntValue compassCooldown;
        public final ForgeConfigSpec.IntValue compassFailCooldown;
        public final ForgeConfigSpec.BooleanValue oldMeteors;
        public final ForgeConfigSpec.BooleanValue recentMeteors;
        public final ForgeConfigSpec.DoubleValue[] recentChance = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue[] craterRadius = new ForgeConfigSpec.IntValue[MeteorSize.values().length];
        public final ForgeConfigSpec.BooleanValue endEnabled;

        public final ForgeConfigSpec.EnumValue<Stage> clothUmbrellaWearStage;
        public final ForgeConfigSpec.IntValue clothUmbrellaWear;
        public final ForgeConfigSpec.IntValue reflectiveUmbrellaWear;
        public final ForgeConfigSpec.DoubleValue reflectiveUmbrellaAmbient;
        public final ForgeConfigSpec.IntValue canteenCapacity;
        public final ForgeConfigSpec.DoubleValue wetHoodSun;
        public final ForgeConfigSpec.DoubleValue wetHoodAmbient;
        public final ForgeConfigSpec.IntValue wetHoodSeconds;
        public final ForgeConfigSpec.DoubleValue armorAmbientPerPiece;
        public final ForgeConfigSpec.DoubleValue maxAmbientReduction;
        public final ForgeConfigSpec.IntValue armorWear;
        public final ForgeConfigSpec.IntValue observerTrackStart;
        public final ForgeConfigSpec.IntValue observerTrackEnd;
        public final ForgeConfigSpec.IntValue observerCheckInterval;
        public final ForgeConfigSpec.BooleanValue observerRainObscures;
        public final ForgeConfigSpec.IntValue gravityMaxY;
        public final ForgeConfigSpec.IntValue gravityMeasureTime;
        public final ForgeConfigSpec.IntValue gravityCheckInterval;
        public final ForgeConfigSpec.IntValue collectorChargeTime;
        public final ForgeConfigSpec.DoubleValue[] collectorChargeRate = new ForgeConfigSpec.DoubleValue[Stage.values().length];
        public final ForgeConfigSpec.IntValue collectorCheckInterval;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> stabilizerExcludedDimensions;
        public final ForgeConfigSpec.IntValue stabilizerRequiredCells;
        public final ForgeConfigSpec.IntValue stabilizerChargeTime;
        public final ForgeConfigSpec.IntValue stabilizerCheckInterval;
        public final ForgeConfigSpec.BooleanValue stabilizerNeedsOpenSky;
        public final ForgeConfigSpec.DoubleValue stabilizerDecayPerDay;

        public final BlockConfig blocks;

        Server(ForgeConfigSpec.Builder builder) {
            builder.push("general");
            rememberHighestDay = builder
                    .comment("Day = dayTime / 24000 + 1.",
                            "false: the stage follows the world time. Rewinding time (e.g. /time set day,",
                            "  which sets dayTime to 1000) also rewinds the stage. Changed blocks are not restored.",
                            "true: the highest day reached is remembered and the stage never goes back.",
                            "/solarapocalypseplus day <N> always moves both.")
                    .define("rememberHighestDay", false);
            builder.pop();

            builder.push("stages");
            builder.comment("Start day of each stage. Day 1 is always the grace period.",
                    "Values must be strictly increasing; otherwise the default schedule is used.");
            stage1StartDay = builder.defineInRange("stage1StartDay", 2, 2, 100000);
            stage2StartDay = builder.defineInRange("stage2StartDay", 9, 2, 100000);
            stage3StartDay = builder.defineInRange("stage3StartDay", 16, 2, 100000);
            stage4StartDay = builder.defineInRange("stage4StartDay", 23, 2, 100000);
            lastStartDay = builder.defineInRange("lastStartDay", 30, 2, 100000);
            doomStartDay = builder.defineInRange("doomStartDay", 37, 2, 100000);
            doomEnabled = builder
                    .comment("If false, the last stage lasts forever.")
                    .define("doomEnabled", true);
            doomMode = builder
                    .comment("How the doom stage ends the world.",
                            "SURVIVE: the danger lines above apply (default fire line Y-32); you can live below them.",
                            "BURN: no height limit. Entities burn everywhere except in water, block chains and water",
                            "evaporation reach the bottom of the world.",
                            "END: every living thing in the Overworld burns, even in water, and takes endDamage until it dies.",
                            "Players who die in the Overworld come back in spectator mode.")
                    .defineEnum("doomMode", DoomMode.SURVIVE);
            endDamage = builder
                    .comment("END: damage per second to every living thing in the Overworld (ignores armor and effects).")
                    .defineInRange("endDamage", 2.0, 0.0, 1000.0);
            builder.pop();

            builder.comment("Danger lines per stage (overworld only). Heat ranges from 0 to " + HeatModel.MAX + ".",
                    "sunRate: heat per second when exposed to the sky during the day (not in rain). 0 = off.",
                    "ambientMinY: entities at or above this Y gain ambient heat, day and night.",
                    "ambientRate: heat per second above the ambient line. Sun and ambient heat add up.",
                    "fireSky: entities exposed to the sky during the day are set on fire.",
                    "fireMinY: entities at or above this Y are set on fire, day and night.",
                    "rainAllowed: if false, rain never starts in the overworld (no gamerule is changed).",
                    "heatStroke: if true, Heat IV (heat stroke damage) can occur. If false, Heat stops at III.",
                    "Y values: " + DangerLine.OFF + " = off, " + DangerLine.EVERYWHERE + " = everywhere.",
                    "Nothing is set on fire in water, rain or bubble columns. Fire Resistance blocks fire damage.");
            builder.push("danger");
            for (Stage stage : Stage.values()) {
                DangerLine def = DangerTable.DEFAULT.get(stage);
                int i = stage.ordinal();
                builder.push(stage.id());
                sunRate[i] = builder.defineInRange("sunRate", def.sunRate(), 0.0, HeatModel.MAX);
                ambientMinY[i] = builder.defineInRange("ambientMinY", def.ambientMinY(),
                        DangerLine.EVERYWHERE, DangerLine.OFF);
                ambientRate[i] = builder.defineInRange("ambientRate", def.ambientRate(), 0.0, HeatModel.MAX);
                fireSky[i] = builder.define("fireSky", def.fireSky());
                fireMinY[i] = builder.defineInRange("fireMinY", def.fireMinY(),
                        DangerLine.EVERYWHERE, DangerLine.OFF);
                rainAllowed[i] = builder.define("rainAllowed", def.rainAllowed());
                heatStroke[i] = builder.define("heatStroke", def.heatStroke());
                builder.pop();
            }
            builder.pop();

            HeatModel d = HeatModel.DEFAULT;
            builder.comment("Built-in heat system. Players are updated every second, mobs every 2 seconds.",
                    "Entity types in the tag #solarapocalypseplus:heat_immune never gain heat.",
                    "Undead and entity types in #solarapocalypseplus:no_heat_stroke take no heat stroke damage.");
            builder.push("heat");
            interpolateWithinStage = builder
                    .comment("true: heat rates rise smoothly from this stage's value to the next stage's value.",
                            "false: heat rates change only when the stage changes.")
                    .define("interpolateWithinStage", d.interpolate());
            shadeCooling = builder.comment("Heat lost per second when not gaining heat.")
                    .defineInRange("shadeCooling", d.shadeCooling(), 0.0, HeatModel.MAX);
            rainCooling = builder.comment("Heat lost per second while standing in rain. No heat is gained in rain.")
                    .defineInRange("rainCooling", d.rainCooling(), 0.0, HeatModel.MAX);
            waterCooling = builder.comment("Heat lost per second in water. Water also removes the Heat effect.")
                    .defineInRange("waterCooling", d.waterCooling(), 0.0, HeatModel.MAX);
            builder.comment("Heat needed for Heat I / II / III / IV. Must satisfy level1 < level2 < level3 < level4.",
                    "Heat IV only appears in stages where heatStroke = true, and means heat stroke damage.");
            level1 = builder.defineInRange("level1", d.level1(), 1, HeatModel.MAX);
            level2 = builder.defineInRange("level2", d.level2(), 1, HeatModel.MAX);
            level3 = builder.defineInRange("level3", d.level3(), 1, HeatModel.MAX);
            level4 = builder.defineInRange("level4", d.level4(), 1, HeatModel.MAX);
            heatStrokeDamage = builder
                    .comment("Damage per second at Heat IV. Ignores armor. 0 = off.")
                    .defineInRange("heatStrokeDamage", d.strokeDamage(), 0.0, 100.0);
            builder.comment("Heat removed by consuming items in the tags",
                    "#solarapocalypseplus:drinks/small, /medium, /large.");
            drinkSmall = builder.defineInRange("drinkSmall", d.drinkSmall(), 0, HeatModel.MAX);
            drinkMedium = builder.defineInRange("drinkMedium", d.drinkMedium(), 0, HeatModel.MAX);
            drinkLarge = builder.defineInRange("drinkLarge", d.drinkLarge(), 0, HeatModel.MAX);
            builder.pop();

            builder.comment("Charred: a zombie variant immune to fire and heat.");
            builder.push("charred");
            charredConversion = builder
                    .comment("A zombie at Heat IV that burns to death (not killed by a player or mob)",
                            "rises again as a Charred.")
                    .define("conversionEnabled", true);
            builder.comment("Chance (0.0 ~ 1.0) that a naturally spawning zombie in the overworld",
                    "is replaced by a Charred, per stage.");
            builder.push("spawnChance");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                charredSpawnChance[i] = builder.defineInRange(stage.id(),
                        CharredRules.DEFAULT_SPAWN_CHANCE[i], 0.0, 1.0);
            }
            builder.pop();
            builder.pop();

            builder.comment("Non-living entities in the danger zone (same fire rules as mobs).");
            builder.push("entities");
            entitiesEnabled = builder
                    .comment("Dropped items burn, snowballs evaporate, item frames, paintings, armor stands, boats",
                            "and minecarts burn down, and arrows catch fire in the danger zone.",
                            "Tags: #heat/burns, #heat/evaporates, #heat/ignites, #heat/immune (no effect).")
                    .define("entitiesEnabled", true);
            entitiesStartStage = builder
                    .comment("First stage in which non-living entities are affected.")
                    .defineEnum("entitiesStartStage", Stage.STAGE_3);
            entityCheckInterval = builder
                    .comment("Ticks between checks of each burning entity (20 = 1 second).")
                    .defineInRange("entityCheckInterval", 20, 1, 1200);
            builder.comment("A dropped item looks on fire as soon as it enters the danger zone (no damage),",
                    "and really burns after this many seconds, per stage. 0 = burns at once.");
            builder.push("itemWarningTime");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                itemWarningTime[i] = builder.defineInRange(stage.id(), EntityHeat.DEFAULT_WARNING_SECONDS[i], 0, 3600);
            }
            builder.pop();
            builder.comment("Item frames, paintings, armor stands, boats and minecarts look on fire as soon as they",
                    "enter the danger zone (no damage), and break after this many seconds, per stage,",
                    "dropping themselves and their contents. 0 = breaks at once.");
            builder.push("objectWarningTime");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                objectWarningTime[i] = builder.defineInRange(stage.id(), EntityHeat.DEFAULT_WARNING_SECONDS[i], 0, 3600);
            }
            builder.pop();
            projectilesSpreadFire = builder
                    .comment("An arrow set on fire in the danger zone lights a fire where it sticks in a flammable block.",
                            "Fire spread itself follows the doFireTick game rule.")
                    .define("projectilesSpreadFire", true);
            builder.pop();

            builder.comment("Relay Flame: a shared respawn block that does not burn or melt.");
            builder.push("relayFlame");
            relayFlameEnabled = builder
                    .comment("Players without a usable bed (or respawn anchor), and players joining for the first time,",
                            "start next to the most recently placed Relay Flame in any dimension.",
                            "If it is broken, the one placed before it is used, then the world spawn.",
                            "false = the Relay Flame is only a light-giving block.")
                    .define("relayFlameEnabled", true);
            builder.pop();

            builder.comment("Nether and End. While closed, portals still open, but nothing can travel into them",
                    "(leaving is allowed): a portal something tries to use breaks (end portal frames drop their eyes).",
                    "Both open again once the sun is restored.");
            builder.comment("Compatibility with other mods. Each one works only when that mod is installed.");
            builder.push("compat");
            curiosEnabled = builder
                    .comment("Curios: the wet hood, heat resistant armor and canteen also work in Curios slots,",
                            "with the same effects as in the armor slots, and are drawn on the player.",
                            "false = gear in Curios slots does nothing and is not drawn (the slots stay).")
                    .define("curiosEnabled", true);
            beltDrink = builder
                    .comment("Curios: a canteen in the belt slot (item tag solarapocalypseplus:belt_drinks) can be drunk by holding a key,",
                            "without taking it in hand. It uses up water and works like drinking by hand.")
                    .define("beltDrink", true);
            dhPreviews = builder
                    .comment("Distant Horizons: distant previews (LODs) are made to look like the current stage, and when the stage changes,",
                            "the previews on screen are shown again in the new stage, nearest first (singleplayer).",
                            "Chunks that were really generated keep their preview. Distant Horizons also keeps making distant land",
                            "while many blocks are changing, which uses more CPU in late stages.")
                    .define("dhPreviews", true);
            dhMaxTickMillis = builder
                    .comment("Distant Horizons: keep making distant land while the average server tick is shorter than this (ms).",
                            "Distant Horizons itself stops at 25 or at a few long ticks, which the changing blocks of late stages always reach.",
                            "Lower = less stutter, but distant land may stop appearing. 0 = leave it to Distant Horizons.")
                    .defineInRange("dhMaxTickMillis", 45, 0, 1000);
            dhCacheMegabytes = builder
                    .comment("Distant Horizons: memory (MB) for remembering distant previews already made to look like the current stage.",
                            "Distant Horizons reads the same area again many times while distant land is being made.",
                            "Lower = less memory, but distant land appears more slowly in late stages. 0 = remember nothing.")
                    .defineInRange("dhCacheMegabytes", 64, 0, 1024);
            temperatureSystem = builder
                    .comment("Which system handles player body temperature.",
                            "AUTO = Tough As Nails if it is installed with temperature on, otherwise built in.",
                            "BUILTIN = always built in. TOUGH_AS_NAILS = Tough As Nails (built in with a warning if missing).",
                            "With Tough As Nails, heat still builds up the same way and players still get the heat effect,",
                            "but the heat effect raises their TaN temperature, and TaN hyperthermia does the damage.",
                            "Mobs always use the built in system.")
                    .defineEnum("temperatureSystem", TemperatureSystem.AUTO);
            builder.comment("Tough As Nails: how many temperature levels (ICY, COLD, NEUTRAL, WARM, HOT) each heat effect level adds.");
            builder.push("tanSteps");
            int[] defaultSteps = {1, 2, 3, 4};
            String[] stepNames = {"heat1", "heat2", "heat3", "heat4"};
            for (int i = 0; i < tanSteps.length; i++) {
                tanSteps[i] = builder.defineInRange(stepNames[i], defaultSteps[i], 0, 4);
            }
            builder.pop();
            tanStrokeDamage = builder
                    .comment("Tough As Nails: share of this mod's heat stroke damage (heat IV) players still take.",
                            "0 = none (TaN hyperthermia does the damage), 1 = full (both).")
                    .defineInRange("tanStrokeDamage", 0.0, 0.0, 1.0);
            tanThirstPerHeat = builder
                    .comment("Tough As Nails: players do not use this mod's heat value. Heat that would build up drains thirst instead,",
                            "this many thirst points per heat point without heat gear (hydration is emptied), so thirst drops faster",
                            "in later stages and in strong sun. Shade, rain and water stop the drain.",
                            "For reference: a TaN water canteen gives 3 thirst, this mod's canteen sip removes 30 heat,",
                            "so 0.1 means about as many drinks as without TaN. Default 0.5 = about 5 times as many.")
                    .defineInRange("tanThirstPerHeat", 0.5, 0.0, 20.0);
            tanThirstPerHeatGeared = builder
                    .comment("Tough As Nails: thirst points per heat point at full gear protection (ambient heat reduction at its cap,",
                            "e.g. 4 heat armor pieces). Gear in between moves from tanThirstPerHeat toward this value.",
                            "Default 0.08 = a little fewer drinks than without TaN.")
                    .defineInRange("tanThirstPerHeatGeared", 0.08, 0.0, 20.0);
            tanThirstGearCurve = builder
                    .comment("Tough As Nails: curve from no gear to full protection. Thirst per heat =",
                            "tanThirstPerHeat * (tanThirstPerHeatGeared / tanThirstPerHeat) ^ (protection ^ curve).",
                            "Default 1.25: wet hood alone about 1.5 times the drinks without TaN, 2 heat armor pieces about 2 times.")
                    .defineInRange("tanThirstGearCurve", 1.25, 0.1, 10.0);
            tanHeatStepSeconds = builder
                    .comment("Tough As Nails: once thirst is empty, players exposed to heat get heat I right away,",
                            "then one more level every this many seconds (heat IV only from stage 3). In shade or rain it drops",
                            "one level every this many seconds. Drinking (thirst above 0) or water clears it at once.")
                    .defineInRange("tanHeatStepSeconds", 10, 1, 600);
            tanArmorCap = builder
                    .comment("Tough As Nails: with all four heat resistant armor pieces, the TaN temperature never goes above WARM",
                            "(no hyperthermia, even in hot biomes or near lava).")
                    .define("tanArmorCap", true);

            builder.comment("Ad Astra: sun size seen from each planet of our solar system (the planet and its orbit),",
                    "multiplied on top of Ad Astra's own size and the stage size. 1 = unchanged.",
                    "Sent to every player so all see the same sun.");
            builder.push("adAstraSunScale");
            sunScaleEarthOrbit = builder.defineInRange("sunScaleEarthOrbit", 1.0, 0.01, 10.0);
            sunScaleMoon = builder.defineInRange("sunScaleMoon", 1.0, 0.01, 10.0);
            sunScaleMars = builder.defineInRange("sunScaleMars", 0.333, 0.01, 10.0);
            sunScaleVenus = builder.defineInRange("sunScaleVenus", 1.0, 0.01, 10.0);
            sunScaleMercury = builder.defineInRange("sunScaleMercury", 1.0, 0.01, 10.0);
            builder.pop();

            builder.comment("Ad Astra: climate on other worlds of our solar system. Same sun, so the same stages, danger table,",
                    "fire lines and heat stroke as the Overworld (the Overworld is danger 1, no stage limit).",
                    "Farther from the sun, a world never goes past its max stage (later stages count as the end of it,",
                    "so the doom END burn only happens where the max stage is doom). No rain cooling there.");
            builder.push("planetHeat");
            for (int i = 0; i < PLANETS.length; i++) {
                builder.comment(PLANETS[i][0]);
                builder.push(PLANETS[i][1]);
                planetDanger[i] = builder
                        .comment("Heat multiplier (Overworld = 1). 0 = no heat.")
                        .defineInRange("planetDanger", PLANET_DANGER[i], 0.0, 10.0);
                planetMaxStage[i] = builder
                        .comment("The latest stage this world goes through.")
                        .defineEnum("planetMaxStage", PLANET_MAX[i]);
                planetNoColdFrom[i] = builder
                        .comment("From this Overworld stage (until restoration, not capped by planetMaxStage) Ad Astra's cold is gone: freezing places get comfortTemperature.")
                        .defineEnum("planetNoColdFrom", PLANET_NO_COLD[i]);
                planetRates[i][0] = builder
                        .comment("Block changes here follow this world's stage (capped at planetMaxStage).",
                                "Speed of weathering chains (SURFACE/TOP: dirt, sand, sandstone, leaves, plants, snow...).",
                                "0 = none.")
                        .defineInRange(PLANET_RATE_KEYS[0], PLANET_RATES[i][0], 0.0, 100.0);
                planetRates[i][1] = builder
                        .comment("Chance multiplier of burning under the sky (ignition, blocks that burn in the sun).",
                                "0 = nothing catches fire, and no burn-away from the last stage.")
                        .defineInRange(PLANET_RATE_KEYS[1], PLANET_RATES[i][1], 0.0, 100.0);
                planetRates[i][2] = builder
                        .comment("Speed of melting chains (EXPOSED: stone, obsidian, clay...). 0 = none.")
                        .defineInRange(PLANET_RATE_KEYS[2], PLANET_RATES[i][2], 0.0, 100.0);
                planetRates[i][3] = builder
                        .comment("Chance multiplier of water evaporation (instant evaporation is not affected).")
                        .defineInRange(PLANET_RATE_KEYS[3], PLANET_RATES[i][3], 0.0, 100.0);
                planetRates[i][4] = builder
                        .comment("Falling meteor frequency multiplier (follows this world's stage, capped at planetMaxStage). 0 = none.")
                        .defineInRange(PLANET_RATE_KEYS[4], PLANET_RATES[i][4], 0.0, 100.0);
                planetRates[i][5] = builder
                        .comment("Shooting star count multiplier (follows the Overworld stage, seen here whenever the Overworld sees them).",
                                "0 = none.")
                        .defineInRange(PLANET_RATE_KEYS[5], PLANET_RATES[i][5], 0.0, 100.0);
                planetAirless[i] = builder
                        .comment("No atmosphere here: shooting stars are seen by day too (and rain does not dim them).")
                        .define("planetAirless", PLANET_AIRLESS[i]);
                builder.pop();
            }
            comfortTemperature = builder
                    .comment("Ad Astra temperature (Celsius) of a world whose cold is gone (Earth = 15).")
                    .defineInRange("comfortTemperature", 15, -49, 69);
            builder.pop();
            builder.pop();

            builder.push("dimensions");
            netherEnabled = builder.define("netherEnabled", false);
            endEnabled = builder.define("endEnabled", false);
            engulfedDimensions = builder
                    .comment("Planets swallowed by the red giant, as \"dimension=stage\" (grace, stage_1 ... stage_4, last, doom).",
                            "From that stage until restoration nobody can travel there, and anything inside burns",
                            "and takes engulfedDamage per second whatever it does (water, armor and effects do not help).",
                            "Default: Ad Astra Mercury from stage 1, Venus from stage 2.")
                    .defineListAllowEmpty(List.of("engulfedDimensions"), () -> List.of(
                                    "ad_astra:mercury=stage_1", "ad_astra:mercury_orbit=stage_1",
                                    "ad_astra:venus=stage_2", "ad_astra:venus_orbit=stage_2"),
                            SapConfig::isEngulfedEntry);
            engulfedDamage = builder
                    .comment("Damage per second inside a swallowed planet (ignores armor and effects).")
                    .defineInRange("engulfedDamage", 4.0, 0.0, 1000.0);
            builder.pop();

            builder.comment("Meteors. Scorching blocks (block tag #heat/scorching, default meteor block) hurt anything",
                    "near them, even when sneaking (unlike magma). Fire resistance and fire-immune mobs are safe.");
            builder.push("meteor");
            scorchingDamage = builder
                    .comment("Damage every half second near a scorching block. 0 = none.")
                    .defineInRange("scorchingDamage", 1.0, 0.0, 100.0);
            scorchingRange = builder
                    .comment("How close counts as near, in blocks (0 = touching only).")
                    .defineInRange("scorchingRange", 1, 0, 4);
            builder.comment("Shooting stars in the night sky (a warning of meteors). Every player sees the same ones:",
                    "clients make them from the game time with these values. Players can hide them in their client config.");
            builder.push("shootingStars");
            builder.comment("Shooting stars per minute in each stage (on average).");
            builder.push("shootingStarsPerMinute");
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                shootingStarsPerMinute[i] = builder.defineInRange(stage.id(), DEFAULT_SHOOTING_STARS_PER_MINUTE[i], 0.0, 2400.0);
            }
            builder.pop();
            shootingStarMaxLength = builder
                    .comment("Longest shooting star compared to a normal one. Each one gets a random length from 1.0 up to this,",
                            "mostly short. Longer ones travel farther for longer at the same speed. 1.0 = all the same.")
                    .defineInRange("shootingStarMaxLength", 3.0, 1.0, 10.0);
            builder.pop();
            builder.comment("Meteors falling from the sky. They explode where they land, set fires,",
                    "and leave a meteor (magma, meteor blocks, iridium ore) in the crater.");
            builder.push("fall");
            fallEnabled = builder
                    .comment("Meteors fall from the sky.")
                    .define("fallEnabled", true);
            builder.comment("Average seconds between meteors, per stage, measured over 625 loaded chunks",
                    "(one player with render distance 12). Every loaded overworld chunk rolls on its own,",
                    "so a larger loaded area gets more meteors. 0 = none.");
            builder.push("fallInterval");
            double[] defaultIntervals = {0, 0, 0, 0, 600, 60, 1};
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                fallInterval[i] = builder.defineInRange(stage.id(), defaultIntervals[i], 0.0, 1000000.0);
            }
            builder.pop();
            builder.comment("How often each size falls, relative to the others.");
            builder.push("sizeWeight");
            int[] defaultWeights = {6, 3, 1};
            for (MeteorSize size : MeteorSize.values()) {
                int i = size.ordinal();
                sizeWeight[i] = builder.defineInRange(size.getSerializedName(), defaultWeights[i], 0, 1000);
            }
            builder.pop();
            builder.comment("Explosion power where it lands, per size (TNT = 4). 0 = no explosion.");
            builder.push("explosionPower");
            double[] defaultPower = {3.0, 5.0, 7.0};
            for (MeteorSize size : MeteorSize.values()) {
                int i = size.ordinal();
                explosionPower[i] = builder.defineInRange(size.getSerializedName(), defaultPower[i], 0.0, 20.0);
            }
            builder.pop();
            minDistance = builder
                    .comment("Meteors never land closer than this to any player, in blocks (0 = can hit a player).")
                    .defineInRange("minDistance", 0, 0, 256);
            smashEntities = builder
                    .comment("A falling meteor smashes every entity it touches on its way and keeps falling:",
                            "non-living ones (rockets and other vehicles, boats, minecarts, armor stands, dropped items) vanish",
                            "without drops and their riders fall off; living ones take entityDamage (ignores armor).",
                            "Creative and spectator players and entity tag #meteor/immune are safe.")
                    .define("smashEntities", true);
            entityDamage = builder
                    .comment("Damage to a living entity hit by a falling meteor (ignores armor). 0 = none.")
                    .defineInRange("entityDamage", 100.0, 0.0, 10000.0);
            builder.pop();
            builder.comment("Meteor compass: points at the nearest iridium ore (block tag #meteor/compass_targets) of the",
                    "nearest meteor (fallen or #meteors structure, including ungenerated chunks, like explorer maps).",
                    "Held in either hand it checks every second; right-click searches again from where you stand.");
            builder.push("compass");
            compassSearchRadius = builder
                    .comment("Search radius in chunks. Large values can lag the server like explorer maps.")
                    .defineInRange("searchRadius", 100, 1, 1000);
            compassCooldown = builder
                    .comment("Seconds before the same player can search again.")
                    .defineInRange("cooldown", 5, 0, 3600);
            compassFailCooldown = builder
                    .comment("Seconds before searching again automatically after nothing was found.")
                    .defineInRange("failCooldown", 30, 0, 3600);
            builder.pop();
            builder.comment("Meteors generated in new chunks. Positions come from the world seed (/locate structure",
                    "#solarapocalypseplus:meteors). Spacing and size weights: data pack structure_set",
                    "meteors_old and meteors_recent. Only chunks generated after a change are affected.");
            builder.push("newChunk");
            oldMeteors = builder
                    .comment("Old meteors (cooled: basalt, meteor blocks, iridium ore) buried at Y 16 to -32 from world creation.")
                    .define("oldMeteors", true);
            recentMeteors = builder
                    .comment("Recent meteors (magma shell, meteor blocks, iridium ore) in a surface crater,",
                            "in chunks generated during the apocalypse (stages with a chance above 0).")
                    .define("recentMeteors", true);
            builder.comment("Chance that a recent meteor spot really has one, by the stage when the chunk is generated.",
                    "0 = none. Chunks generated earlier keep nothing there.");
            builder.push("recentChance");
            double[] defaultRecent = {0, 0, 0, 0, 0.3, 0.6, 1.0};
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                recentChance[i] = builder.defineInRange(stage.id(), defaultRecent[i], 0.0, 1.0);
            }
            builder.pop();
            builder.comment("Crater radius of a recent meteor, per size, in blocks. 0 = no crater.");
            builder.push("craterRadius");
            int[] defaultCrater = {4, 6, 8};
            for (MeteorSize size : MeteorSize.values()) {
                int i = size.ordinal();
                craterRadius[i] = builder.defineInRange(size.getSerializedName(), defaultCrater[i], 0, 20);
            }
            builder.pop();
            builder.pop();
            builder.pop();

            builder.comment("Survival gear.");
            builder.push("gear");
            builder.comment("Umbrellas work in either hand. Item tags: #umbrellas (blocks sun heat),",
                    "#umbrellas/reflective (also blocks catching fire under the sky and lowers ambient heat).",
                    "Neither stops the fire line (the height above which everything burns).",
                    "Durability: cloth 1500, reflective 4500 (fixed). Neither wears out in the shade.",
                    "Repair at an anvil: #repair/cloth_umbrella (wool), #repair/reflective_umbrella (amethyst shard).");
            builder.push("umbrella");
            clothUmbrellaWearStage = builder
                    .comment("First stage in which a cloth umbrella wears out while in the sun.")
                    .defineEnum("clothUmbrellaWearStage", Stage.STAGE_3);
            clothUmbrellaWear = builder
                    .comment("Durability a cloth umbrella loses per second in the sun (from the stage above). 0 = never.")
                    .defineInRange("clothUmbrellaWear", 1, 0, 100);
            reflectiveUmbrellaWear = builder
                    .comment("Durability a reflective umbrella loses per second in the sun above the fire line. 0 = never.")
                    .defineInRange("reflectiveUmbrellaWear", 1, 0, 100);
            reflectiveUmbrellaAmbient = builder
                    .comment("Ambient heat multiplier while holding a reflective umbrella (0.75 = 25% less).")
                    .defineInRange("reflectiveUmbrellaAmbient", 0.75, 0.0, 1.0);
            builder.pop();
            builder.comment("Canteen: fill at a water source (the source stays) or a water cauldron (uses one level).",
                    "Each sip cools like the #drinks tag it is in (default #drinks/medium).");
            builder.push("canteen");
            canteenCapacity = builder
                    .comment("Sips a full canteen holds.")
                    .defineInRange("canteenCapacity", 5, 1, 64);
            builder.pop();
            builder.comment("Hood: worn in the head slot. A wet hood (item tag #wet_hoods) slows heat gain.",
                    "It dries only while worn and gets fully wet again in water or rain,",
                    "at a water source or water cauldron (uses one level), or when thrown into water.");
            builder.push("hood");
            wetHoodSun = builder
                    .comment("Sun heat multiplier while wearing a wet hood (0.7 = 30% less).")
                    .defineInRange("wetHoodSun", 0.7, 0.0, 1.0);
            wetHoodAmbient = builder
                    .comment("Ambient heat multiplier while wearing a wet hood (0.5 = 50% less).")
                    .defineInRange("wetHoodAmbient", 0.5, 0.0, 1.0);
            wetHoodSeconds = builder
                    .comment("Seconds a wet hood stays wet while worn.")
                    .defineInRange("wetHoodSeconds", 300, 1, 3600);
            builder.pop();
            builder.comment("Heat-resistant armor (item tag #heat_resistant_armor): each piece worn lowers ambient heat.",
                    "With all 4 pieces you do not catch fire above the fire line (catching fire under the sky still needs",
                    "a reflective umbrella). Made by upgrading netherite armor at a smithing table.");
            builder.push("armor");
            armorAmbientPerPiece = builder
                    .comment("Ambient heat lowered per heat-resistant armor piece (0.2 = 20% less each).")
                    .defineInRange("armorAmbientPerPiece", 0.2, 0.0, 1.0);
            maxAmbientReduction = builder
                    .comment("Most ambient heat all gear together can lower (umbrella, hood, armor; 0.7 = 70%).")
                    .defineInRange("maxAmbientReduction", 0.7, 0.0, 1.0);
            armorWear = builder
                    .comment("Durability each heat-resistant armor piece loses per second above the fire line. 0 = never.")
                    .defineInRange("armorWear", 1, 0, 100);
            builder.pop();
            builder.pop();

            builder.comment("Ending devices.");
            builder.push("ending");
            builder.comment("Sun observer: with a blank coordinate crystal and a photosensitive plate inside, it tracks the sun",
                    "during the day and adds up the time; at night it only pauses. When one full day (trackEnd - trackStart)",
                    "is tracked it makes sun coordinates. If the sun is hidden in the day, the tracked time goes back to 0.",
                    "Measured once per device: after that, new materials give coordinates at once.",
                    "Times are world day time (0 = sunrise, 6000 = noon, 12000 = sunset); skipped day time (sleeping, /time) counts.");
            builder.push("sunObserver");
            observerTrackStart = builder
                    .comment("Day time when the day (tracking) starts. Must be less than trackEnd.")
                    .defineInRange("trackStart", 0, 0, 23999);
            observerTrackEnd = builder
                    .comment("Day time when the day (tracking) ends.")
                    .defineInRange("trackEnd", 12000, 1, 24000);
            observerCheckInterval = builder
                    .comment("Ticks between checks that the sun is visible.")
                    .defineInRange("observerCheckInterval", 20, 1, 1200);
            observerRainObscures = builder
                    .comment("Rain counts as hiding the sun.")
                    .define("rainObscures", true);
            builder.pop();
            builder.comment("Gravity meter: in the Overworld at or below maxY, with a blank coordinate crystal and a reference",
                    "weight inside, it adds up time (day and night) and makes Earth coordinates after measureTime.",
                    "Nothing disturbs it. Measured once per device: after that, new materials give coordinates at once.",
                    "Time is world day time, so time skipped by sleeping or /time counts.");
            builder.push("gravityMeter");
            gravityMaxY = builder
                    .comment("Highest Y where the gravity meter works.")
                    .defineInRange("maxY", -50, -2048, 2048);
            gravityMeasureTime = builder
                    .comment("Ticks of measuring needed (24000 = one Minecraft day).")
                    .defineInRange("measureTime", 24000, 1, 2400000);
            gravityCheckInterval = builder
                    .comment("Ticks between checks.")
                    .defineInRange("gravityCheckInterval", 20, 1, 1200);
            builder.pop();
            builder.comment("Solar collector: charges one solar cell under the sky during the day (the sun observer's",
                    "trackStart to trackEnd). Daylight time times the stage's chargeRate is added; chargeTime fills the cell.",
                    "Day time skipped by sleeping or /time counts. While the sun is hidden (or it rains, if the sun observer's",
                    "rainObscures is on) it only stops charging; the charge stays in the cell.");
            builder.push("solarCollector");
            collectorChargeTime = builder
                    .comment("Daylight ticks to fill a cell at chargeRate 1 (12000 = one day).")
                    .defineInRange("chargeTime", 12000, 1, 2400000);
            collectorCheckInterval = builder
                    .comment("Ticks between checks.")
                    .defineInRange("collectorCheckInterval", 20, 1, 1200);
            builder.comment("Charge speed by stage. Default: stage 4 = 1 (one day fills a cell); later stages are faster.");
            builder.push("chargeRate");
            double[] defaultRate = {0.333, 0.333, 0.5, 0.667, 1.0, 1.333, 1.667};
            for (Stage stage : Stage.values()) {
                int i = stage.ordinal();
                collectorChargeRate[i] = builder.defineInRange(stage.id(), defaultRate[i], 0.0, 100.0);
            }
            builder.pop();
            builder.pop();
            builder.comment("Stellar stabilizer: with sun and Earth coordinates inside, it spends solar cell energy to charge",
                    "for chargeTime (Overworld day time, so sleeping or /time counts) and then restores the sun (same as",
                    "/sap restore). The apocalypse goes on while it charges. Progress stays when cells or coordinates are",
                    "swapped, but drains by decayPerDay while no cell energy is left. It works in every dimension except",
                    "excludedDimensions. While something blocks the beam above it (like a beacon; bedrock lets it through)",
                    "it neither charges nor drains.");
            builder.push("stabilizer");
            stabilizerExcludedDimensions = builder
                    .comment("Dimensions where it does not work.")
                    .defineListAllowEmpty(List.of("excludedDimensions"), () -> List.of("minecraft:overworld"),
                            o -> o instanceof String);
            stabilizerRequiredCells = builder
                    .comment("Full solar cells of energy needed for a full charge, and the number of cell slots (1-9).",
                            "Cells drain left to right; one partly charged cell still charges as much as it holds.")
                    .defineInRange("requiredCells", 4, 1, 9);
            stabilizerChargeTime = builder
                    .comment("Ticks of charging needed (72000 = three Minecraft days).")
                    .defineInRange("stabilizerChargeTime", 72000, 1, 2400000);
            stabilizerCheckInterval = builder
                    .comment("Ticks between checks.")
                    .defineInRange("stabilizerCheckInterval", 20, 1, 1200);
            stabilizerNeedsOpenSky = builder
                    .comment("The beam path above must be clear to charge.")
                    .define("needsOpenSky", true);
            stabilizerDecayPerDay = builder
                    .comment("Share of the full charge lost per Minecraft day while no solar cell energy is left (0.5 = 50%).")
                    .defineInRange("decayPerDay", 0.5, 0.0, 1.0);
            builder.pop();
            builder.pop();

            blocks = new BlockConfig(builder);
        }

        long[] startDays() {
            return new long[] {
                    1,
                    stage1StartDay.get(),
                    stage2StartDay.get(),
                    stage3StartDay.get(),
                    stage4StartDay.get(),
                    lastStartDay.get(),
                    doomStartDay.get()
            };
        }

        DangerTable dangerTable() {
            DangerLine[] lines = new DangerLine[Stage.values().length];
            for (int i = 0; i < lines.length; i++) {
                lines[i] = new DangerLine(sunRate[i].get(), ambientMinY[i].get(), ambientRate[i].get(),
                        fireSky[i].get(), fireMinY[i].get(), rainAllowed[i].get(), heatStroke[i].get());
            }
            // 종말 BURN: 종말 단계의 발화선이 어디서나 (물·비·거품 속은 HeatSystem 규칙대로 타지 않음)
            if (doomMode.get() == DoomMode.BURN) {
                int d = Stage.DOOM.ordinal();
                DangerLine l = lines[d];
                lines[d] = new DangerLine(l.sunRate(), l.ambientMinY(), l.ambientRate(),
                        l.fireSky(), DangerLine.EVERYWHERE, l.rainAllowed(), l.heatStroke());
            }
            return new DangerTable(lines);
        }

        HeatModel heatModel() {
            return new HeatModel(shadeCooling.get(), rainCooling.get(), waterCooling.get(),
                    level1.get(), level2.get(), level3.get(), level4.get(),
                    heatStrokeDamage.get(),
                    drinkSmall.get(), drinkMedium.get(), drinkLarge.get(),
                    interpolateWithinStage.get());
        }

        int[] itemWarningSeconds() {
            return seconds(itemWarningTime);
        }

        int[] objectWarningSeconds() {
            return seconds(objectWarningTime);
        }

        private static int[] seconds(ForgeConfigSpec.IntValue[] values) {
            int[] seconds = new int[values.length];
            for (int i = 0; i < seconds.length; i++) {
                seconds[i] = values[i].get();
            }
            return seconds;
        }

        /** 삼켜진 행성 설정을 차원 → 시작 단계로 (틀린 항목은 건너뜀) */
        java.util.Map<ResourceLocation, Stage> engulfedDimensions() {
            java.util.Map<ResourceLocation, Stage> map = new java.util.HashMap<>();
            for (String text : engulfedDimensions.get()) {
                java.util.Map.Entry<ResourceLocation, Stage> entry = parseEngulfedEntry(text);
                if (entry != null) {
                    map.put(entry.getKey(), entry.getValue());
                }
            }
            return map;
        }

        double[] fallIntervals() {
            double[] values = new double[fallInterval.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = fallInterval[i].get();
            }
            return values;
        }

        int[] sizeWeights() {
            int[] values = new int[sizeWeight.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = sizeWeight[i].get();
            }
            return values;
        }

        double[] explosionPowers() {
            double[] values = new double[explosionPower.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = explosionPower[i].get();
            }
            return values;
        }

        double[] recentChances() {
            double[] values = new double[recentChance.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = recentChance[i].get();
            }
            return values;
        }

        int[] craterRadii() {
            int[] values = new int[craterRadius.length];
            for (int i = 0; i < values.length; i++) {
                values[i] = craterRadius[i].get();
            }
            return values;
        }

        double[] charredSpawnChances() {
            double[] chances = new double[Stage.values().length];
            for (int i = 0; i < chances.length; i++) {
                chances[i] = charredSpawnChance[i].get();
            }
            return chances;
        }
    }

    public static void onLoading(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            applyServer("loaded");
        }
    }

    public static void onReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            applyServer("reloaded");
        }
    }

    /** 설정 화면에서 서버 설정을 저장한 뒤, 통합 서버 스레드에서 부른다. */
    public static void reapplyServer() {
        if (SERVER_SPEC.isLoaded()) {
            applyServer("edited");
        }
    }

    /** 체온 시스템을 정한다: TaN 을 쓰면 TanCompat 을 켜고, 플레이어 열사병 피해를 설정 배율로. */
    private static void applyTemperatureSystem() {
        TemperatureSystem wanted = SERVER.temperatureSystem.get();
        boolean tanLoaded = ModList.get().isLoaded("toughasnails");
        boolean useTan = false;
        if (wanted != TemperatureSystem.BUILTIN && tanLoaded) {
            useTan = com.neighborsbear.solarapocalypseplus.platform.compat.TanCompat.temperatureEnabled();
        }
        if (wanted == TemperatureSystem.TOUGH_AS_NAILS && !useTan) {
            SolarApocalypsePlus.LOGGER.warn("temperatureSystem is TOUGH_AS_NAILS, but Tough As Nails {}. Using the built in system.",
                    tanLoaded ? "has temperature turned off" : "is not installed");
        }
        if (tanLoaded) {
            com.neighborsbear.solarapocalypseplus.platform.compat.TanCompat.setActive(useTan);
        }
        HeatSystem.configureExternalTemperature(useTan, SERVER.tanStrokeDamage.get());
    }

    private static void applyServer(String reason) {
        long[] days = SERVER.startDays();
        boolean doom = SERVER.doomEnabled.get();
        boolean remember = SERVER.rememberHighestDay.get();

        StageSchedule schedule;
        try {
            schedule = new StageSchedule(days, doom);
        } catch (IllegalArgumentException e) {
            SolarApocalypsePlus.LOGGER.warn("Invalid stage start days ({}). Using the default schedule.", e.getMessage());
            schedule = StageSchedule.DEFAULT;
        }
        Apocalypse.configure(schedule, remember);

        HeatModel heatModel;
        try {
            heatModel = SERVER.heatModel();
        } catch (IllegalArgumentException e) {
            SolarApocalypsePlus.LOGGER.warn("Invalid heat settings ({}). Using the default heat settings.", e.getMessage());
            heatModel = HeatModel.DEFAULT;
        }
        HeatSystem.configure(heatModel, SERVER.dangerTable());

        CharredRules.configure(SERVER.charredConversion.get(), SERVER.charredSpawnChances());

        EntityHeat.configure(SERVER.entitiesEnabled.get(), SERVER.entitiesStartStage.get(),
                SERVER.entityCheckInterval.get(), SERVER.itemWarningSeconds(),
                SERVER.objectWarningSeconds(), SERVER.projectilesSpreadFire.get());

        RelayFlames.configure(SERVER.relayFlameEnabled.get());
        DimensionLock.configure(SERVER.netherEnabled.get(), SERVER.endEnabled.get());
        DimensionLock.configureEngulfed(SERVER.engulfedDimensions());
        HeatSystem.configureEngulfed(SERVER.engulfedDamage.get());
        java.util.Map<ResourceLocation, PlanetClimate.Planet> planets = new java.util.HashMap<>();
        for (int i = 0; i < Server.PLANETS.length; i++) {
            planets.put(new ResourceLocation(Server.PLANETS[i][0]), new PlanetClimate.Planet(
                    SERVER.planetDanger[i].get(), SERVER.planetMaxStage[i].get(), SERVER.planetNoColdFrom[i].get(),
                    SERVER.planetRates[i][0].get(), SERVER.planetRates[i][1].get(), SERVER.planetRates[i][2].get(),
                    SERVER.planetRates[i][3].get(), SERVER.planetRates[i][4].get(), SERVER.planetRates[i][5].get(),
                    SERVER.planetAirless[i].get()));
        }
        PlanetClimate.configure(planets, SERVER.comfortTemperature.get());
        MeteorHeat.configure(SERVER.scorchingDamage.get(), SERVER.scorchingRange.get());
        MeteorFall.configureEntities(SERVER.smashEntities.get(), SERVER.entityDamage.get());
        MeteorFall.configure(SERVER.fallEnabled.get(), SERVER.fallIntervals(), SERVER.sizeWeights(),
                SERVER.explosionPowers(), SERVER.minDistance.get());
        MeteorCompassItem.configure(SERVER.compassSearchRadius.get(), SERVER.compassCooldown.get(),
                SERVER.compassFailCooldown.get());
        MeteorGen.configure(SERVER.oldMeteors.get(), SERVER.recentMeteors.get(), SERVER.recentChances(),
                SERVER.craterRadii());
        boolean doomBurn = SERVER.doomMode.get() == DoomMode.BURN;
        HeatSystem.configureDoom(SERVER.doomMode.get(), SERVER.endDamage.get());
        BlockSampler.configureDoomBurn(doomBurn);
        WaterEvaporation.configureDoomBurn(doomBurn);
        HeatGear.configure(SERVER.clothUmbrellaWearStage.get(), SERVER.clothUmbrellaWear.get(),
                SERVER.reflectiveUmbrellaWear.get(), SERVER.reflectiveUmbrellaAmbient.get());
        CanteenItem.configure(SERVER.canteenCapacity.get());
        HeatGear.configureHood(SERVER.wetHoodSun.get(), SERVER.wetHoodAmbient.get());
        HoodItem.configure(SERVER.wetHoodSeconds.get());
        HeatGear.configureArmor(SERVER.armorAmbientPerPiece.get(), SERVER.maxAmbientReduction.get(),
                SERVER.armorWear.get());
        applyTemperatureSystem();
        int trackStart = SERVER.observerTrackStart.get();
        int trackEnd = SERVER.observerTrackEnd.get();
        if (trackStart >= trackEnd) {
            SolarApocalypsePlus.LOGGER.warn("Sun observer trackStart ({}) must be less than trackEnd ({}). Using 0 and 12000.",
                    trackStart, trackEnd);
            trackStart = 0;
            trackEnd = 12000;
        }
        SunObserverBlockEntity.configure(trackStart, trackEnd, SERVER.observerCheckInterval.get(),
                SERVER.observerRainObscures.get());
        double[] chargeRates = new double[Stage.values().length];
        for (int i = 0; i < chargeRates.length; i++) {
            chargeRates[i] = SERVER.collectorChargeRate[i].get();
        }
        StellarStabilizerBlockEntity.configure(new HashSet<>(SERVER.stabilizerExcludedDimensions.get()),
                SERVER.stabilizerRequiredCells.get(), SERVER.stabilizerChargeTime.get(),
                SERVER.stabilizerCheckInterval.get(), SERVER.stabilizerNeedsOpenSky.get(),
                SERVER.stabilizerDecayPerDay.get());
        SolarCollectorBlockEntity.configure(SERVER.collectorChargeTime.get(), chargeRates,
                SERVER.collectorCheckInterval.get());
        GravityMeterBlockEntity.configure(SERVER.gravityMaxY.get(), SERVER.gravityMeasureTime.get(),
                SERVER.gravityCheckInterval.get());

        SERVER.blocks.apply();

        SolarApocalypsePlus.LOGGER.info("Server config {}: startDays={}, doomEnabled={}, rememberHighestDay={}, heat={}",
                reason, Arrays.toString(days), doom, remember, heatModel);
    }
}