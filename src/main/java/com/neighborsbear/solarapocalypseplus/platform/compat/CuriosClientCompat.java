package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.platform.client.curios.CanteenCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.client.curios.HeatArmorCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.client.curios.HoodCurioRenderer;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

/** Curios 칸 장비를 화면에 그리는 렌더러 등록. 클라이언트에서 Curios 가 있을 때만 불러온다. */
public final class CuriosClientCompat {
    /** Tough As Nails 수통 재질과 종류 (아이템 이름 = toughasnails:{재질}_{종류}_canteen, 빈 것은 empty_{재질}_canteen) */
    private static final String[] TAN_MATERIALS = {"leather", "copper", "iron", "gold", "diamond", "netherite"};
    private static final String[] TAN_CONTENTS = {"water", "dirty_water", "purified_water"};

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
        // TaN 수통도 허리띠 칸(태그 curios:belt)에 넣으면 이 모드 수통처럼 허리에 보인다
        if (ModList.get().isLoaded("toughasnails")) {
            for (String material : TAN_MATERIALS) {
                registerTan("empty_" + material + "_canteen", canteen);
                for (String content : TAN_CONTENTS) {
                    registerTan(material + "_" + content + "_canteen", canteen);
                }
            }
        }
    }

    private static void registerTan(String name, CanteenCurioRenderer renderer) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("toughasnails", name));
        if (item != null && item != Items.AIR) {
            CuriosRendererRegistry.register(item, () -> renderer);
        }
    }
}
