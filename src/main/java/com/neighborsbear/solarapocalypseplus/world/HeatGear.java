package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.item.HoodItem;
import net.minecraft.world.InteractionHand;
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
    /** 반사 우산이 햇빛에 드러난 채 발화선 위에 있을 때 1초에 닳는 내구도 */
    private static volatile int reflectiveWearPerSecond = 1;
    /** 반사 우산을 들었을 때 주변 열기 배율 */
    private static volatile double reflectiveAmbientFactor = 0.75;
    /** 젖은 두건을 썼을 때 햇빛 열기 배율 */
    private static volatile double wetHoodSunFactor = 0.7;
    /** 젖은 두건을 썼을 때 주변 열기 배율 */
    private static volatile double wetHoodAmbientFactor = 0.5;
    /** 내열 장비 한 부위가 줄이는 주변 열기 비율 */
    private static volatile double armorAmbientPerPiece = 0.2;
    /** 장비를 모두 합친 주변 열기 감소율 상한 */
    private static volatile double maxAmbientReduction = 0.7;
    /** 내열 장비가 발화선 위에서 1초에 닳는 내구도 (부위마다) */
    private static volatile int armorWearPerSecond = 1;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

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

    public static void configureArmor(double newAmbientPerPiece, double newMaxAmbientReduction, int newWear) {
        armorAmbientPerPiece = newAmbientPerPiece;
        maxAmbientReduction = newMaxAmbientReduction;
        armorWearPerSecond = newWear;
    }

    /** 입고 있는 내열 장비(태그 heat_resistant_armor) 부위 수. 0~4. */
    public static int heatArmorPieces(LivingEntity entity) {
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (entity.getItemBySlot(slot).is(ModTags.HEAT_RESISTANT_ARMOR)) {
                pieces++;
            }
        }
        return pieces;
    }

    /** 내열 장비 부위 수에 따른 주변 열기 배율. 4부위 기본 0.2. */
    public static double armorAmbientFactor(int pieces) {
        return Math.max(0, 1 - armorAmbientPerPiece * pieces);
    }

    /** 장비 배율을 모두 곱한 주변 열기 배율이 감소율 상한(기본 70%)을 넘지 않게 자른다. */
    public static double limitAmbientFactor(double factor) {
        return Math.max(factor, 1 - maxAmbientReduction);
    }

    /** 내열 장비를 4부위 다 입었는지 */
    public static boolean fullHeatArmor(int pieces) {
        return pieces >= ARMOR_SLOTS.length;
    }

    /** 발화선 위에서 입은 내열 장비를 부위마다 닳게 한다. 내구도가 없는 (다른 모드) 장비는 닳지 않는다. */
    public static void wearArmor(LivingEntity entity, int seconds) {
        int amount = armorWearPerSecond * seconds;
        if (amount <= 0) {
            return;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.is(ModTags.HEAT_RESISTANT_ARMOR) && stack.isDamageableItem()) {
                stack.hurtAndBreak(amount, entity, e -> e.broadcastBreakEvent(slot));
            }
        }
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
        return head.is(ModTags.WET_HOODS);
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
     * 우산 내구도를 닳게 한다. 천 우산: 설정한 단계부터 햇빛에 드러나 있을 때. 반사 우산: 햇빛에 드러난 채 발화선 위에 있을 때.
     * 그늘에서는 둘 다 닳지 않는다.
     * 내구도가 없는 (다른 모드) 우산은 닳지 않는다.
     */
    public static void wear(LivingEntity entity, Umbrella umbrella, Stage stage,
                            boolean exposedToSun, boolean aboveFireLine, int seconds) {
        int amount;
        if (umbrella.reflective()) {
            amount = exposedToSun && aboveFireLine ? reflectiveWearPerSecond * seconds : 0;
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
