package com.neighborsbear.solarapocalypseplus.core;

/** 사슬 위치 계산. Minecraft 코드에 의존하지 않는다. */
public final class ChainProgress {

    private ChainProgress() {
    }

    /**
     * 한 번 검사될 때의 다음 위치.
     * @param pos   현재 위치
     * @param last  마지막 위치 (소멸)
     * @param steps 위치별 한 칸 전진 확률 (steps[i] = i → i+1)
     * @param jump  두 칸 전진 확률 (마지막을 넘지 않을 때만)
     * @param floor 최소 위치 (-1 = 없음)
     * @param speed 확률 배율
     * @param roll  0.0 ~ 1.0 난수
     */
    public static int next(int pos, int last, double[] steps, double jump, int floor, double speed, double roll) {
        int p = Math.max(pos, floor);
        if (p >= last) {
            return last;
        }
        double j = Math.min(1.0, jump * speed);
        double s = p < steps.length ? Math.min(1.0, steps[p] * speed) : 0.0;
        if (p + 2 <= last && roll < j) {
            return p + 2;
        }
        if (roll < j + s) {
            return p + 1;
        }
        return p;
    }
}