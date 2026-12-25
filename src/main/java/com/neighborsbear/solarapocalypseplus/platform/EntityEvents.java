package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.EntityHeat;
import com.neighborsbear.solarapocalypseplus.world.HeatGear;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.tags.DamageTypeTags;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import com.neighborsbear.solarapocalypseplus.world.blocks.InstantFall;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class EntityEvents {

    private EntityEvents() {
    }

    /** 내열 장비 4부위(장비 칸 + Curios 칸): 불·용암·마그마 같은 화염 피해(#minecraft:is_fire)를 받지 않는다. 상태이상은 주지 않는다. */
    @SubscribeEvent
    public static void onLivingAttack(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FIRE)
                && HeatGear.fullHeatArmor(HeatGear.heatArmorPieces(event.getEntity()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof LivingEntity entity) {
            HeatSystem.tick(entity);
        }
    }

    /** 허리띠 수통 마시기 진행 (42-1) */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BeltDrink.tick(player);
        }
    }

    /** 비생물 엔티티(떨어진 아이템, 눈덩이)의 열기 */
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            EntityHeat.tick(level);
        }
    }

    /** 엔티티가 움직이지 않는 청크(시야 맨 바깥)에서 새로 떨어지는 블록은 엔티티 없이 바로 바닥에 놓는다 */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof FallingBlockEntity falling
                && event.getLevel() instanceof ServerLevel level && InstantFall.handle(level, falling)) {
            event.setCanceled(true);
        }
    }

    /** 도전과제 "다 탔다": 위험 구역에서 불이 붙은 떨어진 아이템이 타서 사라짐 */
    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item && EntityHeat.burnedAway(item)) {
            SapAdvancements.onItemBurned(item);
        }
    }

    /** 위험 구역에서 불붙은 투사체가 불에 타는 블록에 박히면 불을 놓는다 */
    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        EntityHeat.onProjectileHit(event.getProjectile(), event.getRayTraceResult());
    }

    @SubscribeEvent
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!event.getEntity().level().isClientSide()) {
            HeatSystem.onConsumed(event.getEntity(), event.getItem());
        }
    }
}