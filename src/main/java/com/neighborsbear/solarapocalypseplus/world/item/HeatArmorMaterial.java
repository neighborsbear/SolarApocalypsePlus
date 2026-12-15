package com.neighborsbear.solarapocalypseplus.world.item;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.function.Supplier;

/**
 * 내열 갑옷 재질. 네더라이트 이상: 방어·강인함·밀치기 저항은 네더라이트와 같고 내구도는 훨씬 높다 (발화선 위에서 닳으므로).
 * 모루 수리는 HeatArmorItem이 태그 repair/heat_resistant_armor로 판정한다 (기본 내열 금속판).
 * 열기 효과(주변 열기 감소, 풀세트 발화선 면역)는 태그 heat_resistant_armor로 HeatGear가 처리한다.
 * 겉모습 텍스처: textures/models/armor/heat_resistant_layer_1·2.png
 */
public enum HeatArmorMaterial implements ArmorMaterial {
    HEAT_RESISTANT("heat_resistant", 600, new int[]{3, 6, 8, 3}, 15, 3.0F, 0.1F,
            () -> Ingredient.of(ModTags.REPAIR_HEAT_RESISTANT_ARMOR));

    /** 바닐라 ArmorMaterials와 같은 부위별 기본 내구도 (부츠, 레깅스, 흉갑, 투구) */
    private static final int[] BASE_DURABILITY = {13, 15, 16, 11};

    private final String name;
    private final int durabilityMultiplier;
    /** 부위별 방어 (부츠, 레깅스, 흉갑, 투구) */
    private final int[] defense;
    private final int enchantmentValue;
    private final float toughness;
    private final float knockbackResistance;
    private final Supplier<Ingredient> repair;

    HeatArmorMaterial(String name, int durabilityMultiplier, int[] defense, int enchantmentValue,
                      float toughness, float knockbackResistance, Supplier<Ingredient> repair) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.defense = defense;
        this.enchantmentValue = enchantmentValue;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
        this.repair = repair;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return BASE_DURABILITY[type.getSlot().getIndex()] * durabilityMultiplier;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return defense[type.getSlot().getIndex()];
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return repair.get();
    }

    /** "모드id:이름": Forge가 모드 네임스페이스에서 겉모습 텍스처를 찾는다. */
    @Override
    public String getName() {
        return SolarApocalypsePlus.MODID + ":" + name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
