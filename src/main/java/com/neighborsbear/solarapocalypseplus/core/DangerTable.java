package com.neighborsbear.solarapocalypseplus.core;

/** 단계별 위험선 표. 열기 속도는 단계 안에서 다음 단계 값까지 보간할 수 있다. */
public final class DangerTable {
    public static final DangerTable DEFAULT = new DangerTable(new DangerLine[] {
            new DangerLine(0, DangerLine.OFF, 0),          // 유예
            new DangerLine(1, DangerLine.OFF, 0),          // 1단계
            new DangerLine(2, 63, 1),                      // 2단계
            new DangerLine(4, 8, 2),                       // 3단계
            new DangerLine(6, -16, 3),                     // 4단계
            new DangerLine(10, DangerLine.EVERYWHERE, 4),  // 라스트
            new DangerLine(20, DangerLine.EVERYWHERE, 8)   // 종말
    });

    private final DangerLine[] lines;

    public DangerTable(DangerLine[] lines) {
        if (lines.length != Stage.values().length) {
            throw new IllegalArgumentException("lines must have " + Stage.values().length + " entries");
        }
        this.lines = lines.clone();
    }

    public DangerLine get(Stage stage) {
        return lines[stage.ordinal()];
    }

    public double sunRate(ProgressState state, boolean interpolate) {
        double from = get(state.stage()).sunRate();
        if (!interpolate || !state.hasNext()) {
            return from;
        }
        double to = lines[state.stage().ordinal() + 1].sunRate();
        return from + (to - from) * state.progress();
    }

    public double ambientRate(ProgressState state, boolean interpolate) {
        double from = get(state.stage()).ambientRate();
        if (!interpolate || !state.hasNext()) {
            return from;
        }
        double to = lines[state.stage().ordinal() + 1].ambientRate();
        return from + (to - from) * state.progress();
    }
}