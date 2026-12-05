package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

public final class ModTags {
    public static final TagKey<Item> DRINKS_SMALL = item("drinks/small");
    public static final TagKey<Item> DRINKS_MEDIUM = item("drinks/medium");
    public static final TagKey<Item> DRINKS_LARGE = item("drinks/large");

    /** 이 태그의 엔티티는 열기·더위·열사병을 받지 않는다. */
    public static final TagKey<EntityType<?>> HEAT_IMMUNE = entity("heat_immune");
    /** 이 태그의 엔티티는 더위는 받지만 열사병 피해는 받지 않는다. 언데드는 태그 없이도 해당. */
    public static final TagKey<EntityType<?>> NO_HEAT_STROKE = entity("no_heat_stroke");

    private ModTags() {
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, SolarApocalypsePlus.id(path));
    }

    private static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, SolarApocalypsePlus.id(path));
    }
}