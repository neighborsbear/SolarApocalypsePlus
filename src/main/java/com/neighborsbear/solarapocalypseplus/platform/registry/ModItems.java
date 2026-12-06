package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SolarApocalypsePlus.MODID);

    /** 바탕색: 숯, 점 색: 불씨 */
    public static final RegistryObject<Item> CHARRED_SPAWN_EGG = ITEMS.register("charred_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.CHARRED, 0x2B2522, 0xFF7A1A, new Item.Properties()));

    public static final RegistryObject<Item> CRUSHED_DIRT = ITEMS.register("crushed_dirt",
            () -> new BlockItem(ModBlocks.CRUSHED_DIRT.get(), new Item.Properties()));
    public static final RegistryObject<Item> ASH = ITEMS.register("ash",
            () -> new BlockItem(ModBlocks.ASH.get(), new Item.Properties()));
    public static final RegistryObject<Item> WITHERED_LEAVES = ITEMS.register("withered_leaves",
            () -> new BlockItem(ModBlocks.WITHERED_LEAVES.get(), new Item.Properties()));

    private ModItems() {
    }
}