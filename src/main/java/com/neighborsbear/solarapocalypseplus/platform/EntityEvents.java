package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.EntityHeat;
import com.neighborsbear.solarapocalypseplus.world.HeatGear;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.tags.DamageTypeTags;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class EntityEvents {

    private EntityEvents() {
    }

    /** 내열 장비 4부위(장비 칸 + Curios 칸): 불·용암·마그마 같은 화염 피해(#minecraft:is_fire)를 받지 않는다. 상태이상은 주지 않는다. */
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getSource().is(DamageTypeTags.IS_FIRE)
                && HeatGear.fullHeatArmor(HeatGear.heatArmorPieces(event.getEntity()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        HeatSystem.tick(event.getEntity());
    }

    /** 허리띠 수통 마시기 진행 (42-1) */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            BeltDrink.tick(player);
        }
    }

    /** 비생물 엔티티(떨어진 아이템, 눈덩이)의 열기 */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            EntityHeat.tick(level);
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