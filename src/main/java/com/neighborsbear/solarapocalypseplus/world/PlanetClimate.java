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
     * @param weathering 풍화(SURFACE·TOP 사슬: 풍화·사암·잎·식물·눈 등) 속도 배율 (39-3)
     * @param burning    하늘 아래 발화·바로 타는 블록 확률 배율. 0 이면 라스트 일괄 소멸도 없음
     * @param melting    암석 용융(EXPOSED 사슬: 돌·흑요석·점토 등) 속도 배율
     * @param evaporation 물 증발 확률 배율 (즉시 증발은 그대로)
     * @param meteorRate  메테오 배율 (39-5): 떨어지는 메테오 빈도(그곳의 단계)에 곱한다
     * @param shootingStarRate 별똥별 배율 (39-7): 별똥별 개수(오버월드 단계)에 곱한다
     * @param airless     대기가 없는 곳: 별똥별이 낮에도 비에도 보인다
     */
    public record Planet(double danger, Stage maxStage, Stage noColdFrom, double weathering, double burning,
                         double melting, double evaporation, double meteorRate, double shootingStarRate,
                         boolean airless) {
    }

    /** 오버월드의 블록 변화·메테오 배율 (모두 1). 단계 상한 없음. */
    private static final Planet OVERWORLD = new Planet(1, Stage.DOOM, Stage.GRACE, 1, 1, 1, 1, 1, 1, false);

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

    /** 행성 기후 목록 전체 (차원 id → 설정). 오버월드는 들어 있지 않다. */
    public static Map<ResourceLocation, Planet> planets() {
        return planets;
    }

    /** 이 곳의 설정. 오버월드와 목록에 없는 곳은 null. */
    @Nullable
    public static Planet planet(Level level) {
        return planets.get(level.dimension().location());
    }

    /**
     * 블록 변화(사슬·발화·물 증발)가 도는 곳의 설정: 오버월드는 배율 1, 목록의 곳은 그 설정, 그 밖은 null (변화 없음).
     */
    @Nullable
    public static Planet blockPlanet(Level level) {
        return level.dimension() == Level.OVERWORLD ? OVERWORLD : planet(level);
    }

    /**
     * 이 곳에서 블록 변화가 따르는 단계: 단계 상한으로 자른다. 블록 변화가 없는 곳이거나 stage 가 null 이면 null.
     * 어느 스레드에서도 호출 가능.
     */
    @Nullable
    public static Stage blockStage(Level level, @Nullable Stage stage) {
        Planet planet = blockPlanet(level);
        if (planet == null || stage == null) {
            return null;
        }
        return stage.ordinal() > planet.maxStage().ordinal() ? planet.maxStage() : stage;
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
     * Ad Astra 온도를 고친다: 오버월드 단계가 추위가 없어지는 단계 이상이고 복원 전이면, 춥던 곳을 지구 온도까지 올린다
     * (원래 더 따뜻하면 그대로). 최대 단계로 자르지 않는다 (화성은 1단계까지만 겪어도 라스트부터 따뜻하다).
     */
    public static short temperature(ResourceLocation dimension, short original) {
        Stage stage = currentStage;
        Planet planet = planets.get(dimension);
        if (stage == null || restored || planet == null || original >= comfortTemperature) {
            return original;
        }
        return stage.ordinal() >= planet.noColdFrom().ordinal() ? comfortTemperature : original;
    }
}
