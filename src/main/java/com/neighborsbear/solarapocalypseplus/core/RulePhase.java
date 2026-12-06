package com.neighborsbear.solarapocalypseplus.core;

/** 현재 단계에서 블록 규칙이 어떤 진행 상태인가. */
public enum RulePhase {
    /** 아직 시작 전 */
    NONE,
    /** ① 조건에 맞는 블록만 */
    CONDITIONAL,
    /** ② 조건 없이 */
    FREE,
    /** ③ 즉시 (새 청크 생성 포함) */
    INSTANT
}