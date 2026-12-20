package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class ModTags {
    /** 항성 안정화 장치의 태양 좌표 칸에 들어가는 아이템 (기본: 태양 좌표, 이스터에그로 네더의 별). */
    public static final TagKey<Item> STABILIZER_SUN_COORDINATES = item("stabilizer/sun_coordinates");
    public static final TagKey<Item> DRINKS_SMALL = item("drinks/small");
    public static final TagKey<Item> DRINKS_MEDIUM = item("drinks/medium");
    public static final TagKey<Item> DRINKS_LARGE = item("drinks/large");

    /** 이 태그의 엔티티는 열기·더위·열사병을 받지 않는다. */
    public static final TagKey<EntityType<?>> HEAT_IMMUNE = entity("heat_immune");
    /** 이 태그의 엔티티는 더위는 받지만 열사병 피해는 받지 않는다. 언데드는 태그 없이도 해당. */
    public static final TagKey<EntityType<?>> NO_HEAT_STROKE = entity("no_heat_stroke");

    /** 비생물 엔티티: 위험 구역에서 타는 것 (기본: 떨어진 아이템, 액자, 그림, 갑옷 거치대, 보트, 광산 카트) */
    public static final TagKey<EntityType<?>> HEAT_BURNS = entity("heat/burns");
    /** 비생물 엔티티: 위험 구역에서 바로 사라지는 것 (기본: 눈덩이) */
    public static final TagKey<EntityType<?>> HEAT_EVAPORATES = entity("heat/evaporates");
    /** 비생물 엔티티: 위험 구역을 날면 불이 붙는 투사체 (기본: 화살) */
    public static final TagKey<EntityType<?>> HEAT_IGNITES = entity("heat/ignites");
    /** 비생물 엔티티: 다른 태그에 들어 있어도 영향 없음 (기본: 경험치 구슬, 떨어지는 블록). 생물용 heat_immune과 다르다. */
    public static final TagKey<EntityType<?>> HEAT_UNAFFECTED = entity("heat/immune");
    /** 떨어지는 메테오에 닿아도 부서지지 않는 엔티티 (기본: 마커·디스플레이·상호작용 같은 보이지 않는 기술용 엔티티) */
    public static final TagKey<EntityType<?>> METEOR_IMMUNE = entity("meteor/immune");
    /** 떨어져도 타지 않는 아이템 (바닐라 내화성 아이템은 태그 없이도 해당) */
    public static final TagKey<Item> HEAT_IMMUNE_ITEMS = item("heat/immune_items");

    /** 우산: 손(왼손 포함)에 들면 햇빛 열기를 막는다. 반사 우산 태그도 포함한다. */
    public static final TagKey<Item> UMBRELLAS = item("umbrellas");
    /** 반사 우산: 햇빛 열기에 더해 하늘 아래 발화를 막고 주변 열기를 줄인다. */
    public static final TagKey<Item> REFLECTIVE_UMBRELLAS = item("umbrellas/reflective");
    /** 허리띠 칸(Curios)에 넣고 키로 마실 수 있는 수통. */
    public static final TagKey<Item> BELT_DRINKS = item("belt_drinks");
    /** 젖은 두건: 머리에 쓰면 열기 쌓이는 속도를 줄인다 (햇빛·주변 열기 배율은 설정). */
    public static final TagKey<Item> WET_HOODS = item("wet_hoods");
    /** 내열 장비: 입은 부위마다 주변 열기를 줄이고, 4부위를 다 입으면 발화선 위에서도 불이 붙지 않는다. */
    public static final TagKey<Item> HEAT_RESISTANT_ARMOR = item("heat_resistant_armor");
    /** 모루 수리 재료: 내열 장비 (기본 내열 금속판), 천 우산 (기본 양털), 반사 우산 (기본 자수정 조각) */
    public static final TagKey<Item> REPAIR_HEAT_RESISTANT_ARMOR = item("repair/heat_resistant_armor");
    public static final TagKey<Item> REPAIR_CLOTH_UMBRELLA = item("repair/cloth_umbrella");
    public static final TagKey<Item> REPAIR_REFLECTIVE_UMBRELLA = item("repair/reflective_umbrella");

    /** 햇빛 가림 지붕 (차열 유리 등): 그 아래의 노출면 블록 변화·햇빛 물 증발을 막는다 (SunShield). */
    /** 가까이만 있어도 피해를 주는 뜨거운 블록 (MeteorHeat). 기본 메테오 블록 */
    public static final TagKey<Block> SCORCHING = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("heat/scorching"));
    /** 떨어지는 메테오가 부수며 뚫고 지나가는 블록 (녹지 않는 사슬의 블록은 태그 없이도 해당) */
    public static final TagKey<Block> METEOR_PASSES_THROUGH = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("meteor/passes_through"));
    /** 떨어지는 메테오가 반드시 멈추는 블록 (passes_through 보다 우선) */
    public static final TagKey<Block> METEOR_STOPS = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("meteor/stops"));
    /** 메테오 나침반이 가리키는 블록 (기본 #forge:ores/iridium) */
    public static final TagKey<Block> METEOR_COMPASS_TARGETS = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("meteor/compass_targets"));
    /** 메테오 나침반이 찾는 구조물 (옛날·최근 메테오) */
    public static final TagKey<Structure> METEOR_STRUCTURES = TagKey.create(Registries.STRUCTURE,
            SolarApocalypsePlus.id("meteors"));
    public static final TagKey<Block> SUN_SHIELDS = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("sun_shields"));

    private ModTags() {
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, SolarApocalypsePlus.id(path));
    }

    private static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, SolarApocalypsePlus.id(path));
    }
}