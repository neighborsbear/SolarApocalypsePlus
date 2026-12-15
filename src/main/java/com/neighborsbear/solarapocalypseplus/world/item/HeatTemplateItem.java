package com.neighborsbear.solarapocalypseplus.world.item;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.SmithingTemplateItem;

import java.util.List;

/**
 * 내열 강화 형판. 바닐라 SmithingTemplateItem은 속성을 받지 않아 내화성을 줄 수 없으므로,
 * 불·용암에 타지 않게 내화 판정을 덮어쓴다.
 */
public class HeatTemplateItem extends SmithingTemplateItem {
    public HeatTemplateItem(Component appliesTo, Component ingredients, Component upgradeDescription,
                            Component baseSlotDescription, Component additionsSlotDescription,
                            List<ResourceLocation> baseSlotEmptyIcons, List<ResourceLocation> additionalSlotEmptyIcons) {
        super(appliesTo, ingredients, upgradeDescription, baseSlotDescription, additionsSlotDescription,
                baseSlotEmptyIcons, additionalSlotEmptyIcons);
    }

    @Override
    public boolean isFireResistant() {
        return true;
    }

    @Override
    public boolean canBeHurtBy(DamageSource source) {
        return !source.is(DamageTypeTags.IS_FIRE);
    }
}
