package com.neighborsbear.solarapocalypseplus.world;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Predicate;

/**
 * 장비 칸 밖의 착용 칸 (Curios 등). world/ 가 다른 모드를 직접 모르도록 platform 쪽이 구현을 넣어 준다.
 * 기본값 NONE 은 아무 칸도 없다.
 */
public interface ExtraSlots {
    ExtraSlots NONE = (entity, test) -> List.of();

    /** test 에 맞는 아이템이 든 칸들. */
    List<Slot> find(LivingEntity entity, Predicate<ItemStack> test);

    /** 착용 칸 하나: 지금 아이템과, 다른 아이템으로 바꿔 넣기. */
    interface Slot {
        ItemStack stack();

        void set(ItemStack stack);
    }
}
