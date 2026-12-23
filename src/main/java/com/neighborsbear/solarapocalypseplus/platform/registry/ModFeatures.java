package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.gen.ApocalypseTerrainFeature;
import com.neighborsbear.solarapocalypseplus.world.gen.RecentMeteorFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> APOCALYPSE_TERRAIN =
            FEATURES.register("apocalypse_terrain", ApocalypseTerrainFeature::new);
    /** apocalypse_terrain 바로 뒤에 실행 (바이옴 수정자 목록 순서) */
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> RECENT_METEOR =
            FEATURES.register("recent_meteor", RecentMeteorFeature::new);

    private ModFeatures() {
    }
}