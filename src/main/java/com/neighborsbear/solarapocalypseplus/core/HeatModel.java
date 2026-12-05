package com.neighborsbear.solarapocalypseplus.core;

/**
 * 열기 수치 계산 규칙. 열기는 0 ~ MAX. 모든 속도는 '초당' 값.
 * level1~3 에 도달하면 더위 상태이상 Ⅰ~Ⅲ.
 */
public record HeatModel(
        int sunRate,
        int ambientRate,
        int shadeCooling,
        int waterCooling,
        int level1,
        int level2,
        int level3,
        int drinkSmall,
        int drinkMedium,
        int drinkLarge) {

    public static final int MAX = 100;
    public static final HeatModel DEFAULT = new HeatModel(2, 2, 1, 20, 40, 70, 90, 15, 30, 60);

    public HeatModel {
        if (!(0 < level1 && level1 < level2 && level2 < level3 && level3 <= MAX)) {
            throw new IllegalArgumentException("thresholds must satisfy 0 < level1 < level2 < level3 <= " + MAX);
        }
    }

    /** seconds 초가 지난 뒤의 열기. */
    public int next(int heat, boolean sun, boolean ambient, boolean inWater, int seconds) {
        int h = heat;
        if (inWater) {
            h -= waterCooling * seconds;
        } else {
            int gain = (sun ? sunRate : 0) + (ambient ? ambientRate : 0);
            h += gain > 0 ? gain * seconds : -shadeCooling * seconds;
        }
        return clamp(h);
    }

    /** 더위 상태이상 증폭값. 상태이상이 없으면 -1. */
    public int amplifierFor(int heat) {
        if (heat >= level3) {
            return 2;
        }
        if (heat >= level2) {
            return 1;
        }
        if (heat >= level1) {
            return 0;
        }
        return -1;
    }

    public static int clamp(int heat) {
        return Math.max(0, Math.min(MAX, heat));
    }
}