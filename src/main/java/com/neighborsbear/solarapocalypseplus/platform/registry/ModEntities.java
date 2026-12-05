package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.entity.Charred;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SolarApocalypsePlus.MODID);

    /** 크기와 추적 거리는 바닐라 좀비·허스크와 같다. */
    public static final RegistryObject<EntityType<Charred>> CHARRED = ENTITIES.register("charred",
            () -> EntityType.Builder.<Charred>of(Charred::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .fireImmune()
                    .build(SolarApocalypsePlus.id("charred").toString()));

    private ModEntities() {
    }
}