package com.neighborsbear.solarapocalypseplus.world.item;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 내열 갑옷 재질. 네더라이트 이상: 방어·강인함·밀치기 저항은 네더라이트와 같고 내구도는 훨씬 높다 (발화선 위에서 닳으므로).
 * 모루 수리는 HeatArmorItem이 태그 repair/heat_resistant_armor로 판정한다 (기본 내열 금속판).
 * 열기 효과(주변 열기 감소, 풀세트 발화선 면역)는 태그 heat_resistant_armor로 HeatGear가 처리한다.
 * 겉모습 텍스처: textures/models/armor/heat_resistant_layer_1·2.png
 */
public final class HeatArmorMaterial {
    /** 내구도 배율. 1.21부터 재질이 아니라 아이템 속성에 넣는다 (ModItems). */
    public static final int DURABILITY_MULTIPLIER = 600;

    private HeatArmorMaterial() {
    }

    public static ArmorMaterial create() {
        Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.BOOTS, 3);
        defense.put(ArmorItem.Type.LEGGINGS, 6);
        defense.put(ArmorItem.Type.CHESTPLATE, 8);
        defense.put(ArmorItem.Type.HELMET, 3);
        return new ArmorMaterial(defense, 15, SoundEvents.ARMOR_EQUIP_NETHERITE,
                () -> Ingredient.of(ModTags.REPAIR_HEAT_RESISTANT_ARMOR),
                List.of(new ArmorMaterial.Layer(SolarApocalypsePlus.id("heat_resistant"))), 3.0F, 0.1F);
    }
}
