package com.neighborsbear.solarapocalypseplus.platform.compat;

import net.minecraft.resources.ResourceKey;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Ad Astra 행성(Planet)과 행성 선택 화면을 리플렉션으로 읽는다. Ad Astra 클래스는 컴파일 때 없고,
 * 읽는 이름(dimension(), selectedPlanet)은 Ad Astra 자신의 이름이라 개발·배포 환경에서 같다.
 * 읽지 못하면 null (Ad Astra 버전이 달라도 크래시하지 않게).
 */
public final class AdAstraPlanets {
    public static final String PLANETS_SCREEN = "earth.terrarium.adastra.client.screens.PlanetsScreen";

    private static Method dimension;
    private static Field selectedPlanet;
    private static boolean failed;

    private AdAstraPlanets() {
    }

    /** Planet.dimension() 의 차원. */
    @Nullable
    public static ResourceKey<?> dimensionOf(@Nullable Object planet) {
        if (planet == null || failed) {
            return null;
        }
        try {
            if (dimension == null) {
                dimension = planet.getClass().getMethod("dimension");
            }
            return dimension.invoke(planet) instanceof ResourceKey<?> key ? key : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
            return null;
        }
    }

    /** 행성 선택 화면에서 지금 고른 행성의 차원. 고르지 않았거나 그 화면이 아니면 null. */
    @Nullable
    public static ResourceKey<?> selectedDimension(Object screen) {
        if (failed || !PLANETS_SCREEN.equals(screen.getClass().getName())) {
            return null;
        }
        try {
            if (selectedPlanet == null) {
                Field field = screen.getClass().getDeclaredField("selectedPlanet");
                field.setAccessible(true);
                selectedPlanet = field;
            }
            return dimensionOf(selectedPlanet.get(screen));
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
            return null;
        }
    }
}
