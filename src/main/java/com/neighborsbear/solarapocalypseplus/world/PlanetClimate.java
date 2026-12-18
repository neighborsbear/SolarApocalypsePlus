package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 우리 태양계의 다른 곳(Ad Astra 궤도·달·화성)의 기후 (39-2). 같은 태양이라 오버월드와 같은 단계를 따르되,
 * 곳마다 위험도(열기 배율), 겪는 단계의 상한(태양에서 멀수록 낮음), 추위가 없어지는 단계가 다르다.
 * 오버월드는 위험도 1, 상한 없음. 표는 설정에서 바꾸고, 지금 단계는 서버가 1초마다 알려 준다 (Ad Astra 온도용).
 */
public final class PlanetClimate {
    /**
     * @param danger     열기 배율 (오버월드 1). 0 이하면 열기 없음.
     * @param maxStage   이 곳이 겪는 가장 높은 단계 (지금 단계가 더 뒤면 이 단계의 끝으로 본다)
     * @param noColdFrom 이 단계부터 Ad Astra 추위가 없어진다 (복원 전까지)
     */
    public record Planet(double danger, Stage maxStage, Stage noColdFrom) {
    }

    private static volatile Map<ResourceLocation, Planet> planets = Map.of();
    /** 추위가 없어진 곳의 온도 (Ad Astra 단위 °C, 지구 15) */
    private static volatile short comfortTemperature = 15;
    /** 서버가 알려 준 지금 단계와 복원 여부 (Ad Astra 온도는 서버 없이도 물어서) */
    private static volatile Stage currentStage = null;
    private static volatile boolean restored = false;

    private PlanetClimate() {
    }

    public static void configure(Map<ResourceLocation, Planet> newPlanets, int comfort) {
        planets = Map.copyOf(newPlanets);
        comfortTemperature = (short) comfort;
    }

    /** 서버 틱(1초)마다: 지금 단계를 기억한다. */
    public static void update(MinecraftServer server) {
        currentStage = Apocalypse.current(server).stage();
        restored = ApocalypseData.get(server).isRestored();
    }

    /** 서버가 멈추면 지운다. */
    public static void reset() {
        currentStage = null;
        restored = false;
    }

    /** 이 곳의 설정. 오버월드와 목록에 없는 곳은 null. */
    @Nullable
    public static Planet planet(Level level) {
        return planets.get(level.dimension().location());
    }

    /** 열기 배율: 오버월드 1, 목록의 곳은 위험도, 그 밖 0. */
    public static double danger(Level level) {
        if (level.dimension() == Level.OVERWORLD) {
            return 1.0;
        }
        Planet planet = planet(level);
        return planet == null ? 0.0 : Math.max(0.0, planet.danger());
    }

    /** 이 곳이 실제로 겪는 진행 상태: 단계가 상한보다 뒤면 상한 단계의 끝. */
    public static ProgressState effective(Level level, ProgressState state) {
        Planet planet = planet(level);
        if (planet == null || state.stage().ordinal() <= planet.maxStage().ordinal()) {
            return state;
        }
        return new ProgressState(state.tick(), state.day(), planet.maxStage(), 1.0, false);
    }

    /**
     * Ad Astra 온도를 고친다: 추위가 없어지는 단계 이상이고 복원 전이면, 춥던 곳을 지구 온도까지 올린다
     * (원래 더 따뜻하면 그대로).
     */
    public static short temperature(ResourceLocation dimension, short original) {
        Stage stage = currentStage;
        Planet planet = planets.get(dimension);
        if (stage == null || restored || planet == null || original >= comfortTemperature) {
            return original;
        }
        Stage felt = stage.ordinal() > planet.maxStage().ordinal() ? planet.maxStage() : stage;
        return felt.ordinal() >= planet.noColdFrom().ordinal() ? comfortTemperature : original;
    }
}
