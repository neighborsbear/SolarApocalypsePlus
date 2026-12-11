package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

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

    public static final RegistryObject<Item> COBBLED_GRANITE = block("cobbled_granite", ModBlocks.COBBLED_GRANITE);
    public static final RegistryObject<Item> COBBLED_DIORITE = block("cobbled_diorite", ModBlocks.COBBLED_DIORITE);
    public static final RegistryObject<Item> COBBLED_ANDESITE = block("cobbled_andesite", ModBlocks.COBBLED_ANDESITE);
    public static final RegistryObject<Item> COBBLED_TUFF = block("cobbled_tuff", ModBlocks.COBBLED_TUFF);
    public static final RegistryObject<Item> COBBLED_BASALT = block("cobbled_basalt", ModBlocks.COBBLED_BASALT);
    public static final RegistryObject<Item> QUICKLIME = block("quicklime", ModBlocks.QUICKLIME);
    public static final RegistryObject<Item> OBSIDIAN_MAGMA = block("obsidian_magma", ModBlocks.OBSIDIAN_MAGMA);
    public static final RegistryObject<Item> BROKEN_TERRACOTTA = block("broken_terracotta", ModBlocks.BROKEN_TERRACOTTA);
    public static final RegistryObject<Item> TERRACOTTA_POWDER = block("terracotta_powder", ModBlocks.TERRACOTTA_POWDER);
    /** 부서진 색 테라코타·색 테라코타 가루 아이템. 키는 색 이름. */
    public static final Map<String, RegistryObject<Item>> BROKEN_COLORED_TERRACOTTA = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Item>> COLORED_TERRACOTTA_POWDER = new LinkedHashMap<>();

    static {
        ModBlocks.BROKEN_COLORED_TERRACOTTA.forEach((color, b) ->
                BROKEN_COLORED_TERRACOTTA.put(color, block("broken_" + color + "_terracotta", b)));
        ModBlocks.COLORED_TERRACOTTA_POWDER.forEach((color, b) ->
                COLORED_TERRACOTTA_POWDER.put(color, block(color + "_terracotta_powder", b)));
    }
    public static final RegistryObject<Item> RELAY_FLAME = block("relay_flame", ModBlocks.RELAY_FLAME);
    public static final RegistryObject<Item> HEAT_GLASS = block("heat_glass", ModBlocks.HEAT_GLASS);
    public static final RegistryObject<Item> HEAT_GLASS_PANE = block("heat_glass_pane", ModBlocks.HEAT_GLASS_PANE);
    public static final RegistryObject<Item> METEOR_BLOCK = block("meteor_block", ModBlocks.METEOR_BLOCK);
    public static final RegistryObject<Item> IRIDIUM_ORE = block("iridium_ore", ModBlocks.IRIDIUM_ORE);
    /** 이리듐: 메테오의 이리듐 광석에서 바로 나오는 재료. 쓰임새는 엔딩 장치 단계에서. 불에 타지 않는다. */
    public static final RegistryObject<Item> IRIDIUM = ITEMS.register("iridium",
            () -> new Item(new Item.Properties().fireResistant()));

    /** 메테오 나침반: 가장 가까운 메테오의 이리듐 광석을 가리킨다. */
    public static final RegistryObject<Item> METEOR_COMPASS = ITEMS.register("meteor_compass",
            () -> new MeteorCompassItem(new Item.Properties().stacksTo(1)));

    /** 우산: 손에 들면 햇빛 열기를 막는다 (태그 umbrellas). 효과는 HeatSystem·HeatGear. */
    public static final RegistryObject<Item> CLOTH_UMBRELLA = ITEMS.register("cloth_umbrella",
            () -> new Item(new Item.Properties().durability(200)));
    /** 반사 우산: 하늘 아래 발화도 막고 주변 열기를 줄인다 (태그 umbrellas/reflective). */
    public static final RegistryObject<Item> REFLECTIVE_UMBRELLA = ITEMS.register("reflective_umbrella",
            () -> new Item(new Item.Properties().durability(600)));

    /** 수통: 물을 여러 번 담아 마신다 (태그 drinks/medium). */
    public static final RegistryObject<Item> CANTEEN = ITEMS.register("canteen",
            () -> new CanteenItem(new Item.Properties().stacksTo(1)));

    /** 마른 두건: 효과 없음. 물에 적시면 젖은 두건. */
    public static final RegistryObject<Item> HOOD = ITEMS.register("hood",
            () -> new HoodItem(new Item.Properties().stacksTo(1), false, () -> ModItems.WET_HOOD.get()));
    /** 젖은 두건: 머리에 쓰면 열기 쌓이는 속도를 줄인다 (태그 wet_hoods). 쓰고 있으면 마른다. */
    public static final RegistryObject<Item> WET_HOOD = ITEMS.register("wet_hood",
            () -> new HoodItem(new Item.Properties().stacksTo(1), true, () -> ModItems.HOOD.get()));

    /** 모드 창작 탭 아이콘 (종말 태양 그림). 탭에는 넣지 않는다. */
    public static final RegistryObject<Item> TAB_ICON = ITEMS.register("tab_icon", () -> new Item(new Item.Properties()));

    private static RegistryObject<Item> block(String name, RegistryObject<net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private ModItems() {
    }
}