package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.item.UmbrellaItem;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 연동 (선택). JEI는 바닐라 아이템의 모루 수리만 알고 있으므로, 모드 장비의 수리를 바닐라와 같은 모양
 * (75% 닳은 장비 + 재료 → 50%)으로 등록한다. JEI가 @JeiPlugin을 찾아 부를 때만 로드된다.
 */
@mezz.jei.api.JeiPlugin
public class JeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = SolarApocalypsePlus.id("jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        IVanillaRecipeFactory factory = registration.getVanillaRecipeFactory();
        List<IJeiAnvilRecipe> recipes = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            TagKey<Item> repairTag;
            if (item instanceof UmbrellaItem umbrella) {
                repairTag = umbrella.repairTag();
            } else if (new ItemStack(item).is(ModTags.HEAT_RESISTANT_ARMOR)) {
                repairTag = ModTags.REPAIR_HEAT_RESISTANT_ARMOR;
            } else {
                continue;
            }
            List<ItemStack> materials = new ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(repairTag)) {
                materials.add(new ItemStack(holder.value()));
            }
            if (materials.isEmpty() || !new ItemStack(item).isDamageableItem()) {
                continue;
            }
            ItemStack damaged = new ItemStack(item);
            damaged.setDamageValue(damaged.getMaxDamage() * 3 / 4);
            ItemStack repaired = new ItemStack(item);
            repaired.setDamageValue(repaired.getMaxDamage() * 2 / 4);
            recipes.add(factory.createAnvilRecipe(damaged, materials, List.of(repaired),
                    SolarApocalypsePlus.id("anvil_repair/" + entry.getId().getPath())));
        }
        registration.addRecipes(RecipeTypes.ANVIL, recipes);
    }

    /** Tough As Nails 가 있으면 이 모드 수통을 목록에서 숨긴다 (TaN 수통을 쓰게). */
    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        if (ModItems.canteenHidden()) {
            jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK,
                    List.of(new ItemStack(ModItems.CANTEEN.get())));
        }
    }
}
