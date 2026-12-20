package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.google.common.collect.Multimap;
import com.neighborsbear.solarapocalypseplus.platform.BeltDrink;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.ExtraSlots;
import com.neighborsbear.solarapocalypseplus.world.HeatGear;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Curios 연동. Curios 가 있을 때만 이 클래스를 불러온다 (ModList 확인 후 init).
 * - 젖은 두건·내열 장비를 Curios 칸에서도 찾게 한다 (효과는 장비 칸과 같다, HeatGear).
 * - Curios 칸에 넣은 내열 장비에도 갑옷 칸과 같은 방어력·방어 강도·밀치기 저항을 붙인다.
 * - 허리띠 칸의 수통을 키로 마시게 한다 (BeltDrink, compat.beltDrink).
 * 어느 칸에 넣을 수 있는지는 데이터 태그 curios:head, curios:clothes_hat 등으로 정한다. 서버 설정 compat.curiosEnabled 로 끈다.
 */
public final class CuriosCompat {
    /** Curios 허리띠 칸 이름 */
    private static final String BELT = "belt";

    private CuriosCompat() {
    }

    public static void init() {
        HeatGear.setExtraSlots((entity, test) -> find(entity, test, null));
        BeltDrink.setBeltSlots((entity, test) -> find(entity, test, BELT));
        MinecraftForge.EVENT_BUS.addListener(CuriosCompat::onAttributes);
    }

    /** slotType 이름의 칸만 찾는다. null 이면 모든 칸. */
    private static List<ExtraSlots.Slot> find(LivingEntity entity, Predicate<ItemStack> test,
                                              @Nullable String slotType) {
        if (!SapConfig.curiosEnabled()) {
            return List.of();
        }
        ICuriosItemHandler handler = CuriosApi.getCuriosInventory(entity).resolve().orElse(null);
        if (handler == null) {
            return List.of();
        }
        List<ExtraSlots.Slot> slots = new ArrayList<>();
        for (SlotResult result : handler.findCurios(test)) {
            String id = result.slotContext().identifier();
            if (slotType != null && !slotType.equals(id)) {
                continue;
            }
            int index = result.slotContext().index();
            ItemStack stack = result.stack();
            slots.add(new ExtraSlots.Slot() {
                @Override
                public ItemStack stack() {
                    return stack;
                }

                @Override
                public void set(ItemStack next) {
                    handler.setEquippedCurio(id, index, next);
                }
            });
        }
        return slots;
    }

    /** Curios 칸의 내열 장비에 갑옷 칸에서 받던 속성을 그대로 붙인다 (Curios 가 정한 UUID 로). */
    private static void onAttributes(CurioAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!SapConfig.curiosEnabled() || !(stack.getItem() instanceof ArmorItem armor)
                || !stack.is(ModTags.HEAT_RESISTANT_ARMOR)) {
            return;
        }
        EquipmentSlot slot = armor.getEquipmentSlot();
        Multimap<Attribute, AttributeModifier> original = stack.getAttributeModifiers(slot);
        for (Map.Entry<Attribute, AttributeModifier> entry : original.entries()) {
            AttributeModifier modifier = entry.getValue();
            event.addModifier(entry.getKey(), new AttributeModifier(event.getUuid(), modifier.getName(),
                    modifier.getAmount(), modifier.getOperation()));
        }
    }
}
