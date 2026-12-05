package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** 비가 금지된 단계에서는 오버월드를 맑게 유지한다. 게임룰은 건드리지 않는다. */
public final class WeatherControl {
    private static final int CLEAR_TICKS = 6000; // 다음 확인까지 맑음 유지

    private WeatherControl() {
    }

    public static void apply(MinecraftServer server) {
        if (ApocalypseData.get(server).isRestored()) {
            return;
        }
        DangerLine line = HeatSystem.danger().get(Apocalypse.current(server).stage());
        ServerLevel overworld = server.overworld();
        if (!line.rainAllowed() && (overworld.isRaining() || overworld.isThundering())) {
            overworld.setWeatherParameters(CLEAR_TICKS, 0, false, false);
        }
    }
}