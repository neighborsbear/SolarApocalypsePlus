package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;

/**
 * 비가 금지된 단계에서는 바닐라의 '맑음 남은 시간'을 계속 채워 두어 비가 아예 시작되지 않게 한다.
 * 이미 비가 오고 있으면(예: /weather rain) 맑게 되돌린다. 게임룰은 건드리지 않는다.
 */
public final class WeatherControl {
    private static final int CLEAR_TICKS = 24000;  // 한 번 채울 때의 맑음 시간 (하루)
    private static final int REFILL_BELOW = 1200;  // 남은 맑음 시간이 1분 아래면 다시 채운다

    private WeatherControl() {
    }

    public static void apply(MinecraftServer server) {
        if (ApocalypseData.get(server).isRestored()) {
            return;
        }
        DangerLine line = HeatSystem.danger().get(Apocalypse.current(server).stage());
        if (line.rainAllowed()) {
            return;
        }
        ServerLevel overworld = server.overworld();
        ServerLevelData data = server.getWorldData().overworldData();
        if (overworld.isRaining() || overworld.isThundering() || data.getClearWeatherTime() < REFILL_BELOW) {
            overworld.setWeatherParameters(CLEAR_TICKS, 0, false, false);
        }
    }
}