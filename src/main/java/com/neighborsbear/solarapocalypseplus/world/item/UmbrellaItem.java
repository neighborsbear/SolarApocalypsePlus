package com.neighborsbear.solarapocalypseplus.world.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 우산. 효과는 태그(umbrellas, umbrellas/reflective)로 HeatGear가 처리한다.
 * 내구도가 닳아도 손에 다시 드는 동작을 하지 않는다.
 */
public class UmbrellaItem extends Item {
    public UmbrellaItem(Properties properties) {
        super(properties);
    }

    /** Forge: 칸이 바뀌었거나 다른 아이템일 때만 다시 든다 (내구도 변화는 무시). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }
}
