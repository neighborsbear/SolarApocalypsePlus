package com.neighborsbear.solarapocalypseplus.core;

/** 단계별 시작일로 일차·단계·진행률을 계산한다. Minecraft 코드에 의존하지 않는다. */
public final class StageSchedule {
    public static final long TICKS_PER_DAY = 24000L;
    /** 섬광 시각: 하루 중 완전히 어두워진 뒤 (14000틱) */
    public static final long FLASH_TIME_OF_DAY = 14000L;

    /** 기본 일정: 유예 1, 1단계 2, 2단계 9, 3단계 16, 4단계 23, 라스트 30, 종말 37 */
    public static final StageSchedule DEFAULT =
            new StageSchedule(new long[] {1, 2, 9, 16, 23, 30, 37}, true);

    private final long[] startDays;
    private final boolean doomEnabled;

    public StageSchedule(long[] startDays, boolean doomEnabled) {
        if (startDays.length != Stage.values().length) {
            throw new IllegalArgumentException("startDays must have " + Stage.values().length + " entries");
        }
        for (int i = 1; i < startDays.length; i++) {
            if (startDays[i] <= startDays[i - 1]) {
                throw new IllegalArgumentException("startDays must be strictly increasing");
            }
        }
        this.startDays = startDays.clone();
        this.doomEnabled = doomEnabled;
    }

    public static long dayOf(long tick) {
        return Math.floorDiv(Math.max(tick, 0L), TICKS_PER_DAY) + 1;
    }

    public static long startTickOf(long day) {
        return (day - 1) * TICKS_PER_DAY;
    }

    /** 종말 단계를 쓰는가. 끄면 라스트에서 멈춘다. */
    public boolean doomEnabled() {
        return doomEnabled;
    }

    /** 이 단계가 시작되는 일차. */
    public long stageStartDay(Stage stage) {
        return startDays[stage.ordinal()];
    }

    /** 이 단계가 시작되는 월드 시간. */
    public long stageStartTick(Stage stage) {
        return startTickOf(startDays[stage.ordinal()]);
    }

    /** 1단계 시작 전날 밤. 기본 일정에서는 1일 차 14000틱. */
    public long flashTick() {
        long dayBeforeStage1 = startDays[Stage.STAGE_1.ordinal()] - 1;
        return startTickOf(dayBeforeStage1) + FLASH_TIME_OF_DAY;
    }

    public ProgressState compute(long tick) {
        long t = Math.max(tick, 0L);
        long day = dayOf(t);
        int lastIndex = doomEnabled ? Stage.DOOM.ordinal() : Stage.LAST.ordinal();

        int index = 0;
        for (int i = 0; i <= lastIndex; i++) {
            if (day >= startDays[i]) {
                index = i;
            }
        }

        boolean hasNext = index < lastIndex;
        double progress;
        if (hasNext) {
            long from = startTickOf(startDays[index]);
            long to = startTickOf(startDays[index + 1]);
            progress = (double) (t - from) / (double) (to - from);
        } else {
            progress = 1.0;
        }
        progress = Math.min(1.0, Math.max(0.0, progress));

        return new ProgressState(t, day, Stage.values()[index], progress, hasNext);
    }
}