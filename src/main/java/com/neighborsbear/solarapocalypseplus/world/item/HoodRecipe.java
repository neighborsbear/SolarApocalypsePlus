package com.neighborsbear.solarapocalypseplus.world.item;

import com.google.gson.JsonObject;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModRecipes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
        super(recipe.getId(), recipe.getGroup(), recipe.category(), recipe.getWidth(), recipe.getHeight(),
                recipe.getIngredients(), recipe.getResultItem(RegistryAccess.EMPTY), recipe.showNotification());
    }

    private static Map<Item, DyeColor> woolColors() {
        Map<Item, DyeColor> map = woolColors;
        if (map == null) {
            map = new HashMap<>();
            for (DyeColor color : DyeColor.values()) {
                Item wool = BuiltInRegistries.ITEM.get(new ResourceLocation("minecraft", color.getName() + "_wool"));
                map.put(wool, color);
            }
            woolColors = map;
        }
        return map;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess access) {
        ItemStack result = super.assemble(container, access);
        Map<Item, DyeColor> colors = woolColors();
        int[] counts = new int[DyeColor.values().length];
        DyeColor best = null;
        for (int i = 0; i < container.getContainerSize(); i++) {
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
        @Override
        public HoodRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new HoodRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public HoodRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new HoodRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, HoodRecipe recipe) {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
