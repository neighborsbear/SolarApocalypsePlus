package com.neighborsbear.solarapocalypseplus.core;

/**
 * 뭉텅이 모양: 가로 size×size, 아래로 size 칸 (size 는 홀수).
 * 기준점은 맨 위 층의 가운데다. 수면이나 지표에서 아래로 파내는 모양 (물 증발, 나중에 암석 용융 등).
 * 위치는 위에서 아래 순서로 dx, dy, dz 를 이어 붙여 저장한다 (dy 는 0 ~ -(size-1)).
 * 만든 뒤에는 읽기만 하므로 어느 스레드에서도 쓸 수 있다.
 */
public record Clump(int size, int[] offsets) {

    /** 크기 1, 3, 5 의 미리 만든 모양 */
    public static final Clump ONE = of(1);
    public static final Clump THREE = of(3);
    public static final Clump FIVE = of(5);

    /** size×size×size 모양을 만든다. size 는 1 이상의 홀수. */
    public static Clump of(int size) {
        if (size < 1 || size % 2 == 0) {
            throw new IllegalArgumentException("clump size must be odd and at least 1: " + size);
        }
        int r = size / 2;
        int[] offsets = new int[size * size * size * 3];
        int i = 0;
        for (int dy = 0; dy > -size; dy--) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    offsets[i++] = dx;
                    offsets[i++] = dy;
                    offsets[i++] = dz;
                }
            }
        }
        return new Clump(size, offsets);
    }

    /** 위치 개수 */
    public int count() {
        return offsets.length / 3;
    }

    public int dx(int i) {
        return offsets[i * 3];
    }

    public int dy(int i) {
        return offsets[i * 3 + 1];
    }

    public int dz(int i) {
        return offsets[i * 3 + 2];
    }
}
