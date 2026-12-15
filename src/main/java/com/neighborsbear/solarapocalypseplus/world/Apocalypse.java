package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** 서버에서 현재 진행 상태를 얻고 바꾸는 진입점. 설정값은 platform 쪽에서 configure()로 넣어 준다. */
public final class Apocalypse {
    private static volatile StageSchedule schedule = StageSchedule.DEFAULT;
    private static volatile boolean rememberHighestDay = false;
    /** 월드 생성 작업 스레드가 읽는 현재 단계. null = 지형을 바꾸지 않음 (복원됨, 월드 없음) */
    private static volatile Stage generationStage = null;

    private Apocalypse() {
    }

    public static void configure(StageSchedule newSchedule, boolean remember) {
        schedule = newSchedule;
        rememberHighestDay = remember;
    }

    public static StageSchedule schedule() {
        return schedule;
    }

    /** 진행 계산에 쓰는 시간. rememberHighestDay 가 켜져 있으면 저장된 최고 시간 이상. */
    public static long effectiveTick(MinecraftServer server) {
        long tick = server.overworld().getDayTime();
        if (rememberHighestDay) {
            tick = Math.max(tick, ApocalypseData.get(server).getHighestTick());
        }
        return tick;
    }

    public static ProgressState current(MinecraftServer server) {
        return schedule.compute(effectiveTick(server));
    }

    public static Stage generationStage() {
        return generationStage;
    }

    /** 메인 스레드에서 호출: 생성용 현재 단계를 갱신한다. */
    public static void updateGenerationStage(MinecraftServer server) {
        generationStage = ApocalypseData.get(server).isRestored() ? null : current(server).stage();
    }

    public static void clearGenerationStage() {
        generationStage = null;
    }

    /** 아직 섬광이 나오지 않았고, 섬광 시각을 지났으면 true. */
    public static boolean shouldFlash(MinecraftServer server) {
        ApocalypseData data = ApocalypseData.get(server);
        return !data.isFlashShown()
                && !data.isRestored()
                && effectiveTick(server) >= schedule.flashTick();
    }

    /** 도달한 최고 시간을 갱신한다. 서버 틱에서 주기적으로 호출. */
    public static void trackHighest(MinecraftServer server) {
        ApocalypseData data = ApocalypseData.get(server);
        long tick = server.overworld().getDayTime();
        if (tick > data.getHighestTick()) {
            data.setHighestTick(tick);
        }
    }

    /**
     * 모든 차원의 시간을 N일 차의 timeOfDay 틱으로 바꾸고, 저장된 최고 시간도 맞춘다.
     * @param timeOfDay 하루 안의 시각 0 ~ 23999
     */
    public static void setDay(MinecraftServer server, long day, long timeOfDay) {
        long tick = StageSchedule.startTickOf(day) + timeOfDay;
        for (ServerLevel level : server.getAllLevels()) {
            level.setDayTime(tick);
        }
        ApocalypseData data = ApocalypseData.get(server);
        data.setHighestTick(tick);
        // 섬광 시각 이전으로 돌아가면 섬광을 다시 보여 줄 수 있게 한다
        if (tick < schedule.flashTick()) {
            data.setFlashShown(false);
        }
        updateGenerationStage(server);
    }

    /** 복원 상태를 켜거나 끈다. 켜지면 날짜와 상관없이 재앙 효과와 블록 변형이 멈춘다 (이미 쌓인 열기는 저절로 식는다). */
    public static void setRestored(MinecraftServer server, boolean restored) {
        ApocalypseData data = ApocalypseData.get(server);
        if (restored && !data.isRestored()) {
            // 복원 연출의 시작 시각 (클라이언트가 같은 시간표로 재생)
            data.setRestoredAt(server.overworld().getGameTime());
        } else if (!restored) {
            data.setRestoredAt(-1L);
        }
        data.setRestored(restored);
        updateGenerationStage(server);
    }
}
