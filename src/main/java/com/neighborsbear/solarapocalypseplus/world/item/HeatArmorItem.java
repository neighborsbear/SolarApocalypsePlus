package com.neighborsbear.solarapocalypseplus.world.item;

import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** 내열 갑옷. 모루 수리 재료는 태그 repair/heat_resistant_armor (기본 내열 금속판). */
public class HeatArmorItem extends ArmorItem {
    public HeatArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(ModTags.REPAIR_HEAT_RESISTANT_ARMOR);
    }
}
