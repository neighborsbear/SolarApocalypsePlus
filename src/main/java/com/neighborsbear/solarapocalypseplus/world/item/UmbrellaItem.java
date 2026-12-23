package com.neighborsbear.solarapocalypseplus.world.item;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 우산. 효과는 태그(umbrellas, umbrellas/reflective)로 HeatGear가 처리한다.
 * 내구도가 닳아도 손에 다시 드는 동작을 하지 않는다. 모루 수리 재료는 우산마다 정한 태그.
 */
public class UmbrellaItem extends Item {
    private final TagKey<Item> repairTag;

    public UmbrellaItem(Properties properties, TagKey<Item> repairTag) {
        super(properties);
        this.repairTag = repairTag;
    }

    public TagKey<Item> repairTag() {
        return repairTag;
    }

    /** NeoForge: 칸이 바뀌었거나 다른 아이템일 때만 다시 든다 (내구도 변화는 무시). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(repairTag);
    }
}
