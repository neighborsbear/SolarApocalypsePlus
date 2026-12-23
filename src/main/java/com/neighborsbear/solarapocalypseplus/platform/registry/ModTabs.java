package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 모드 전용 창작 탭. 모드 아이템을 모두 모은다 (바닐라 탭에도 그대로 남는다, ModBusEvents). */
public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.solarapocalypseplus"))
            .icon(() -> new ItemStack(ModItems.TAB_ICON.get()))
            .displayItems((parameters, output) -> {
                for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
                    Item item = entry.get();
                    if (item == ModItems.TAB_ICON.get() || item == ModItems.BLUE_SUN_ICON.get()
                            || item == ModItems.STRANGE_SUN_ICON.get() || item == ModItems.HEAT_ICON.get()) {
                        continue;
                    }
                    if (item instanceof CanteenItem && ModItems.canteenHidden()) {
                        continue;
                    }
                    if (item instanceof HoodItem hood) {
                        // 두건은 양털 16색 모두 (젖은 두건은 가득 젖은 것)
                        for (DyeColor color : DyeColor.values()) {
                            ItemStack stack = hood.isWet() ? hood.filled() : new ItemStack(hood);
                            output.accept(HoodItem.withColor(stack, color));
                        }
                    } else {
                        output.accept(item);
                        if (item instanceof CanteenItem) {
                            output.accept(CanteenItem.filled(item));
                        }
                        if (item instanceof SolarCellItem) {
                            output.accept(SolarCellItem.full(item));
                        }
                    }
                }
            })
            .build());

    private ModTabs() {
    }
}
