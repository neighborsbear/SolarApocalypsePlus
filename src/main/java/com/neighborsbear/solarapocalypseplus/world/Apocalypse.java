package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** 서버에서 현재 진행 상태를 얻고 바꾸는 진입점. 설정값은 platform 쪽에서 configure()로 넣어 준다. */
public final class Apocalypse {
    private static volatile StageSchedule schedule = StageSchedule.DEFAULT;
    private static volatile boolean rememberHighestDay = false;

    private Apocalypse() {
    }

    public static void configure(StageSchedule newSchedule, boolean remember) {
        schedule = newSchedule;
        rememberHighestDay = remember;
    }

    public static ProgressState current(MinecraftServer server) {
        long tick = server.overworld().getDayTime();
        if (rememberHighestDay) {
            tick = Math.max(tick, ApocalypseData.get(server).getHighestTick());
        }
        return schedule.compute(tick);
    }

    /** 도달한 최고 시간을 갱신한다. 서버 틱에서 주기적으로 호출. */
    public static void trackHighest(MinecraftServer server) {
        ApocalypseData data = ApocalypseData.get(server);
        long tick = server.overworld().getDayTime();
        if (tick > data.getHighestTick()) {
            data.setHighestTick(tick);
        }
    }

    /** 모든 차원의 시간을 N일 차 아침으로 바꾸고, 저장된 최고 시간도 맞춘다. */
    public static void setDay(MinecraftServer server, long day) {
        long tick = StageSchedule.startTickOf(day);
        for (ServerLevel level : server.getAllLevels()) {
            level.setDayTime(tick);
        }
        ApocalypseData.get(server).setHighestTick(tick);
    }
}