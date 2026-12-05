package com.neighborsbear.solarapocalypseplus.core;

/** 단계별 위험선 표. */
public final class DangerTable {
    public static final DangerTable DEFAULT = new DangerTable(new DangerLine[] {
            new DangerLine(false, DangerLine.OFF),        // 유예
            new DangerLine(true, DangerLine.OFF),         // 1단계
            new DangerLine(true, 63),                     // 2단계
            new DangerLine(true, 8),                      // 3단계
            new DangerLine(true, -16),                    // 4단계
            new DangerLine(true, DangerLine.EVERYWHERE),  // 라스트
            new DangerLine(true, DangerLine.EVERYWHERE)   // 종말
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
}