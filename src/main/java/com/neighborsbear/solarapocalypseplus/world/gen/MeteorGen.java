package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;

/**
 * 새 청크 메테오 설정. 월드 생성 스레드에서 읽으므로 한 번에 바꾸는 읽기 전용 스냅샷으로 둔다.
 */
public final class MeteorGen {
    /**
     * @param oldEnabled    옛날 메테오(땅속)가 생성된다
     * @param recentEnabled 최근 메테오(지표 구덩이)가 생성된다
     * @param recentChance  단계별로 배치 칸마다 최근 메테오가 실제로 생기는 확률
     * @param craterRadius  크기별 구덩이 반지름
     */
    public record Settings(boolean oldEnabled, boolean recentEnabled, double[] recentChance, int[] craterRadius) {
        public double recentChance(Stage stage) {
            return recentChance[stage.ordinal()];
        }

        public int craterRadius(MeteorSize size) {
            return craterRadius[size.ordinal()];
        }
    }

    public static final Settings DEFAULT = new Settings(true, true,
            new double[]{0, 0, 0, 0, 0.3, 0.6, 1.0}, new int[]{4, 6, 8});

    private static volatile Settings settings = DEFAULT;

    private MeteorGen() {
    }

    public static Settings settings() {
        return settings;
    }

    /** 메인 스레드(설정 적용)에서 부른다. 배열은 복사해 둔다. */
    public static void configure(boolean oldEnabled, boolean recentEnabled, double[] recentChance, int[] craterRadius) {
        settings = new Settings(oldEnabled, recentEnabled, recentChance.clone(), craterRadius.clone());
    }
}
