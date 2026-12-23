package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.entity.Charred;
import com.neighborsbear.solarapocalypseplus.world.entity.FallingMeteor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SolarApocalypsePlus.MODID);

    /** 크기와 추적 거리는 바닐라 좀비·허스크와 같다. */
    public static final DeferredHolder<EntityType<?>, EntityType<Charred>> CHARRED = ENTITIES.register("charred",
            () -> EntityType.Builder.<Charred>of(Charred::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .fireImmune()
                    .build(SolarApocalypsePlus.id("charred").toString()));

    /** 하늘 멀리서도 보이게 추적 거리를 넓히고, 빠르게 움직이니 매 틱 위치를 보낸다. */
    public static final DeferredHolder<EntityType<?>, EntityType<FallingMeteor>> FALLING_METEOR = ENTITIES.register("falling_meteor",
            () -> EntityType.Builder.<FallingMeteor>of(FallingMeteor::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(16)
                    // 클라이언트가 직선 경로를 스스로 따라가므로 위치 갱신은 가끔만 (FallingMeteor.lerpTo)
                    .updateInterval(20)
                    .fireImmune()
                    .build(SolarApocalypsePlus.id("falling_meteor").toString()));

    private ModEntities() {
    }
}