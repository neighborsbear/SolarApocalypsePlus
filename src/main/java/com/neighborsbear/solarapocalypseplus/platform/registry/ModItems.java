package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.item.HeatArmorItem;
import com.neighborsbear.solarapocalypseplus.world.item.HeatArmorMaterial;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import com.neighborsbear.solarapocalypseplus.world.item.UmbrellaItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.SmithingTemplateItem;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, SolarApocalypsePlus.MODID);

    /** 갑옷 재질 (1.21부터 레지스트리에 등록한다) */
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, SolarApocalypsePlus.MODID);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HEAT_RESISTANT_MATERIAL =
            ARMOR_MATERIALS.register("heat_resistant", HeatArmorMaterial::create);

    /** 바탕색: 숯, 점 색: 불씨 */
    public static final DeferredHolder<Item, Item> CHARRED_SPAWN_EGG = ITEMS.register("charred_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.CHARRED, 0x2B2522, 0xFF7A1A, new Item.Properties()));

    public static final DeferredHolder<Item, Item> CRUSHED_DIRT = ITEMS.register("crushed_dirt",
            () -> new BlockItem(ModBlocks.CRUSHED_DIRT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> ASH = ITEMS.register("ash",
            () -> new BlockItem(ModBlocks.ASH.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> WITHERED_LEAVES = ITEMS.register("withered_leaves",
            () -> new BlockItem(ModBlocks.WITHERED_LEAVES.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> COBBLED_GRANITE = block("cobbled_granite", ModBlocks.COBBLED_GRANITE);
    public static final DeferredHolder<Item, Item> COBBLED_DIORITE = block("cobbled_diorite", ModBlocks.COBBLED_DIORITE);
    public static final DeferredHolder<Item, Item> COBBLED_ANDESITE = block("cobbled_andesite", ModBlocks.COBBLED_ANDESITE);
    public static final DeferredHolder<Item, Item> COBBLED_TUFF = block("cobbled_tuff", ModBlocks.COBBLED_TUFF);
    public static final DeferredHolder<Item, Item> COBBLED_BASALT = block("cobbled_basalt", ModBlocks.COBBLED_BASALT);
    public static final DeferredHolder<Item, Item> QUICKLIME = block("quicklime", ModBlocks.QUICKLIME);
    public static final DeferredHolder<Item, Item> OBSIDIAN_MAGMA = block("obsidian_magma", ModBlocks.OBSIDIAN_MAGMA);
    public static final DeferredHolder<Item, Item> BROKEN_TERRACOTTA = block("broken_terracotta", ModBlocks.BROKEN_TERRACOTTA);
    public static final DeferredHolder<Item, Item> TERRACOTTA_POWDER = block("terracotta_powder", ModBlocks.TERRACOTTA_POWDER);
    /** 부서진 색 테라코타·색 테라코타 가루 아이템. 키는 색 이름. */
    public static final Map<String, DeferredHolder<Item, Item>> BROKEN_COLORED_TERRACOTTA = new LinkedHashMap<>();
    public static final Map<String, DeferredHolder<Item, Item>> COLORED_TERRACOTTA_POWDER = new LinkedHashMap<>();

    static {
        ModBlocks.BROKEN_COLORED_TERRACOTTA.forEach((color, b) ->
                BROKEN_COLORED_TERRACOTTA.put(color, block("broken_" + color + "_terracotta", b)));
        ModBlocks.COLORED_TERRACOTTA_POWDER.forEach((color, b) ->
                COLORED_TERRACOTTA_POWDER.put(color, block(color + "_terracotta_powder", b)));
    }
    public static final DeferredHolder<Item, Item> RELAY_FLAME = block("relay_flame", ModBlocks.RELAY_FLAME);
    public static final DeferredHolder<Item, Item> HEAT_GLASS = block("heat_glass", ModBlocks.HEAT_GLASS);
    public static final DeferredHolder<Item, Item> HEAT_GLASS_PANE = block("heat_glass_pane", ModBlocks.HEAT_GLASS_PANE);
    public static final DeferredHolder<Item, Item> METEOR_BLOCK = block("meteor_block", ModBlocks.METEOR_BLOCK);
    public static final DeferredHolder<Item, Item> IRIDIUM_ORE = block("iridium_ore", ModBlocks.IRIDIUM_ORE);
    /** 이리듐: 메테오의 이리듐 광석에서 바로 나오는 재료. 쓰임새는 엔딩 장치 단계에서. 불에 타지 않는다. */
    public static final DeferredHolder<Item, Item> IRIDIUM = ITEMS.register("iridium",
            () -> new Item(new Item.Properties().fireResistant()));

    // ── 엔딩 재료 (22-1). 모두 타지 않는다 (떨어진 아이템 발화 제외). 쓰임새는 22-2부터. ──
    public static final DeferredHolder<Item, Item> HIGH_DENSITY_METAL = fireproofBlock("high_density_metal",
            ModBlocks.HIGH_DENSITY_METAL);
    public static final DeferredHolder<Item, Item> REDSTONE_COATED_METAL = fireproofBlock("redstone_coated_metal",
            ModBlocks.REDSTONE_COATED_METAL);
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_HIGH_STRENGTH_METAL = fireproofBlock(
            "heat_resistant_high_strength_metal", ModBlocks.HEAT_RESISTANT_HIGH_STRENGTH_METAL);
    /** 세라믹 반죽: 점토 덩이 + 모래. 구우면 내열 세라믹. */
    public static final DeferredHolder<Item, Item> CERAMIC_PASTE = fireproof("ceramic_paste");
    /** 내열 세라믹: 우주왕복선 내열 타일처럼 실리카 세라믹. */
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_CERAMIC = fireproof("heat_resistant_ceramic");
    /** 금 반사판: 우주복 바이저의 금 코팅. */
    public static final DeferredHolder<Item, Item> GOLD_REFLECTOR = fireproof("gold_reflector");
    /** 광학 렌즈: 태양 관측용 필터·렌즈. */
    public static final DeferredHolder<Item, Item> OPTICAL_LENS = fireproof("optical_lens");
    /** 제어 회로: 장치의 전자 부품. */
    public static final DeferredHolder<Item, Item> CONTROL_CIRCUIT = fireproof("control_circuit");

    // ── 태양 관측기 (22-2). 모두 타지 않는다. ──
    public static final DeferredHolder<Item, Item> SUN_OBSERVER = fireproofBlock("sun_observer", ModBlocks.SUN_OBSERVER);
    /** 빈 좌표 결정: 태양 관측기·중력 측정기에 넣는 공통 재료. */
    public static final DeferredHolder<Item, Item> BLANK_COORDINATE_CRYSTAL = fireproof("blank_coordinate_crystal");
    /** 감광판: 태양 관측기에 넣는 재료. */
    public static final DeferredHolder<Item, Item> PHOTOSENSITIVE_PLATE = fireproof("photosensitive_plate");
    /** 태양 좌표: 태양 관측기가 만든다. 항성 안정화 장치에 쓴다. 네더의 별처럼 등급(노랑)과 반짝임. */
    public static final DeferredHolder<Item, Item> SUN_COORDINATES = coordinates("sun_coordinates");

    // ── 중력 측정기 (22-3). 모두 타지 않는다. ──
    public static final DeferredHolder<Item, Item> GRAVITY_METER = fireproofBlock("gravity_meter", ModBlocks.GRAVITY_METER);
    /** 기준 추: 중력 측정기에 넣는 재료. */
    public static final DeferredHolder<Item, Item> REFERENCE_WEIGHT = fireproof("reference_weight");
    /** 지구 좌표: 중력 측정기가 만든다. 항성 안정화 장치에 쓴다. 네더의 별처럼 등급(노랑)과 반짝임. */
    public static final DeferredHolder<Item, Item> EARTH_COORDINATES = coordinates("earth_coordinates");

    // ── 태양 에너지 (22-4). 모두 타지 않는다. ──
    public static final DeferredHolder<Item, Item> SOLAR_COLLECTOR = fireproofBlock("solar_collector", ModBlocks.SOLAR_COLLECTOR);
    /** 항성 안정화 장치 (22-5). */
    public static final DeferredHolder<Item, Item> STELLAR_STABILIZER = fireproofBlock("stellar_stabilizer",
            ModBlocks.STELLAR_STABILIZER);
    /** 태양 전지: 태양 집열기에서 충전해 항성 안정화 장치에 넣는다. 충전량은 데이터 컴포넌트. */
    public static final DeferredHolder<Item, Item> SOLAR_CELL = ITEMS.register("solar_cell",
            () -> new SolarCellItem(new Item.Properties().stacksTo(1).fireResistant()));

    /** 메테오 나침반: 가장 가까운 메테오의 이리듐 광석을 가리킨다. */
    public static final DeferredHolder<Item, Item> METEOR_COMPASS = ITEMS.register("meteor_compass",
            () -> new MeteorCompassItem(new Item.Properties().stacksTo(1)));

    /** 우산: 손에 들면 햇빛 열기를 막는다 (태그 umbrellas). 효과는 HeatSystem·HeatGear. */
    public static final DeferredHolder<Item, Item> CLOTH_UMBRELLA = ITEMS.register("cloth_umbrella",
            () -> new UmbrellaItem(new Item.Properties().durability(1500), ModTags.REPAIR_CLOTH_UMBRELLA));
    /** 반사 우산: 하늘 아래 발화도 막고 주변 열기를 줄인다 (태그 umbrellas/reflective). */
    public static final DeferredHolder<Item, Item> REFLECTIVE_UMBRELLA = ITEMS.register("reflective_umbrella",
            () -> new UmbrellaItem(new Item.Properties().durability(4500), ModTags.REPAIR_REFLECTIVE_UMBRELLA));

    /** 수통: 물을 여러 번 담아 마신다 (태그 drinks/medium). */
    public static final DeferredHolder<Item, Item> CANTEEN = ITEMS.register("canteen",
            () -> new CanteenItem(new Item.Properties().stacksTo(1)));

    /** 마른 두건: 효과 없음. 물에 적시면 젖은 두건. */
    public static final DeferredHolder<Item, Item> HOOD = ITEMS.register("hood",
            () -> new HoodItem(new Item.Properties().stacksTo(1), false, () -> ModItems.WET_HOOD.get()));
    /** 젖은 두건: 머리에 쓰면 열기 쌓이는 속도를 줄인다 (태그 wet_hoods). 쓰고 있으면 마른다. */
    public static final DeferredHolder<Item, Item> WET_HOOD = ITEMS.register("wet_hood",
            () -> new HoodItem(new Item.Properties().stacksTo(1), true, () -> ModItems.HOOD.get()));

    // ── 내열 장비 (24). 네더라이트 갑옷을 내열 강화 형판으로 강화한다. 모두 타지 않는다. ──
    /** 내열 강화 형판: 대장장이 작업대에서 네더라이트 갑옷 + 고강도 내열 금속 → 내열 갑옷. */
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_UPGRADE_SMITHING_TEMPLATE = ITEMS.register(
            "heat_resistant_upgrade_smithing_template", ModItems::heatResistantUpgradeTemplate);
    /** 내열 금속판: 내열 장비를 모루에서 고치는 재료 (1장에 25%). */
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_METAL_PLATE = fireproof("heat_resistant_metal_plate");
    /** 내열 갑옷: 부위마다 주변 열기를 줄이고, 4부위면 발화선 위에서도 불이 붙지 않는다 (태그 heat_resistant_armor). */
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_HELMET = heatArmor("heat_resistant_helmet", ArmorItem.Type.HELMET);
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_CHESTPLATE = heatArmor("heat_resistant_chestplate",
            ArmorItem.Type.CHESTPLATE);
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_LEGGINGS = heatArmor("heat_resistant_leggings",
            ArmorItem.Type.LEGGINGS);
    public static final DeferredHolder<Item, Item> HEAT_RESISTANT_BOOTS = heatArmor("heat_resistant_boots", ArmorItem.Type.BOOTS);

    /** 모드 창작 탭 아이콘 (종말 태양 그림). 탭에는 넣지 않는다. */
    public static final DeferredHolder<Item, Item> TAB_ICON = ITEMS.register("tab_icon", () -> new Item(new Item.Properties()));

    /** 도전과제 "태양이 이상하다" 아이콘 (1단계 태양 그림). 탭에는 넣지 않는다. */
    public static final DeferredHolder<Item, Item> STRANGE_SUN_ICON = ITEMS.register("strange_sun_icon",
            () -> new Item(new Item.Properties()));

    /** 도전과제 "더위 먹다" 아이콘 (더위 상태이상 그림). 탭에는 넣지 않는다. */
    public static final DeferredHolder<Item, Item> HEAT_ICON = ITEMS.register("heat_icon",
            () -> new Item(new Item.Properties()));

    /** 도전과제 "푸른 태양" 아이콘 (복원된 태양 그림). 탭에는 넣지 않는다. */
    public static final DeferredHolder<Item, Item> BLUE_SUN_ICON = ITEMS.register("blue_sun_icon",
            () -> new Item(new Item.Properties()));

    private static DeferredHolder<Item, Item> block(String name, DeferredHolder<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static DeferredHolder<Item, Item> fireproofBlock(String name,
                                                       DeferredHolder<net.minecraft.world.level.block.Block, net.minecraft.world.level.block.Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().fireResistant()));
    }

    /** 좌표 아이템: 네더의 별과 같이 UNCOMMON 등급, 늘 반짝이고, 타지 않는다. */
    private static DeferredHolder<Item, Item> coordinates(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().fireResistant().rarity(Rarity.UNCOMMON)
                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));
    }

    private static DeferredHolder<Item, Item> heatArmor(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new HeatArmorItem(HEAT_RESISTANT_MATERIAL, type,
                new Item.Properties().fireResistant()
                        .durability(type.getDurability(HeatArmorMaterial.DURABILITY_MULTIPLIER))));
    }

    /** 바닐라 네더라이트 강화 형판과 같은 모양의 설명·빈 칸 아이콘. 번역 키는 item.solarapocalypseplus.smithing_template.*. 타지 않는 성질은 ModBusEvents가 넣는다. */
    private static Item heatResistantUpgradeTemplate() {
        String prefix = "item." + SolarApocalypsePlus.MODID + ".smithing_template.heat_resistant_upgrade.";
        List<ResourceLocation> armorIcons = List.of(
                ResourceLocation.withDefaultNamespace("item/empty_armor_slot_helmet"),
                ResourceLocation.withDefaultNamespace("item/empty_armor_slot_chestplate"),
                ResourceLocation.withDefaultNamespace("item/empty_armor_slot_leggings"),
                ResourceLocation.withDefaultNamespace("item/empty_armor_slot_boots"));
        return new SmithingTemplateItem(
                Component.translatable(prefix + "applies_to").withStyle(ChatFormatting.BLUE),
                Component.translatable(prefix + "ingredients").withStyle(ChatFormatting.BLUE),
                Component.translatable("upgrade." + SolarApocalypsePlus.MODID + ".heat_resistant_upgrade")
                        .withStyle(ChatFormatting.GRAY),
                Component.translatable(prefix + "base_slot_description"),
                Component.translatable(prefix + "additions_slot_description"),
                armorIcons,
                List.of(ResourceLocation.withDefaultNamespace("item/empty_slot_ingot")));
    }

    private static DeferredHolder<Item, Item> fireproof(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().fireResistant()));
    }

    /**
     * Tough As Nails 가 있으면 이 모드 수통을 숨긴다 (창작 탭·JEI). 레시피는 데이터의 forge:mod_loaded 조건으로 막고,
     * 가진 수통은 TaN 빈 가죽 수통으로 바꾸는 레시피(canteen_to_tan)가 열린다.
     */
    public static boolean canteenHidden() {
        return ModList.get().isLoaded("toughasnails");
    }

    private ModItems() {
    }
}