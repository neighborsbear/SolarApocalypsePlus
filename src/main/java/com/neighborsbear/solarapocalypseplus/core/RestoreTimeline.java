package com.neighborsbear.solarapocalypseplus.core;

/**
 * 복원 연출 시간표 (로더와 무관). t = 경과 비율 0~1.
 * 0~0.5 태양이 천천히 90%까지 줄고 0~0.15 가스가 나타남, 0.5~0.65 급격히 바닐라 크기로 줄며 파란 태양으로 서서히 바뀜,
 * 0.45~0.65 가스가 천천히 사라짐, 0.5~0.7 하늘이 원래 색으로. (기본 40초면 천천히 20초, 급격히 6초)
 * 소리: 0에 시작음, 0~0.65 낮은 웅웅거림(점점 높아짐), 0.5에 붕괴음, 0.65에 완료음.
 */
public final class RestoreTimeline {
    /** 급격히 줄기 시작 (붕괴음) */
    public static final float SLOW_END = 0.5f;
    /** 바닐라 크기·파란 태양이 됨 (완료음) */
    public static final float FAST_END = 0.65f;
    private static final float GAS_IN_END = 0.15f;
    private static final float GAS_OUT_START = 0.45f;
    private static final float GAS_OUT_END = 0.65f;
    private static final float HUM_IN_END = 0.1f;
    private static final float HUM_LOW_PITCH = 0.5f;
    private static final float HUM_HIGH_PITCH = 1.2f;
    private static final float SKY_START = 0.5f;
    private static final float SKY_END = 0.7f;
    /** 천천히 줄어드는 동안 남는 크기 비율 (급격히 줄기 시작할 때의 크기) */
    private static final float SLOW_SHRINK = 0.9f;

    private RestoreTimeline() {
    }

    /** 태양 크기. from = 복원 직전 크기 배율, 끝은 1 (바닐라). */
    public static float sunScale(float t, float from) {
        float mid = from * SLOW_SHRINK;
        if (t < SLOW_END) {
            return lerp(smooth(t / SLOW_END), from, mid);
        }
        if (t < FAST_END) {
            float u = (t - SLOW_END) / (FAST_END - SLOW_END);
            return lerp(u * u * u, mid, 1.0f);
        }
        return 1.0f;
    }

    /** 파란 태양 비율 0~1. 급격히 줄어드는 동안 처음과 끝은 느리게, 가운데는 빠르게 바뀐다. */
    public static float blueAmount(float t) {
        return smooth((t - SLOW_END) / (FAST_END - SLOW_END));
    }

    /** 웅웅거림 크기 0~1: 처음에 나타나 급격히 줄어드는 동안 사라진다. */
    public static float humVolume(float t) {
        if (t < SLOW_END) {
            return smooth(t / HUM_IN_END);
        }
        return 1.0f - smooth((t - SLOW_END) / (FAST_END - SLOW_END));
    }

    /** 웅웅거림 음높이: 천천히 줄어드는 동안 낮은 음에서 높아진다. */
    public static float humPitch(float t) {
        return lerp(Math.min(1.0f, t / SLOW_END), HUM_LOW_PITCH, HUM_HIGH_PITCH);
    }

    /** 성운 가스 투명도 0~1 */
    public static float gasAlpha(float t) {
        if (t < GAS_IN_END) {
            return smooth(t / GAS_IN_END);
        }
        if (t < GAS_OUT_START) {
            return 1.0f;
        }
        if (t < GAS_OUT_END) {
            return 1.0f - smooth((t - GAS_OUT_START) / (GAS_OUT_END - GAS_OUT_START));
        }
        return 0.0f;
    }

    /** 하늘·달의 붉은 정도에 곱할 값 (1 = 복원 직전 그대로, 0 = 원래 하늘) */
    public static float skyFactor(float t) {
        if (t < SKY_START) {
            return 1.0f;
        }
        if (t < SKY_END) {
            return 1.0f - smooth((t - SKY_START) / (SKY_END - SKY_START));
        }
        return 0.0f;
    }

    private static float smooth(float x) {
        float c = Math.max(0.0f, Math.min(1.0f, x));
        return c * c * (3.0f - 2.0f * c);
    }

    private static float lerp(float a, float from, float to) {
        return from + (to - from) * a;
    }
}
