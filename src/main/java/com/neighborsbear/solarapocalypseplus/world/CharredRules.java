package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/** 좀비 → 차드 변환과 자연 스폰 대체 규칙. 설정값은 platform 쪽에서 configure()로 넣어 준다. */
public final class CharredRules {
    /** 단계별 자연 스폰 대체 확률 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_SPAWN_CHANCE = {0, 0, 0, 0.10, 0.25, 0.50, 0.75};

    private static volatile boolean conversionEnabled = true;
    private static volatile Stage conversionMinStage = Stage.STAGE_3;
    private static volatile double[] spawnChance = DEFAULT_SPAWN_CHANCE.clone();

    private CharredRules() {
    }

    public static void configure(boolean enabled, Stage minStage, double[] chances) {
        conversionEnabled = enabled;
        conversionMinStage = minStage;
        spawnChance = chances.clone();
    }

    /** 이 좀비가 죽는 대신 차드로 변해야 하는가. 일반 좀비인지는 호출하는 쪽에서 확인한다. */
    public static boolean shouldConvert(Zombie zombie) {
        Level level = zombie.level();
        MinecraftServer server = level.getServer();
        if (!conversionEnabled || server == null || level.dimension() != Level.OVERWORLD
                || ApocalypseData.get(server).isRestored()) {
            return false;
        }
        if (Apocalypse.current(server).stage().ordinal() < conversionMinStage.ordinal()) {
            return false;
        }
        return zombie.isOnFire() && HeatSystem.hasHeatEffect(zombie);
    }

    /** 지금 단계에서 좀비 자연 스폰을 차드로 바꿀 확률. */
    public static double spawnChance(MinecraftServer server) {
        if (ApocalypseData.get(server).isRestored()) {
            return 0;
        }
        return spawnChance[Apocalypse.current(server).stage().ordinal()];
    }
}