package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 메뉴(GUI) 종류. 열 때 추가 데이터(전지 칸 수)를 보내야 해서 NeoForge의 IMenuTypeExtension을 쓴다. */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<StellarStabilizerMenu>> STELLAR_STABILIZER =
            MENUS.register("stellar_stabilizer", () -> IMenuTypeExtension.create(StellarStabilizerMenu::new));

    private ModMenus() {
    }
}
