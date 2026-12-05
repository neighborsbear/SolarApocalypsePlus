package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    public static final TagKey<Item> DRINKS_SMALL = item("drinks/small");
    public static final TagKey<Item> DRINKS_MEDIUM = item("drinks/medium");
    public static final TagKey<Item> DRINKS_LARGE = item("drinks/large");

    private ModTags() {
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, SolarApocalypsePlus.id(path));
    }
}