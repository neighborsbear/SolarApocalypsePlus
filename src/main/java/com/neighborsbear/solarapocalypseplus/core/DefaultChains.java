package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/** 기본 블록 사슬 목록. 단계 순서: 유예, 1, 2, 3, 4, 라스트, 종말 */
public final class DefaultChains {

    /** SURFACE 사슬들이 공유하는 청크당 열 검사 수 */
    private static final int[] SURFACE_COLUMNS = {0, 1, 2, 8, 16, 32, 32};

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
                    {1.0,    0.1,    0.06,     0.04,     0.02,    0.05},   // 3단계
                    {1.0,    1.0,    0.15,     0.1,      0.2,     0.2},    // 4단계
                    {1.0,    1.0,    1.0,      0.5,      0.5,     1.0},    // 라스트
                    {1.0,    1.0,    1.0,      1.0,      1.0,     1.0}     // 종말
            },
            new double[] {0, 0, 0.001, 0.01, 0.03, 0.1, 0.5},       // jump
            new int[] {0, 0, 0, 1, 3, 4, 6},                         // chunkAdvance
            SURFACE_COLUMNS, false);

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
            ChainMode.SURFACE, SANDSTONE_FLOOR, SANDSTONE_STEP, SANDSTONE_JUMP, SANDSTONE_ADVANCE, SURFACE_COLUMNS, false);

    /** 붉은 사암 계열(0) → 붉은 모래(1). 붉은 모래부터는 풍화 사슬을 따라간다. */
    public static final ChainDef RED_SANDSTONE = new ChainDef(
            "red_sandstone",
            List.of("minecraft:red_sandstone", "minecraft:red_sand"),
            ChainMode.SURFACE, SANDSTONE_FLOOR, SANDSTONE_STEP, SANDSTONE_JUMP, SANDSTONE_ADVANCE, SURFACE_COLUMNS, false);

    /** 잎·식물 공통: [단계][시들기, 소멸] */
    private static final double[][] PLANT_STEP = {
            {0, 0}, {0.05, 0}, {0.2, 0}, {1.0, 0.05}, {1.0, 0.3}, {1.0, 1.0}, {1.0, 1.0}
    };
    private static final int[] PLANT_FLOOR = {-1, -1, -1, 1, 1, 2, 2};
    private static final double[] PLANT_JUMP = {0, 0, 0, 0, 0, 0, 0};
    private static final int[] PLANT_ADVANCE = {0, 0, 0, 1, 1, 2, 2};

    /** 잎(0) → 시든 잎(1) → 소멸(2). 맨 위 블록부터 시든다. */
    public static final ChainDef LEAVES = new ChainDef(
            "leaves",
            List.of("minecraft:oak_leaves", "solarapocalypseplus:withered_leaves", "minecraft:air"),
            ChainMode.TOP, PLANT_FLOOR, PLANT_STEP, PLANT_JUMP, PLANT_ADVANCE, SURFACE_COLUMNS, false);

    /** 풀·꽃·묘목(0) → 죽은 덤불(1) → 소멸(2). */
    public static final ChainDef PLANTS = new ChainDef(
            "plants",
            List.of("minecraft:grass", "minecraft:dead_bush", "minecraft:air"),
            ChainMode.TOP, PLANT_FLOOR, PLANT_STEP, PLANT_JUMP, PLANT_ADVANCE, SURFACE_COLUMNS, false);

    /** 농작물(0) → 부서짐(1). 플레이어가 부순 것처럼 아이템이 떨어진다. */
    public static final ChainDef CROPS = new ChainDef(
            "crops",
            List.of("minecraft:wheat", "minecraft:air"),
            ChainMode.TOP,
            new int[] {-1, -1, -1, 1, 1, 1, 1},                      // floor
            new double[][] {{0}, {0.05}, {0.2}, {1.0}, {1.0}, {1.0}, {1.0}},
            new double[] {0, 0, 0, 0, 0, 0, 0},                      // jump
            new int[] {0, 0, 0, 1, 1, 1, 1},                         // chunkAdvance
            SURFACE_COLUMNS, true);

    public static final List<ChainDef> ALL = List.of(WEATHERING, SANDSTONE, RED_SANDSTONE, LEAVES, PLANTS, CROPS);

    private DefaultChains() {
    }
}