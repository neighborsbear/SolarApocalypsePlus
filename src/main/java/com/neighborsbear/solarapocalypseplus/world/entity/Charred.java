package com.neighborsbear.solarapocalypseplus.world.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 차드: 더위와 불 속에서 죽은 좀비가 되살아난 변종. 허스크와 같은 방식으로 Zombie 를 상속한다. */
public class Charred extends Zombie {

    public Charred(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    /** 햇빛에 타지 않는다 (허스크와 같음). */
    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    /** 물에 오래 있어도 드라운드로 변하지 않는다. */
    @Override
    protected boolean convertsInWater() {
        return false;
    }

    /** 때리면 대상에게 불을 붙인다. 난이도가 높을수록 오래 탄다. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            float difficulty = level().getCurrentDifficultyAt(blockPosition()).getEffectiveDifficulty();
            living.setSecondsOnFire(2 * Math.max(1, (int) difficulty));
        }
        return hit;
    }

    /** 충전된 크리퍼에 죽어도 머리를 떨어뜨리지 않는다 (허스크와 같음). */
    @Override
    protected ItemStack getSkull() {
        return ItemStack.EMPTY;
    }
}