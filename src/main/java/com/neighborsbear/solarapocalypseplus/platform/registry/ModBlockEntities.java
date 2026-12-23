package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.block.entity.GravityMeterBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SolarCollectorBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.StellarStabilizerBlockEntity;
import com.neighborsbear.solarapocalypseplus.world.block.entity.SunObserverBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SolarApocalypsePlus.MODID);

    /** 태양 관측기: 재료·결과물과 측정 상태를 가진다. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SunObserverBlockEntity>> SUN_OBSERVER =
            BLOCK_ENTITIES.register("sun_observer", () -> BlockEntityType.Builder
                    .of(SunObserverBlockEntity::new, ModBlocks.SUN_OBSERVER.get()).build(null));

    /** 중력 측정기: 재료·결과물과 측정 상태를 가진다. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GravityMeterBlockEntity>> GRAVITY_METER =
            BLOCK_ENTITIES.register("gravity_meter", () -> BlockEntityType.Builder
                    .of(GravityMeterBlockEntity::new, ModBlocks.GRAVITY_METER.get()).build(null));

    /** 태양 집열기: 충전 중인 태양 전지를 가진다. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarCollectorBlockEntity>> SOLAR_COLLECTOR =
            BLOCK_ENTITIES.register("solar_collector", () -> BlockEntityType.Builder
                    .of(SolarCollectorBlockEntity::new, ModBlocks.SOLAR_COLLECTOR.get()).build(null));

    /** 항성 안정화 장치: 두 좌표·태양 전지와 충전 상태를 가진다. */
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StellarStabilizerBlockEntity>> STELLAR_STABILIZER =
            BLOCK_ENTITIES.register("stellar_stabilizer", () -> BlockEntityType.Builder
                    .of(StellarStabilizerBlockEntity::new, ModBlocks.STELLAR_STABILIZER.get()).build(null));

    private ModBlockEntities() {
    }
}
