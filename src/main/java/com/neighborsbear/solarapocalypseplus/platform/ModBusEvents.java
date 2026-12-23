package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 모드 버스 이벤트 (등록 단계). */
@EventBusSubscriber(modid = SolarApocalypsePlus.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModBusEvents {

    private ModBusEvents() {
    }

    /** 차드 능력치 = 좀비 능력치 (허스크와 같은 방식). */
    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.CHARRED.get(), Zombie.createAttributes().build());
    }

    @SubscribeEvent
    public static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.CHARRED_SPAWN_EGG.get());
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModItems.CRUSHED_DIRT.get());
            event.accept(ModItems.ASH.get());
            event.accept(ModItems.WITHERED_LEAVES.get());
            event.accept(ModItems.QUICKLIME.get());
            event.accept(ModItems.OBSIDIAN_MAGMA.get());
            event.accept(ModItems.TERRACOTTA_POWDER.get());
            ModItems.COLORED_TERRACOTTA_POWDER.values().forEach(item -> event.accept(item.get()));
            event.accept(ModItems.METEOR_BLOCK.get());
            event.accept(ModItems.IRIDIUM_ORE.get());
        } else if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ModItems.COBBLED_GRANITE.get());
            event.accept(ModItems.COBBLED_DIORITE.get());
            event.accept(ModItems.COBBLED_ANDESITE.get());
            event.accept(ModItems.COBBLED_TUFF.get());
            event.accept(ModItems.COBBLED_BASALT.get());
            event.accept(ModItems.BROKEN_TERRACOTTA.get());
            ModItems.BROKEN_COLORED_TERRACOTTA.values().forEach(item -> event.accept(item.get()));
            event.accept(ModItems.HIGH_DENSITY_METAL.get());
            event.accept(ModItems.REDSTONE_COATED_METAL.get());
            event.accept(ModItems.HEAT_RESISTANT_HIGH_STRENGTH_METAL.get());
        } else if (event.getTabKey() == CreativeModeTabs.COLORED_BLOCKS) {
            event.accept(ModItems.HEAT_GLASS.get());
            event.accept(ModItems.HEAT_GLASS_PANE.get());
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModItems.RELAY_FLAME.get());
            event.accept(ModItems.SUN_OBSERVER.get());
            event.accept(ModItems.GRAVITY_METER.get());
            event.accept(ModItems.SOLAR_COLLECTOR.get());
            event.accept(ModItems.STELLAR_STABILIZER.get());
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.METEOR_COMPASS.get());
            event.accept(ModItems.CLOTH_UMBRELLA.get());
            event.accept(ModItems.REFLECTIVE_UMBRELLA.get());
            for (DyeColor color : DyeColor.values()) {
                event.accept(HoodItem.withColor(new ItemStack(ModItems.HOOD.get()), color));
            }
            event.accept(((HoodItem) ModItems.WET_HOOD.get()).filled());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.HEAT_RESISTANT_HELMET.get());
            event.accept(ModItems.HEAT_RESISTANT_CHESTPLATE.get());
            event.accept(ModItems.HEAT_RESISTANT_LEGGINGS.get());
            event.accept(ModItems.HEAT_RESISTANT_BOOTS.get());
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS && !ModItems.canteenHidden()) {
            event.accept(ModItems.CANTEEN.get());
            event.accept(CanteenItem.filled(ModItems.CANTEEN.get()));
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ModItems.IRIDIUM.get());
            event.accept(ModItems.HEAT_RESISTANT_METAL_PLATE.get());
            event.accept(ModItems.HEAT_RESISTANT_UPGRADE_SMITHING_TEMPLATE.get());
            event.accept(ModItems.CERAMIC_PASTE.get());
            event.accept(ModItems.HEAT_RESISTANT_CERAMIC.get());
            event.accept(ModItems.GOLD_REFLECTOR.get());
            event.accept(ModItems.OPTICAL_LENS.get());
            event.accept(ModItems.CONTROL_CIRCUIT.get());
            event.accept(ModItems.BLANK_COORDINATE_CRYSTAL.get());
            event.accept(ModItems.PHOTOSENSITIVE_PLATE.get());
            event.accept(ModItems.SUN_COORDINATES.get());
            event.accept(ModItems.REFERENCE_WEIGHT.get());
            event.accept(ModItems.EARTH_COORDINATES.get());
            event.accept(ModItems.SOLAR_CELL.get());
            event.accept(SolarCellItem.full(ModItems.SOLAR_CELL.get()));
        }
    }

    /** 내열 강화 형판: 바닐라 SmithingTemplateItem은 속성을 받지 않으므로, 불·용암에 타지 않는 성질을 따로 넣는다. */
    @SubscribeEvent
    public static void onModifyComponents(ModifyDefaultComponentsEvent event) {
        event.modify(ModItems.HEAT_RESISTANT_UPGRADE_SMITHING_TEMPLATE.get(),
                builder -> builder.set(DataComponents.FIRE_RESISTANT, Unit.INSTANCE));
    }
}
