package com.neighborsbear.solarapocalypseplus.core;

/**
 * 열기 수치 계산 규칙. 열기는 0 ~ MAX. 상승 속도는 단계별로 DangerTable 에 있다.
 * level1~4 에 도달하면 더위 상태이상 Ⅰ~Ⅳ. Ⅳ 에서는 초당 strokeDamage 피해 (열사병).
 */
public record HeatModel(
        double shadeCooling,
        double rainCooling,
        double waterCooling,
        int level1,
        int level2,
        int level3,
        int level4,
        double strokeDamage,
        int drinkSmall,
        int drinkMedium,
        int drinkLarge,
        boolean interpolate) {

    public static final int MAX = 100;
    public static final int STROKE_AMPLIFIER = 3; // 더위 Ⅳ
    public static final HeatModel DEFAULT = new HeatModel(1, 5, 20, 40, 70, 90, 100, 0.5, 15, 30, 60, true);

    public HeatModel {
        if (!(0 < level1 && level1 < level2 && level2 < level3 && level3 < level4 && level4 <= MAX)) {
            throw new IllegalArgumentException("thresholds must satisfy 0 < level1 < level2 < level3 < level4 <= " + MAX);
        }
    }

    /**
     * seconds 초가 지난 뒤의 열기. sunRate, ambientRate 는 이미 노출 여부가 반영된 초당 값.
     * 물속이면 waterCooling, 비를 맞고 있으면 rainCooling 으로 식고 열기를 받지 않는다.
     */
    public double next(double heat, double sunRate, double ambientRate, boolean inWater, boolean inRain, int seconds) {
        double h = heat;
        if (inWater) {
            h -= waterCooling * seconds;
        } else if (inRain) {
            h -= rainCooling * seconds;
        } else {
            double gain = sunRate + ambientRate;
            h += gain > 0 ? gain * seconds : -shadeCooling * seconds;
        }
        return clamp(h);
    }

    /** 더위 상태이상 증폭값 (0 = Ⅰ … 3 = Ⅳ). 상태이상이 없으면 -1. */
    public int amplifierFor(double heat) {
        if (heat >= level4) {
            return 3;
        }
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

    public static double clamp(double heat) {
        return Math.max(0.0, Math.min(MAX, heat));
    }
}