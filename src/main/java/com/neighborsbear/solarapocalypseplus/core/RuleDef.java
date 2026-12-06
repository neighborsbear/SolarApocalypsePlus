package com.neighborsbear.solarapocalypseplus.core;

/**
 * 블록 규칙의 기본값. 실제 값은 config 에서 바뀔 수 있다.
 * 대상 블록은 태그 #solarapocalypseplus:rules/<id> 로 정한다.
 * @param result 결과 블록 id (예: "minecraft:dirt", 없애려면 "minecraft:air")
 */
public record RuleDef(String id, String result, RuleCondition condition,
                      Stage start, Stage free, Stage instant,
                      double chance, double freeChance, double freeMaxChance) {
}