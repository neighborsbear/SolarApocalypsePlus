package com.neighborsbear.solarapocalypseplus.core;

/** 사슬 위치 계산. Minecraft 코드에 의존하지 않는다. */
public final class ChainProgress {

    private ChainProgress() {
    }

    /**
     * 한 번 검사될 때의 다음 위치.
     * @param pos       현재 위치
     * @param last      마지막 위치 (소멸)
     * @param step      한 칸 전진 확률
     * @param jump      두 칸 전진 확률
     * @param finalStep 마지막 바로 앞에서 소멸로 넘어갈 확률
     * @param floor     최소 위치 (-1 = 없음)
     * @param roll      0.0 ~ 1.0 난수
     */
    public static int next(int pos, int last, double step, double jump, double finalStep, int floor, double roll) {
        int p = Math.max(pos, floor);
        if (p >= last) {
            return last;
        }
        if (p == last - 1) {
            return roll < finalStep ? last : p;
        }
        if (roll < jump) {
            return Math.min(last, p + 2);
        }
        if (roll < jump + step) {
            return p + 1;
        }
        return p;
    }
}