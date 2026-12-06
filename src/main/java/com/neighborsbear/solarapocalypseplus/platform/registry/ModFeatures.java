package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.gen.ApocalypseTerrainFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, SolarApocalypsePlus.MODID);

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> APOCALYPSE_TERRAIN =
            FEATURES.register("apocalypse_terrain", ApocalypseTerrainFeature::new);

    private ModFeatures() {
    }
}