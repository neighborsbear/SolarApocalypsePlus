package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.mojang.serialization.Codec;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 아이템에 저장하는 값 (1.20.1판의 아이템 NBT를 대신한다). */
public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SolarApocalypsePlus.MODID);

    /** 수통: 남은 물과 채울 때의 용량 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CanteenItem.Water>> CANTEEN_WATER =
            COMPONENTS.registerComponentType("canteen_water", builder -> builder
                    .persistent(CanteenItem.Water.CODEC).networkSynchronized(CanteenItem.Water.STREAM_CODEC));
    /** 젖은 두건: 남은 초와 가득 젖었을 때의 초 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HoodItem.Wetness>> HOOD_WETNESS =
            COMPONENTS.registerComponentType("hood_wetness", builder -> builder
                    .persistent(HoodItem.Wetness.CODEC).networkSynchronized(HoodItem.Wetness.STREAM_CODEC));
    /** 두건 색 (양털 색) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeColor>> HOOD_COLOR =
            COMPONENTS.registerComponentType("hood_color", builder -> builder
                    .persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC));
    /** 태양 전지 충전량 (0~1) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> SOLAR_CHARGE =
            COMPONENTS.registerComponentType("solar_charge", builder -> builder
                    .persistent(Codec.DOUBLE).networkSynchronized(ByteBufCodecs.DOUBLE));
    /** 메테오 나침반이 가리키는 곳 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MeteorCompassItem.Target>> METEOR_TARGET =
            COMPONENTS.registerComponentType("meteor_target", builder -> builder
                    .persistent(MeteorCompassItem.Target.CODEC).networkSynchronized(MeteorCompassItem.Target.STREAM_CODEC));

    private ModDataComponents() {
    }
}
