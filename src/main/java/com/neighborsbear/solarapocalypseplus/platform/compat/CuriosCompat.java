package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.neighborsbear.solarapocalypseplus.platform.BeltDrink;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.ExtraSlots;
import com.neighborsbear.solarapocalypseplus.world.HeatGear;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;

import java.util.ArrayList;
import java.util.List;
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

    /** 접속한 플레이어의 속성에 반영한 compat.curiosEnabled (서버 스레드 전용) */
    private static boolean applied = true;

    private CuriosCompat() {
    }

    public static void init() {
        HeatGear.setExtraSlots((entity, test) -> find(entity, test, null));
        BeltDrink.setBeltSlots((entity, test) -> find(entity, test, BELT));
        NeoForge.EVENT_BUS.addListener(CuriosCompat::onAttributes);
        NeoForge.EVENT_BUS.addListener(CuriosCompat::onServerTick);
    }

    /** slotType 이름의 칸만 찾는다. null 이면 모든 칸. */
    private static List<ExtraSlots.Slot> find(LivingEntity entity, Predicate<ItemStack> test,
                                              @Nullable String slotType) {
        if (!SapConfig.curiosEnabled()) {
            return List.of();
        }
        ICuriosItemHandler handler = CuriosApi.getCuriosInventory(entity).orElse(null);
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

    /** Curios 칸의 내열 장비에 갑옷 칸에서 받던 속성을 그대로 붙인다 (Curios 가 칸마다 정한 id 로). */
    private static void onAttributes(CurioAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!SapConfig.curiosEnabled() || !(stack.getItem() instanceof ArmorItem armor)
                || !stack.is(ModTags.HEAT_RESISTANT_ARMOR)) {
            return;
        }
        stack.forEachModifier(armor.getEquipmentSlot(), (attribute, modifier) -> event.addModifier(attribute,
                new AttributeModifier(event.getId(), modifier.amount(), modifier.operation())));
    }

    /** Curios 는 칸의 물건이 바뀔 때만 속성을 다시 붙이므로, 설정을 켜고 끄면 여기서 바로 붙이거나 뗀다. */
    private static void onServerTick(ServerTickEvent.Post event) {
        boolean enabled = SapConfig.curiosEnabled();
        if (enabled == applied) {
            return;
        }
        applied = enabled;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            CuriosApi.getCuriosInventory(player).ifPresent(handler -> {
                for (SlotResult result : handler.findCurios(stack -> stack.getItem() instanceof ArmorItem
                        && stack.is(ModTags.HEAT_RESISTANT_ARMOR))) {
                    Multimap<Holder<Attribute>, AttributeModifier> modifiers = HashMultimap.create();
                    ItemStack stack = result.stack();
                    stack.forEachModifier(((ArmorItem) stack.getItem()).getEquipmentSlot(), (attribute, modifier) ->
                            modifiers.put(attribute, new AttributeModifier(CuriosApi.getSlotId(result.slotContext()),
                                    modifier.amount(), modifier.operation())));
                    if (enabled) {
                        player.getAttributes().addTransientAttributeModifiers(modifiers);
                    } else {
                        player.getAttributes().removeAttributeModifiers(modifiers);
                    }
                }
            });
        }
    }
}
