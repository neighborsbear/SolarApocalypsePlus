package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 모드 버스 이벤트 (등록 단계). */
@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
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
            event.accept(ModItems.CHARRED_SPAWN_EGG);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModItems.CRUSHED_DIRT);
            event.accept(ModItems.ASH);
            event.accept(ModItems.WITHERED_LEAVES);
            event.accept(ModItems.QUICKLIME);
            event.accept(ModItems.OBSIDIAN_MAGMA);
            event.accept(ModItems.TERRACOTTA_POWDER);
            ModItems.COLORED_TERRACOTTA_POWDER.values().forEach(event::accept);
            event.accept(ModItems.METEOR_BLOCK);
            event.accept(ModItems.IRIDIUM_ORE);
        } else if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ModItems.COBBLED_GRANITE);
            event.accept(ModItems.COBBLED_DIORITE);
            event.accept(ModItems.COBBLED_ANDESITE);
            event.accept(ModItems.COBBLED_TUFF);
            event.accept(ModItems.COBBLED_BASALT);
            event.accept(ModItems.BROKEN_TERRACOTTA);
            ModItems.BROKEN_COLORED_TERRACOTTA.values().forEach(event::accept);
            event.accept(ModItems.HIGH_DENSITY_METAL);
            event.accept(ModItems.REDSTONE_COATED_METAL);
            event.accept(ModItems.HEAT_RESISTANT_HIGH_STRENGTH_METAL);
        } else if (event.getTabKey() == CreativeModeTabs.COLORED_BLOCKS) {
            event.accept(ModItems.HEAT_GLASS);
            event.accept(ModItems.HEAT_GLASS_PANE);
        } else if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModItems.RELAY_FLAME);
            event.accept(ModItems.SUN_OBSERVER);
            event.accept(ModItems.GRAVITY_METER);
            event.accept(ModItems.SOLAR_COLLECTOR);
            event.accept(ModItems.STELLAR_STABILIZER);
        } else if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.METEOR_COMPASS);
            event.accept(ModItems.CLOTH_UMBRELLA);
            event.accept(ModItems.REFLECTIVE_UMBRELLA);
            for (DyeColor color : DyeColor.values()) {
                event.accept(HoodItem.withColor(new ItemStack(ModItems.HOOD.get()), color));
            }
            event.accept(((HoodItem) ModItems.WET_HOOD.get()).filled());
        } else if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.HEAT_RESISTANT_HELMET);
            event.accept(ModItems.HEAT_RESISTANT_CHESTPLATE);
            event.accept(ModItems.HEAT_RESISTANT_LEGGINGS);
            event.accept(ModItems.HEAT_RESISTANT_BOOTS);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS && !ModItems.canteenHidden()) {
            event.accept(ModItems.CANTEEN);
            event.accept(CanteenItem.filled(ModItems.CANTEEN.get()));
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ModItems.IRIDIUM);
            event.accept(ModItems.HEAT_RESISTANT_METAL_PLATE);
            event.accept(ModItems.HEAT_RESISTANT_UPGRADE_SMITHING_TEMPLATE);
            event.accept(ModItems.CERAMIC_PASTE);
            event.accept(ModItems.HEAT_RESISTANT_CERAMIC);
            event.accept(ModItems.GOLD_REFLECTOR);
            event.accept(ModItems.OPTICAL_LENS);
            event.accept(ModItems.CONTROL_CIRCUIT);
            event.accept(ModItems.BLANK_COORDINATE_CRYSTAL);
            event.accept(ModItems.PHOTOSENSITIVE_PLATE);
            event.accept(ModItems.SUN_COORDINATES);
            event.accept(ModItems.REFERENCE_WEIGHT);
            event.accept(ModItems.EARTH_COORDINATES);
            event.accept(ModItems.SOLAR_CELL);
            event.accept(SolarCellItem.full(ModItems.SOLAR_CELL.get()));
        }
    }
}