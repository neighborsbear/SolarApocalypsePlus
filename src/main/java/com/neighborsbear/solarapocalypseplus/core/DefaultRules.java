package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/** 기본 블록 규칙 목록. 순서대로 config 에 나타난다. */
public final class DefaultRules {
    public static final List<RuleDef> ALL = List.of(
            //          id               result            condition           start          free           instant        chance free  freeMax
            new RuleDef("grass_to_dirt", "minecraft:dirt", RuleCondition.SKY, Stage.STAGE_1, Stage.STAGE_2, Stage.STAGE_3, 0.05, 0.02, 0.2)
    );

    private DefaultRules() {
    }
}