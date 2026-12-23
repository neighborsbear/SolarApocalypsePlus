package com.neighborsbear.solarapocalypseplus.world.item;

import com.mojang.serialization.MapCodec;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.HashMap;
import java.util.Map;

/**
 * 두건 레시피: 바닐라 모양 레시피 그대로 맞추고, 결과 두건에 양털 색을 넣는다.
 * 격자에 든 바닐라 양털 16색 중 가장 많은 색 (같으면 먼저 놓인 칸). 다른 모드 양털만 있으면 흰색.
 */
public class HoodRecipe extends ShapedRecipe {
    private static volatile Map<Item, DyeColor> woolColors;

    public HoodRecipe(ShapedRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(RegistryAccess.EMPTY),
                recipe.showNotification());
    }

    private static Map<Item, DyeColor> woolColors() {
        Map<Item, DyeColor> map = woolColors;
        if (map == null) {
            map = new HashMap<>();
            for (DyeColor color : DyeColor.values()) {
                Item wool = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft", color.getName() + "_wool"));
                map.put(wool, color);
            }
            woolColors = map;
        }
        return map;
    }

    @Override
    public ItemStack assemble(CraftingInput container, HolderLookup.Provider access) {
        ItemStack result = super.assemble(container, access);
        Map<Item, DyeColor> colors = woolColors();
        int[] counts = new int[DyeColor.values().length];
        DyeColor best = null;
        for (int i = 0; i < container.size(); i++) {
            DyeColor color = colors.get(container.getItem(i).getItem());
            if (color == null) {
                continue;
            }
            counts[color.getId()]++;
            if (best == null || counts[color.getId()] > counts[best.getId()]) {
                best = color;
            }
        }
        return best == null ? result : HoodItem.withColor(result, best);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.HOOD.get();
    }

    /** 바닐라 모양 레시피 읽기·보내기를 그대로 쓴다. */
    public static class Serializer implements RecipeSerializer<HoodRecipe> {
        private static final MapCodec<HoodRecipe> CODEC =
                ShapedRecipe.Serializer.CODEC.xmap(HoodRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, HoodRecipe> STREAM_CODEC =
                ShapedRecipe.Serializer.STREAM_CODEC.map(HoodRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<HoodRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, HoodRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
