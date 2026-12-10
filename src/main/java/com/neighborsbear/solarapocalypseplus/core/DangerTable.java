package com.neighborsbear.solarapocalypseplus.core;

/** 단계별 위험선 표. 열기 속도는 단계 안에서 다음 단계 값까지 보간할 수 있다. */
public final class DangerTable {
    private static final int OFF = DangerLine.OFF;
    private static final int ALL = DangerLine.EVERYWHERE;

    public static final DangerTable DEFAULT = new DangerTable(new DangerLine[] {
            //              sun  ambientY ambient fireSky fireY  rain   stroke
            new DangerLine(0,   OFF,      0,      false,  OFF,   true,  false),  // 유예
            new DangerLine(1,   OFF,      0,      false,  OFF,   true,  false),  // 1단계
            new DangerLine(2,   63,       1,      false,  OFF,   true,  false),  // 2단계
            new DangerLine(4,   8,        2,      true,   63,    false, true),   // 3단계
            new DangerLine(6,   -16,      3,      true,   32,    false, true),   // 4단계
            new DangerLine(10,  ALL,      4,      true,   -16,   false, true),   // 라스트
            new DangerLine(20,  ALL,      8,      true,   -32,   false, true)    // 종말 (SURVIVE)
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

    /** 유예 기간은 바닐라와 같아야 하므로 다음 단계 값으로 보간하지 않는다 (늘 유예 값, 기본 0). */
    public double sunRate(ProgressState state, boolean interpolate) {
        double from = get(state.stage()).sunRate();
        if (!interpolate || !state.hasNext() || state.stage() == Stage.GRACE) {
            return from;
        }
        double to = lines[state.stage().ordinal() + 1].sunRate();
        return from + (to - from) * state.progress();
    }

    public double ambientRate(ProgressState state, boolean interpolate) {
        double from = get(state.stage()).ambientRate();
        if (!interpolate || !state.hasNext() || state.stage() == Stage.GRACE) {
            return from;
        }
        double to = lines[state.stage().ordinal() + 1].ambientRate();
        return from + (to - from) * state.progress();
    }
}