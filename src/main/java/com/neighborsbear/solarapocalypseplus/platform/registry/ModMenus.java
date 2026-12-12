package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 메뉴(GUI) 종류. 열 때 추가 데이터(전지 칸 수)를 보내야 해서 Forge의 IForgeMenuType을 쓴다. */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, SolarApocalypsePlus.MODID);

    public static final RegistryObject<MenuType<StellarStabilizerMenu>> STELLAR_STABILIZER =
            MENUS.register("stellar_stabilizer", () -> IForgeMenuType.create(StellarStabilizerMenu::new));

    private ModMenus() {
    }
}
