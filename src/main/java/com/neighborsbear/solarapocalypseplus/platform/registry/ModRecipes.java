package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.item.HoodRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 레시피 종류. 두건: 바닐라 모양 레시피 + 양털 색. */
public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HoodRecipe>> HOOD =
            SERIALIZERS.register("hood", HoodRecipe.Serializer::new);

    private ModRecipes() {
    }
}
