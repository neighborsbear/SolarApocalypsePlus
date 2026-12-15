package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.platform.client.curios.CanteenCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.client.curios.HeatArmorCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.client.curios.HoodCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

/** Curios 칸 장비를 화면에 그리는 렌더러 등록. 클라이언트에서 Curios 가 있을 때만 불러온다. */
public final class CuriosClientCompat {
    private CuriosClientCompat() {
    }

    public static void init() {
        HeatArmorCurioRenderer armor = new HeatArmorCurioRenderer();
        CuriosRendererRegistry.register(ModItems.HEAT_RESISTANT_HELMET.get(), () -> armor);
        CuriosRendererRegistry.register(ModItems.HEAT_RESISTANT_CHESTPLATE.get(), () -> armor);
        CuriosRendererRegistry.register(ModItems.HEAT_RESISTANT_LEGGINGS.get(), () -> armor);
        CuriosRendererRegistry.register(ModItems.HEAT_RESISTANT_BOOTS.get(), () -> armor);
        HoodCurioRenderer hood = new HoodCurioRenderer();
        CuriosRendererRegistry.register(ModItems.HOOD.get(), () -> hood);
        CuriosRendererRegistry.register(ModItems.WET_HOOD.get(), () -> hood);
        CanteenCurioRenderer canteen = new CanteenCurioRenderer();
        CuriosRendererRegistry.register(ModItems.CANTEEN.get(), () -> canteen);
    }
}
