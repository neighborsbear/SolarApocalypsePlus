package com.neighborsbear.solarapocalypseplus.world.item;

import com.neighborsbear.solarapocalypseplus.platform.client.UmbrellaArmPose;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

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

    /** Forge: 칸이 바뀌었거나 다른 아이템일 때만 다시 든다 (내구도 변화는 무시). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    /** Forge: 클라이언트에서만 불린다. 우산을 든 팔은 걸을 때 약하게 흔들린다. */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(UmbrellaArmPose.INSTANCE);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(repairTag);
    }
}
