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
            new int[] {-1, -1, -1, 1, 2, 4, 6},                      // floor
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
            new int[] {0, 1, 2, 8, 16, 32, 32});                     // columns

    public static final List<ChainDef> ALL = List.of(WEATHERING);

    private DefaultChains() {
    }
}