package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/** 기본 블록 규칙 목록. 순서대로 config 에 나타난다. */
public final class DefaultRules {
    private static final RuleCondition SKY = RuleCondition.SKY;
    private static final Stage S1 = Stage.STAGE_1;
    private static final Stage S2 = Stage.STAGE_2;
    private static final Stage S3 = Stage.STAGE_3;
    private static final Stage S4 = Stage.STAGE_4;
    private static final Stage LAST = Stage.LAST;

    public static final List<RuleDef> ALL = List.of(
            // 풍화 사슬: 잔디 → 흙 → 거친 흙 → 마른 흙 → 모래 → 재 → 소멸
            //          id                    result                               cond start free  instant chance free  freeMax
            new RuleDef("grass_to_dirt",      "minecraft:dirt",                    SKY, S1,   S2,   S3,     0.05, 0.02, 0.2),
            new RuleDef("dirt_to_coarse",     "minecraft:coarse_dirt",             SKY, S2,   S3,   S4,     0.04, 0.02, 0.2),
            new RuleDef("coarse_to_crushed",  "solarapocalypseplus:crushed_dirt",  SKY, S2,   S3,   S4,     0.04, 0.02, 0.2),
            new RuleDef("crushed_to_sand",    "minecraft:sand",                    SKY, S3,   S4,   LAST,   0.04, 0.02, 0.2),
            new RuleDef("sand_to_ash",        "solarapocalypseplus:ash",           SKY, S3,   S4,   LAST,   0.03, 0.02, 0.2),
            new RuleDef("ash_to_air",         "minecraft:air",                     SKY, S4,   null, LAST,   0.03, 0.0,  0.0)
    );

    private DefaultRules() {
    }
}