package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/** 기본 블록 사슬 목록. 단계 순서: 유예, 1, 2, 3, 4, 라스트, 종말 */
public final class DefaultChains {

    /** 풍화: 잔디(0) → 흙(1) → 거친 흙(2) → 마른 흙(3) → 모래(4) → 재(5) → 소멸(6) */
    public static final ChainDef WEATHERING = new ChainDef(
            "weathering",
            List.of("minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt",
                    "solarapocalypseplus:crushed_dirt", "minecraft:sand", "solarapocalypseplus:ash", "minecraft:air"),
            ChainMode.SURFACE,
            new int[]    {-1,   -1,    -1,     1,     2,    4,    6},     // floor
            new double[] {0,    0.003, 0.005,  0.03,  0.1,  0.5,  1.0},   // step
            new double[] {0,    0,     0.0005, 0.005, 0.02, 0.1,  0.5},   // jump
            new double[] {0,    0.01,  0.02,   0.05,  0.2,  1.0,  1.0},   // finalStep (재 소멸)
            new int[]    {0,    0,     0,      1,     3,    4,    6},     // chunkAdvance
            new int[]    {0,    1,     1,      2,     8,    32,   32});   // columns

    public static final List<ChainDef> ALL = List.of(WEATHERING);

    private DefaultChains() {
    }
}