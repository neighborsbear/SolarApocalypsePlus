package com.neighborsbear.solarapocalypseplus.core;

import java.util.Objects;

/**
 * 블록 규칙의 진행 시점과 확률. 확률은 '샘플러가 이 블록을 골랐을 때 바뀔 확률'.
 * @param start         ① 조건부 시작 단계
 * @param free          ② 조건 없음 시작 단계 (null = 없음)
 * @param instant       ③ 즉시 시작 단계 (null = 없음)
 * @param chance        ① 의 확률
 * @param freeChance    ② 가 시작될 때의 확률
 * @param freeMaxChance ③ 직전까지 올라가는 확률 (③ 이 없으면 freeChance 고정)
 */
public record RuleTiming(Stage start, Stage free, Stage instant,
                         double chance, double freeChance, double freeMaxChance) {

    public RuleTiming {
        Objects.requireNonNull(start, "start");
        if (free != null && free.ordinal() < start.ordinal()) {
            throw new IllegalArgumentException("freeStage must not be before startStage");
        }
        Stage lower = free != null ? free : start;
        if (instant != null && instant.ordinal() < lower.ordinal()) {
            throw new IllegalArgumentException("instantStage must not be before freeStage/startStage");
        }
    }

    public RulePhase phase(Stage stage) {
        if (instant != null && stage.ordinal() >= instant.ordinal()) {
            return RulePhase.INSTANT;
        }
        if (free != null && stage.ordinal() >= free.ordinal()) {
            return RulePhase.FREE;
        }
        if (stage.ordinal() >= start.ordinal()) {
            return RulePhase.CONDITIONAL;
        }
        return RulePhase.NONE;
    }

    public double chanceAt(ProgressState state, StageSchedule schedule) {
        return switch (phase(state.stage())) {
            case NONE -> 0.0;
            case CONDITIONAL -> chance;
            case INSTANT -> 1.0;
            case FREE -> freeChanceAt(state.tick(), schedule);
        };
    }

    /** ② 의 확률: ② 시작 시각부터 ③ 시작 시각까지 진행에 따라 freeChance → freeMaxChance. */
    private double freeChanceAt(long tick, StageSchedule schedule) {
        if (instant == null) {
            return freeChance;
        }
        long from = schedule.stageStartTick(free);
        long to = schedule.stageStartTick(instant);
        if (to <= from) {
            return freeMaxChance;
        }
        double f = Math.min(1.0, Math.max(0.0, (double) (tick - from) / (double) (to - from)));
        return freeChance + (freeMaxChance - freeChance) * f;
    }
}