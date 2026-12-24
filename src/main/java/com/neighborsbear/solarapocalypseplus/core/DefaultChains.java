package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;
import java.util.stream.Stream;

/** 기본 블록 사슬 목록. 단계 순서: 유예, 1, 2, 3, 4, 라스트, 종말 */
public final class DefaultChains {

    /** SURFACE 사슬들이 공유하는 청크당 열 검사 수 */
    private static final int[] SURFACE_COLUMNS = {0, 1, 2, 8, 16, 32, 40};

    /** 풍화: 잔디(0) → 흙(1) → 거친 흙(2) → 마른 흙(3) → 모래(4) → 재(5) → 소멸(6) */
    public static final ChainDef WEATHERING = new ChainDef(
            "weathering",
            List.of("minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt",
                    "solarapocalypseplus:crushed_dirt", "minecraft:sand", "solarapocalypseplus:ash", "minecraft:air"),
            ChainMode.SURFACE,
            new int[] {-1, -1, 1, 2, 3, 4, 6},                       // floor
            new double[][] {
                    // 잔디→흙  흙→거친  거친→마른  마른→모래  모래→재  재→소멸
                    {0,      0,      0,        0,        0,       0},      // 유예
                    {0.01,   0.002,  0.00002,  0.00001,  0.00001, 0.01},   // 1단계
                    {0.03,   0.03,   0.01,     0.0005,   0.0002,  0.02},   // 2단계
                    {0.9,    0.1,    0.06,     0.04,     0.02,    0.05},   // 3단계
                    {0.95,   0.9,    0.15,     0.1,      0.2,     0.2},    // 4단계
                    {1.0,    0.95,   0.9,      0.5,      0.5,     0.9},    // 라스트
                    {1.0,    1.0,    1.0,      1.0,      1.0,     1.0}     // 종말
            },
            new double[] {0, 0, 0.001, 0.01, 0.03, 0.1, 0.5},       // jump
            new int[] {0, 0, 0, 1, 6, 6, 6},                         // chunkAdvance (4단계부터: 새 청크는 지표가 이미 사라져 있음)
            SURFACE_COLUMNS, false, 0);

    /** 마른 흙 → 모래 칸과 같은 속도. 라스트에서 즉시 모래 */
    private static final double[][] SANDSTONE_STEP = {
            {0}, {0.00001}, {0.0005}, {0.04}, {0.1}, {0.5}, {1.0}
    };
    private static final int[] SANDSTONE_FLOOR = {-1, -1, -1, -1, -1, 1, 1};
    private static final double[] SANDSTONE_JUMP = {0, 0, 0, 0, 0, 0, 0};
    private static final int[] SANDSTONE_ADVANCE = {0, 0, 0, 1, 1, 1, 1};

    /** 사암 계열(0) → 모래(1). 모래부터는 풍화 사슬을 따라간다. */
    public static final ChainDef SANDSTONE = new ChainDef(
            "sandstone",
            List.of("minecraft:sandstone", "minecraft:sand"),
            ChainMode.SURFACE, SANDSTONE_FLOOR, SANDSTONE_STEP, SANDSTONE_JUMP, SANDSTONE_ADVANCE, SURFACE_COLUMNS, false, 0);

    /** 붉은 사암 계열(0) → 붉은 모래(1). 붉은 모래부터는 풍화 사슬을 따라간다. */
    public static final ChainDef RED_SANDSTONE = new ChainDef(
            "red_sandstone",
            List.of("minecraft:red_sandstone", "minecraft:red_sand"),
            ChainMode.SURFACE, SANDSTONE_FLOOR, SANDSTONE_STEP, SANDSTONE_JUMP, SANDSTONE_ADVANCE, SURFACE_COLUMNS, false, 0);

    /** 잎·식물 공통: [단계][시들기, 소멸] */
    private static final double[][] PLANT_STEP = {
            {0, 0}, {0.05, 0}, {0.2, 0}, {0.9, 0.05}, {0.95, 0.3}, {1.0, 0.9}, {1.0, 1.0}
    };
    private static final int[] PLANT_FLOOR = {-1, -1, -1, 1, 1, 2, 2};
    private static final double[] PLANT_JUMP = {0, 0, 0, 0, 0, 0, 0};
    private static final int[] PLANT_ADVANCE = {0, 0, 0, 1, 1, 2, 2};

    /** 잎(0) → 시든 잎(1) → 소멸(2). 맨 위 블록부터 시든다. */
    public static final ChainDef LEAVES = new ChainDef(
            "leaves",
            List.of("minecraft:oak_leaves", "solarapocalypseplus:withered_leaves", "minecraft:air"),
            ChainMode.TOP, PLANT_FLOOR, PLANT_STEP, PLANT_JUMP, PLANT_ADVANCE, SURFACE_COLUMNS, false, 0);

    /** 풀·꽃·묘목(0) → 죽은 덤불(1) → 소멸(2). */
    public static final ChainDef PLANTS = new ChainDef(
            "plants",
            List.of("minecraft:grass", "minecraft:dead_bush", "minecraft:air"),
            ChainMode.TOP, PLANT_FLOOR, PLANT_STEP, PLANT_JUMP, PLANT_ADVANCE, SURFACE_COLUMNS, false, 0);

    /** 농작물(0) → 부서짐(1). 플레이어가 부순 것처럼 아이템이 떨어진다. */
    public static final ChainDef CROPS = new ChainDef(
            "crops",
            List.of("minecraft:wheat", "minecraft:air"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, 1, 1, 1, 1},                      // floor
            new double[][] {{0}, {0.05}, {0.2}, {0.9}, {0.95}, {1.0}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 1, 1},                         // chunkAdvance
            SURFACE_COLUMNS, true, 0);

    /** 불에 타지 않는 식물(사탕수수·선인장·버섯 등, 0) → 부서짐(1). 농작물처럼 아이템이 떨어진다. */
    public static final ChainDef PLANTS_DROP = new ChainDef(
            "plants_drop",
            List.of("minecraft:sugar_cane", "minecraft:air"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, 1, 1, 1, 1},                      // floor
            new double[][] {{0}, {0.05}, {0.2}, {0.9}, {0.95}, {1.0}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 1, 1},                         // chunkAdvance
            SURFACE_COLUMNS, true, 0);

    /**
     * 불에 타지 않는 고체 식물(버섯 블록·호박·수박, 0) → 불(1). 그 자리에 불이 붙어 타 없어진다.
     * 식물 발화처럼 3단계부터. 새 청크에서는 불 대신 바로 비운다.
     */
    public static final ChainDef PLANTS_BURN = new ChainDef(
            "plants_burn",
            List.of("minecraft:mushroom_stem", "minecraft:fire"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, -1, 1, 1, 1},                     // floor
            new double[][] {{0}, {0}, {0}, {0.3}, {0.9}, {0.95}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 1, 1},                         // chunkAdvance
            SURFACE_COLUMNS, false, 0);

    /** 눈 층·눈 블록·가루눈(0, 같은 칸) → 소멸(1). */
    public static final ChainDef SNOW = new ChainDef(
            "snow",
            List.of("minecraft:snow", "minecraft:air"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, 1, 1, 1, 1},                      // floor
            new double[][] {{0}, {0.05}, {0.3}, {0.9}, {0.95}, {1.0}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 1, 1, 1, 1, 1},                         // chunkAdvance
            SURFACE_COLUMNS, false, 0);

    /** 청빙(0) → 얼음 덩어리(1) → 얼음·살얼음(2) → 물(3). 물은 증발 처리가 맡는다. 물에 잠긴 얼음도 녹는다. */
    public static final ChainDef ICE = new ChainDef(
            "ice",
            List.of("minecraft:blue_ice", "minecraft:packed_ice", "minecraft:ice", "minecraft:water"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, -1, 3, 3, 3},                     // floor
            new double[][] {
                    // 청빙→덩어리  덩어리→얼음  얼음→물
                    {0,      0,      0},      // 유예
                    {0.002,  0.005,  0.02},   // 1단계
                    {0.01,   0.03,   0.1},    // 2단계
                    {0.1,    0.3,    1.0},    // 3단계
                    {0.9,    0.9,    0.9},    // 4단계
                    {0.95,   0.95,   0.95},   // 라스트
                    {1.0,    1.0,    1.0}     // 종말
            },
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 3, 3, 3},                         // chunkAdvance
            SURFACE_COLUMNS, false, 1.5);                            // 물속에서 1.5배 빨리 녹음

    // ── 암석: 단단한 돌(다듬은·벽돌·조각) → 돌 → 조약돌 → 마그마 블록(균열) → 용암 ──
    // 공기나 용암에 닿은 면부터 녹는다 (EXPOSED). 4단계는 하늘빛 드는 면만, 라스트부터 최소 Y 위의 동굴 벽까지 (meltSkyOnly).
    // columns = 구간(16×16×16)당 틱마다 검사하는 위치 수. floor 는 없음 (전부 녹이면 지하가 통째로 용암).
    // 마그마 → 용암은 rock 사슬 하나가 맡는다 (마그마 블록은 rock 사슬 태그에만 있다). 다른 돌 사슬은 마그마에서 끝나고 이어받는다.

    /** [단계][단단한 돌→돌, 돌→조약돌, 조약돌→마그마, 마그마→용암] */
    private static final double[][] ROCK_STEP = {
            {0, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0},
            {0.05, 0.05, 0, 0},      // 3단계: 햇빛에 노출된 면이 조약돌까지
            {0.1, 0.1, 0.05, 0},     // 4단계: 균열까지만
            {0.6, 0.6, 0.6, 0.3},    // 라스트
            {1.0, 1.0, 1.0, 0.6}     // 종말
    };
    /** 조약돌 칸이 없는 돌(단단한 돌 칸 없음): [단계][돌→조약돌, 조약돌→마그마] */
    private static final double[][] ROCK_STEP_SHORT = {
            {0, 0}, {0, 0}, {0, 0}, {0.05, 0},
            {0.1, 0.05}, {0.6, 0.6}, {1.0, 1.0}
    };
    private static final int[] ROCK_FLOOR = {-1, -1, -1, -1, -1, -1, -1};
    private static final double[] ROCK_JUMP = {0, 0, 0, 0, 0.02, 0.1, 0.2};
    /** 새 청크에서 노출된 블록만 앞당기는 칸 수 */
    private static final int[] ROCK_ADVANCE = {0, 0, 0, 0, 1, 3, 4};
    private static final int[] ROCK_SAMPLES = {0, 0, 0, 2, 4, 8, 10};

    /** 돌: 석재 벽돌·다듬은 돌 등(0) → 돌(1) → 조약돌(2) → 마그마 블록(3) → 용암(4). */
    public static final ChainDef ROCK = new ChainDef(
            "rock",
            List.of("minecraft:stone_bricks", "minecraft:stone", "minecraft:cobblestone", "minecraft:magma_block",
                    "minecraft:lava"),
            ChainMode.EXPOSED, ROCK_FLOOR, ROCK_STEP, ROCK_JUMP, ROCK_ADVANCE, ROCK_SAMPLES, false, 0);

    private static ChainDef stone(String id, String hard, String base, String cobble) {
        return new ChainDef(id, List.of(hard, base, cobble, "minecraft:magma_block"),
                ChainMode.EXPOSED, ROCK_FLOOR, ROCK_STEP, ROCK_JUMP, ROCK_ADVANCE, ROCK_SAMPLES, false, 0);
    }

    public static final ChainDef GRANITE = stone("granite", "minecraft:polished_granite", "minecraft:granite",
            "solarapocalypseplus:cobbled_granite");
    public static final ChainDef DIORITE = stone("diorite", "minecraft:polished_diorite", "minecraft:diorite",
            "solarapocalypseplus:cobbled_diorite");
    public static final ChainDef ANDESITE = stone("andesite", "minecraft:polished_andesite", "minecraft:andesite",
            "solarapocalypseplus:cobbled_andesite");
    public static final ChainDef DEEPSLATE = stone("deepslate", "minecraft:polished_deepslate", "minecraft:deepslate",
            "minecraft:cobbled_deepslate");
    public static final ChainDef BASALT = stone("basalt", "minecraft:polished_basalt", "minecraft:basalt",
            "solarapocalypseplus:cobbled_basalt");
    /** Ad Astra 달 돌 (39-3): 다듬은 달 돌·달 돌 벽돌 등(0) → 달 돌·달 심층암(1) → 달 조약돌(2) → 마그마 블록(3). */
    public static final ChainDef MOON_STONE = stone("moon_stone", "ad_astra:polished_moon_stone", "ad_astra:moon_stone",
            "ad_astra:moon_cobblestone");
    /** 응회암(0) → 응회암 조약돌(1) → 마그마 블록(2). 1.20.1 에는 다듬은 응회암이 없다. */
    public static final ChainDef TUFF = new ChainDef(
            "tuff",
            List.of("minecraft:tuff", "solarapocalypseplus:cobbled_tuff", "minecraft:magma_block"),
            ChainMode.EXPOSED, ROCK_FLOOR, ROCK_STEP_SHORT, ROCK_JUMP, ROCK_ADVANCE, ROCK_SAMPLES, false, 0);

    // ── T2 (약 850°C): 탄산염 분해, 흑요석. 4단계부터, 돌(T3)보다 빨리 ──
    // 돌 사슬처럼 공기나 용암에 닿은 면부터 (EXPOSED). meltSkyOnly·최소 Y·rockMelting·흐르는 용암 금지는 그대로 적용.

    /** 한 칸짜리 T2 사슬: [단계][0→1] */
    private static final double[][] T2_STEP = {{0}, {0}, {0}, {0}, {0.1}, {0.6}, {1.0}};
    private static final int[] T2_SAMPLES = {0, 0, 0, 0, 4, 8, 10};

    /** 탄산염: 방해석·점적석 블록(0) → 생석회(1). 녹지 않고 분해된다. */
    public static final ChainDef CARBONATE = new ChainDef(
            "carbonate",
            List.of("minecraft:calcite", "solarapocalypseplus:quicklime"),
            ChainMode.EXPOSED, ROCK_FLOOR, T2_STEP, ROCK_JUMP, ROCK_ADVANCE, T2_SAMPLES, false, 0);

    /**
     * 생석회(0) → 소멸(1). 라스트부터 흩어진다.
     * 탄산염 사슬에 칸을 더하지 않고 따로 둔다: 이미 만든 월드의 설정에는 탄산염 사슬이 두 칸으로 저장돼 있다.
     */
    public static final ChainDef QUICKLIME = new ChainDef(
            "quicklime",
            List.of("solarapocalypseplus:quicklime", "minecraft:air"),
            ChainMode.EXPOSED, ROCK_FLOOR,
            new double[][] {{0}, {0}, {0}, {0}, {0.02}, {0.5}, {1.0}},
            ROCK_JUMP, new int[] {0, 0, 0, 0, 0, 1, 1}, T2_SAMPLES, false, 0);

    /** 뾰족한 점적석(0) → 사라짐(1). 가루가 천장에서 떨어지지 않게. */
    public static final ChainDef POINTED_DRIPSTONE = new ChainDef(
            "pointed_dripstone",
            List.of("minecraft:pointed_dripstone", "minecraft:air"),
            ChainMode.EXPOSED, ROCK_FLOOR, T2_STEP, ROCK_JUMP, ROCK_ADVANCE, T2_SAMPLES, false, 0);

    /** [단계][우는 흑요석→흑요석, 흑요석→흑요석 마그마, 흑요석 마그마→용암] */
    private static final double[][] OBSIDIAN_STEP = {
            {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0},
            {0.1, 0.1, 0},           // 4단계: 균열까지만
            {0.6, 0.6, 0.3},         // 라스트
            {1.0, 1.0, 0.6}          // 종말
    };

    /** 흑요석: 우는 흑요석(0) → 흑요석(1) → 흑요석 마그마 블록(2) → 용암(3). 자기 마그마 블록을 쓴다. */
    public static final ChainDef OBSIDIAN = new ChainDef(
            "obsidian",
            List.of("minecraft:crying_obsidian", "minecraft:obsidian", "solarapocalypseplus:obsidian_magma",
                    "minecraft:lava"),
            ChainMode.EXPOSED, ROCK_FLOOR, OBSIDIAN_STEP, ROCK_JUMP, ROCK_ADVANCE, T2_SAMPLES, false, 0);

    // ── 점토·테라코타: 2단계에 테라코타, 3단계에 부서짐, 4단계에 가루, 라스트부터 사라진다 (용암 없음) ──
    // 점토는 태그 #heat/needs_dry 로 6방향에 물이 없을 때만 진행한다.

    /** [단계][점토→테라코타, 테라코타→부서진 테라코타, 부서진→가루, 가루→소멸] */
    private static final double[][] CLAY_STEP = {
            {0, 0, 0, 0}, {0, 0, 0, 0},
            {0.1, 0, 0, 0},          // 2단계: 점토가 굳음
            {0.6, 0.1, 0, 0},        // 3단계: 테라코타가 부서짐
            {1.0, 0.6, 0.1, 0},      // 4단계: 가루가 됨
            {1.0, 1.0, 0.6, 0.2},    // 라스트
            {1.0, 1.0, 1.0, 0.6}     // 종말
    };
    private static final double[] CLAY_JUMP = {0, 0, 0, 0, 0.05, 0.1, 0.1};
    private static final int[] CLAY_ADVANCE = {0, 0, 0, 1, 2, 2, 4};
    /** 구간당 검사 수: 2단계부터 */
    private static final int[] CLAY_SAMPLES = {0, 0, 4, 8, 9, 10, 12};

    /** 점토(0) → 테라코타(1, 무색만) → 부서진 테라코타(2) → 테라코타 가루(3) → 소멸(4). 색 테라코타는 COLORED_TERRACOTTA. */
    public static final ChainDef CLAY = new ChainDef(
            "clay",
            List.of("minecraft:clay", "minecraft:terracotta", "solarapocalypseplus:broken_terracotta",
                    "solarapocalypseplus:terracotta_powder", "minecraft:air"),
            ChainMode.EXPOSED, ROCK_FLOOR, CLAY_STEP, CLAY_JUMP, CLAY_ADVANCE, CLAY_SAMPLES, false, 0);

    /** 염료 16색 이름 (바닐라 순서). 색 테라코타 사슬과 블록 등록이 같이 쓴다. */
    public static final List<String> TERRACOTTA_COLORS = List.of("white", "orange", "magenta", "light_blue",
            "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red",
            "black");

    /** 점토 사슬의 테라코타 이후 칸과 같은 확률: [단계][테라코타→부서짐, 부서짐→가루, 가루→소멸] */
    private static final double[][] COLORED_TERRACOTTA_STEP = {
            {0, 0, 0}, {0, 0, 0}, {0, 0, 0},
            {0.1, 0, 0},             // 3단계: 테라코타가 부서짐
            {0.6, 0.1, 0},           // 4단계: 가루가 됨
            {1.0, 0.6, 0.2},         // 라스트
            {1.0, 1.0, 0.6}          // 종말
    };
    private static final int[] COLORED_TERRACOTTA_SAMPLES = {0, 0, 0, 8, 9, 10, 12};

    /** 색 테라코타(0, 같은 색 유약 테라코타 포함) → 부서진 색 테라코타(1) → 색 테라코타 가루(2) → 소멸(3). */
    private static ChainDef coloredTerracotta(String color) {
        return new ChainDef(color + "_terracotta",
                List.of("minecraft:" + color + "_terracotta",
                        "solarapocalypseplus:broken_" + color + "_terracotta",
                        "solarapocalypseplus:" + color + "_terracotta_powder", "minecraft:air"),
                ChainMode.EXPOSED, ROCK_FLOOR, COLORED_TERRACOTTA_STEP, CLAY_JUMP, CLAY_ADVANCE,
                COLORED_TERRACOTTA_SAMPLES, false, 0);
    }

    /** 색마다 하나씩, TERRACOTTA_COLORS 순서. */
    public static final List<ChainDef> COLORED_TERRACOTTA =
            TERRACOTTA_COLORS.stream().map(DefaultChains::coloredTerracotta).toList();

    /** 내화(T4, 약 1700°C): [단계][0→마그마]. 돌(라스트 0.6)보다 늦다. */
    private static final double[][] REFRACTORY_STEP = {{0}, {0}, {0}, {0}, {0}, {0.2}, {0.6}};
    private static final int[] REFRACTORY_ADVANCE = {0, 0, 0, 0, 0, 1, 1};
    private static final int[] REFRACTORY_SAMPLES = {0, 0, 0, 0, 0, 8, 10};

    /** 내화: 벽돌·석영 계열·자수정 블록(0) → 마그마 블록(1, 이후 돌 사슬이 용암으로). */
    public static final ChainDef REFRACTORY = new ChainDef(
            "refractory",
            List.of("minecraft:bricks", "minecraft:magma_block"),
            ChainMode.EXPOSED, ROCK_FLOOR, REFRACTORY_STEP, ROCK_JUMP, REFRACTORY_ADVANCE, REFRACTORY_SAMPLES,
            false, 0);

    // ── 금속: 광석 → 금속 블록 → 원석 블록 → 마그마 블록 (이후 돌 사슬이 용암으로) ──
    // 구리·금은 돌(T3)과 같은 속도, 철은 내화(T4)와 같은 속도. 자갈 갈림은 없다.

    /** 구리·금: [단계][광석→금속 블록, 금속 블록→원석 블록, 원석 블록→마그마] */
    private static final double[][] METAL_STEP = {
            {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0.05, 0.05, 0},
            {0.1, 0.1, 0.05}, {0.6, 0.6, 0.6}, {1.0, 1.0, 1.0}
    };
    /** 철: 칸은 METAL_STEP 과 같다. */
    private static final double[][] IRON_STEP = {
            {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0.2, 0.2, 0.2}, {0.6, 0.6, 0.6}
    };

    private static ChainDef metal(String name, double[][] step, int[] advance, int[] samples) {
        return new ChainDef(name,
                List.of("minecraft:" + name + "_ore", "minecraft:" + name + "_block",
                        "minecraft:raw_" + name + "_block", "minecraft:magma_block"),
                ChainMode.EXPOSED, ROCK_FLOOR, step, ROCK_JUMP, advance, samples, false, 0);
    }

    /** 구리: 구리 광석(0) → 구리 블록(1, 산화·밀랍칠 포함) → 구리 원석 블록(2) → 마그마 블록(3). */
    public static final ChainDef COPPER = metal("copper", METAL_STEP, ROCK_ADVANCE, ROCK_SAMPLES);
    /** 금: 금 광석(0) → 금 블록(1) → 금 원석 블록(2) → 마그마 블록(3). */
    public static final ChainDef GOLD = metal("gold", METAL_STEP, ROCK_ADVANCE, ROCK_SAMPLES);
    /** 철: 철 광석(0) → 철 블록(1) → 철 원석 블록(2) → 마그마 블록(3). 라스트부터. */
    public static final ChainDef IRON = metal("iron", IRON_STEP, REFRACTORY_ADVANCE, REFRACTORY_SAMPLES);

    /**
     * 기타 암석: 콘크리트·프리즈머린·바다 랜턴·네더랙·흑암·유리·네더 벽돌·엔드 돌·퍼퍼 등(0) → 마그마 블록(1, 이후 돌 사슬이 용암으로).
     * 조약돌 → 마그마와 같은 확률. 돌 사슬의 조약돌 칸에 넣으면 자갈이 되므로 따로 둔다.
     */
    public static final ChainDef MISC_ROCK = new ChainDef(
            "misc_rock",
            List.of("minecraft:white_concrete", "minecraft:magma_block"),
            ChainMode.EXPOSED, ROCK_FLOOR,
            new double[][] {{0}, {0}, {0}, {0}, {0.05}, {0.6}, {1.0}},
            ROCK_JUMP, ROCK_ADVANCE, T2_SAMPLES, false, 0);

    // ── 이끼·덩굴: 식물과 같은 시기 (1단계부터 조금씩, 3단계부터 최소 Y 위 전부) ──
    private static final double[][] MOSS_STEP = {{0}, {0.05}, {0.2}, {0.9}, {0.95}, {1.0}, {1.0}};
    private static final int[] MOSS_FLOOR = {-1, -1, -1, 1, 1, 1, 1};
    private static final double[] MOSS_JUMP = {0, 0, 0, 0, 0, 0, 0};
    private static final int[] MOSS_ADVANCE = {0, 0, 0, 1, 1, 1, 1};

    private static ChainDef moss(String id, String from, String to) {
        return new ChainDef(id, List.of(from, to), ChainMode.TOP, MOSS_FLOOR, MOSS_STEP, MOSS_JUMP, MOSS_ADVANCE,
                SURFACE_COLUMNS, false, 0);
    }

    /** 이끼 낀 조약돌(0) → 조약돌(1). 조약돌부터는 rock 사슬을 따라간다. */
    public static final ChainDef MOSSY_COBBLESTONE = moss("mossy_cobblestone", "minecraft:mossy_cobblestone",
            "minecraft:cobblestone");
    /** 이끼 낀 석재 벽돌(0) → 석재 벽돌(1). */
    public static final ChainDef MOSSY_STONE_BRICKS = moss("mossy_stone_bricks", "minecraft:mossy_stone_bricks",
            "minecraft:stone_bricks");
    /** 이끼 블록(0) → 흙(1). 흙부터는 풍화 사슬을 따라간다. */
    public static final ChainDef MOSS_BLOCK = moss("moss_block", "minecraft:moss_block", "minecraft:dirt");
    /** 덩굴·발광 이끼·이끼 카펫(0) → 소멸(1). */
    public static final ChainDef VINES = moss("vines", "minecraft:vine", "minecraft:air");

    // ── 진흙: 물 옆이 아니면 말라 흙이 된다 (흙부터는 풍화 사슬). 공기에 닿은 면부터 (EXPOSED) ──
    // 진흙은 #heat/needs_dry 로 6방향에 물이 없을 때만 진행한다. 늪은 물이 증발한 뒤부터 마른다.
    private static final int[] MUD_SAMPLES = {0, 2, 4, 8, 9, 10, 12};

    /** 단단한 진흙·진흙 벽돌(계단·반 블록·담장 포함, 0) → 진흙(1) → 흙(2). */
    public static final ChainDef MUD = new ChainDef(
            "mud",
            List.of("minecraft:packed_mud", "minecraft:mud", "minecraft:dirt"),
            ChainMode.EXPOSED,
            new int[] {-1, -1, -1, -1, -1, 2, 2},                    // floor: 라스트부터 바로 흙
            new double[][] {
                    // 단단한→진흙  진흙→흙
                    {0,      0},      // 유예
                    {0.002,  0.005},  // 1단계
                    {0.01,   0.03},   // 2단계
                    {0.1,    0.5},    // 3단계 (비가 그치고 물이 마르는 시기)
                    {0.5,    0.95},   // 4단계
                    {0.95,   1.0},    // 라스트
                    {1.0,    1.0}     // 종말
            },
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 2, 2},                         // chunkAdvance
            MUD_SAMPLES, false, 0);

    /** 진흙 묻은 맹그로브 뿌리(0) → 맹그로브 뿌리(1) → 소멸(2). 마르는 시기는 진흙, 사라지는 시기는 잎·식물과 같다. */
    public static final ChainDef MANGROVE_ROOTS = new ChainDef(
            "mangrove_roots",
            List.of("minecraft:muddy_mangrove_roots", "minecraft:mangrove_roots", "minecraft:air"),
            ChainMode.EXPOSED,
            new int[] {-1, -1, -1, -1, -1, 1, 2},                    // floor
            new double[][] {
                    // 진흙 묻은→뿌리  뿌리→소멸
                    {0,      0},      // 유예
                    {0.005,  0},      // 1단계
                    {0.03,   0},      // 2단계
                    {0.5,    0.05},   // 3단계
                    {0.95,   0.3},    // 4단계
                    {1.0,    0.9},    // 라스트
                    {1.0,    1.0}     // 종말
            },
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 2, 2},                         // chunkAdvance
            MUD_SAMPLES, false, 0);

    /**
     * 잔해: 화분·종·가마솥과 마을·폐광의 금속·도자기 블록, 판유리·스컬크·머리·조명 등(0) → 소멸(1). 아이템은 떨어지지 않는다.
     * 어느 규칙에도 걸리지 않아 건물이 타 없어진 뒤 공중에 남던 것. 4단계부터 새 청크에서는 이미 사라져 있다.
     */
    public static final ChainDef DEBRIS = new ChainDef(
            "debris",
            List.of("minecraft:bell", "minecraft:air"),
            ChainMode.EXPOSED,
            new int[] {-1, -1, -1, -1, -1, -1, 1},                   // floor: 종말에 바로 사라짐
            new double[][] {{0}, {0}, {0}, {0.05}, {0.3}, {0.9}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 0, 1, 1, 1},                         // chunkAdvance
            new int[] {0, 0, 0, 8, 9, 10, 12},                       // 구간당 검사 수
            false, 0);

    /**
     * 뼈 블록(0) → 재(1). 뼈는 열에 타서 골회가 된다. 재부터는 풍화 사슬을 따라 사라진다.
     * 유기물이 섞여 탄산염보다 조금 이른 3단계부터. 공기에 닿은 면부터 (땅속에 묻힌 화석은 남는다).
     */
    public static final ChainDef BONE = new ChainDef(
            "bone",
            List.of("minecraft:bone_block", "solarapocalypseplus:ash"),
            ChainMode.EXPOSED, ROCK_FLOOR,
            new double[][] {{0}, {0}, {0}, {0.05}, {0.2}, {0.6}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 0, 1, 1, 1},                         // chunkAdvance
            new int[] {0, 0, 0, 4, 6, 8, 10},                        // 구간당 검사 수
            false, 0);

    /**
     * 산호: 죽은 산호 블록(0) → 모래(1). 모래부터는 풍화 사슬을 따라간다.
     * 공기에 닿은 면부터라 물에 잠긴 산호는 남고, 바다가 마르는 3단계부터 변한다.
     * 죽은 산호·부채 산호(식물 모양)는 식물 사슬의 죽은 덤불 칸이다.
     */
    public static final ChainDef CORAL = new ChainDef(
            "coral",
            List.of("minecraft:dead_tube_coral_block", "minecraft:sand"),
            ChainMode.EXPOSED, ROCK_FLOOR,
            new double[][] {{0}, {0}, {0}, {0.1}, {0.5}, {0.95}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 1, 1},                         // chunkAdvance
            new int[] {0, 0, 0, 8, 9, 10, 12},                       // 구간당 검사 수
            false, 0);

    public static final List<ChainDef> ALL = Stream.concat(Stream.of(WEATHERING, SANDSTONE, RED_SANDSTONE, LEAVES,
            PLANTS, CROPS, PLANTS_DROP, PLANTS_BURN, MOSSY_COBBLESTONE, MOSSY_STONE_BRICKS, MOSS_BLOCK, VINES,
            SNOW, ICE, ROCK, GRANITE, DIORITE, ANDESITE, DEEPSLATE, BASALT, MOON_STONE, TUFF, CARBONATE, QUICKLIME,
            POINTED_DRIPSTONE,
            OBSIDIAN, CLAY), Stream.concat(COLORED_TERRACOTTA.stream(), Stream.of(REFRACTORY, COPPER, GOLD, IRON,
            MISC_ROCK, MUD,
            MANGROVE_ROOTS, DEBRIS, BONE, CORAL))).toList();

    private DefaultChains() {
    }
}