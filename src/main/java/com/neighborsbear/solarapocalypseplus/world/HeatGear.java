package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 생존 장비가 열기 계산에 주는 효과. 장비는 태그로 찾는다 (다른 모드 장비 호환).
 * 설정값은 platform 쪽에서 configure()로 넣어 준다.
 */
public final class HeatGear {
    /** 천 우산이 햇빛 아래에서 닳기 시작하는 단계 */
    private static volatile Stage clothWearStart = Stage.STAGE_3;
    /** 천 우산이 햇빛 아래에서 1초에 닳는 내구도 */
    private static volatile int clothWearPerSecond = 1;
    /** 반사 우산이 발화선 위에서 1초에 닳는 내구도 */
    private static volatile int reflectiveWearPerSecond = 1;
    /** 반사 우산을 들었을 때 주변 열기 배율 */
    private static volatile double reflectiveAmbientFactor = 0.75;
    /** 젖은 두건을 썼을 때 햇빛 열기 배율 */
    private static volatile double wetHoodSunFactor = 0.7;
    /** 젖은 두건을 썼을 때 주변 열기 배율 */
    private static volatile double wetHoodAmbientFactor = 0.5;

    private HeatGear() {
    }

    public static void configure(Stage newClothWearStart, int newClothWear, int newReflectiveWear,
                                 double newReflectiveAmbientFactor) {
        clothWearStart = newClothWearStart;
        clothWearPerSecond = newClothWear;
        reflectiveWearPerSecond = newReflectiveWear;
        reflectiveAmbientFactor = newReflectiveAmbientFactor;
    }

    public static void configureHood(double newSunFactor, double newAmbientFactor) {
        wetHoodSunFactor = newSunFactor;
        wetHoodAmbientFactor = newAmbientFactor;
    }

    public static double wetHoodSunFactor() {
        return wetHoodSunFactor;
    }

    public static double wetHoodAmbientFactor() {
        return wetHoodAmbientFactor;
    }

    /**
     * 머리에 쓴 두건을 처리하고, 젖은 두건(태그 wet_hoods)을 쓰고 있는지 돌려준다.
     * 이 모드의 두건은 물·비 속이면 가득 젖고, 아니면 seconds 초만큼 마른다. 태그만 있는 다른 아이템은 마르지 않는다.
     */
    public static boolean tickHood(LivingEntity entity, boolean inWater, boolean inRain, int seconds) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof HoodItem hood) {
            ItemStack next;
            if (inWater || inRain) {
                next = HoodItem.isFullyWet(head) ? head : HoodItem.wetted(head);
            } else {
                next = hood.isWet() ? HoodItem.dry(head, seconds) : head;
            }
            if (next != head) {
                entity.setItemSlot(EquipmentSlot.HEAD, next);
                head = next;
            }
        }
        boolean wet = head.is(ModTags.WET_HOODS);
        if (wet && entity instanceof ServerPlayer player) {
            SapAdvancements.award(player, SapAdvancements.WET_HOOD);
        }
        return wet;
    }

    /** 손에 든 우산. 반사 우산을 먼저 본다 (오른손 → 왼손). 없으면 null. */
    @Nullable
    public static Umbrella umbrella(LivingEntity entity) {
        Umbrella reflective = find(entity, true);
        return reflective != null ? reflective : find(entity, false);
    }

    @Nullable
    private static Umbrella find(LivingEntity entity, boolean reflectiveOnly) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = entity.getItemInHand(hand);
            if (stack.is(ModTags.REFLECTIVE_UMBRELLAS)) {
                return new Umbrella(hand, stack, true);
            }
            if (!reflectiveOnly && stack.is(ModTags.UMBRELLAS)) {
                return new Umbrella(hand, stack, false);
            }
        }
        return null;
    }

    public static double reflectiveAmbientFactor() {
        return reflectiveAmbientFactor;
    }

    /**
     * 우산 내구도를 닳게 한다. 천 우산: 설정한 단계부터 햇빛에 드러나 있을 때. 반사 우산: 발화선 위에 있을 때.
     * 내구도가 없는 (다른 모드) 우산은 닳지 않는다.
     */
    public static void wear(LivingEntity entity, Umbrella umbrella, Stage stage,
                            boolean exposedToSun, boolean aboveFireLine, int seconds) {
        int amount;
        if (umbrella.reflective()) {
            amount = aboveFireLine ? reflectiveWearPerSecond * seconds : 0;
        } else {
            amount = exposedToSun && stage.ordinal() >= clothWearStart.ordinal() ? clothWearPerSecond * seconds : 0;
        }
        if (amount > 0 && umbrella.stack().isDamageableItem()) {
            umbrella.stack().hurtAndBreak(amount, entity, e -> e.broadcastBreakEvent(umbrella.hand()));
        }
    }

    /** 손에 든 우산 하나. */
    public record Umbrella(InteractionHand hand, ItemStack stack, boolean reflective) {
    }
}
