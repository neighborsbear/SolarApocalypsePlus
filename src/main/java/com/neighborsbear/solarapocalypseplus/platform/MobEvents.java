package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.world.CharredRules;
import com.neighborsbear.solarapocalypseplus.world.entity.Charred;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class MobEvents {

    private MobEvents() {
    }

    /** 더위 Ⅳ 상태에서 불에 타 죽은 일반 좀비는, 죽는 대신 차드로 변한다. */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Zombie zombie) || zombie.getType() != EntityType.ZOMBIE) {
            return;
        }
        if (!(zombie.level() instanceof ServerLevel level) || !CharredRules.shouldConvert(zombie, event.getSource())) {
            return;
        }
        event.setCanceled(true);
        // 바닐라 좀비 → 드라운드 변환과 같은 방식. 장비, 아기 여부, 이름표를 유지한다.
        Charred charred = zombie.convertTo(ModEntities.CHARRED.get(), true);
        if (charred != null) {
            level.sendParticles(ParticleTypes.FLAME, charred.getX(), charred.getY() + 1.0, charred.getZ(),
                    30, 0.3, 0.6, 0.3, 0.02);
        }
    }

    /** 후반 단계에서 오버월드의 좀비 자연 스폰을 확률적으로 차드로 바꾼다. */
    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        if (mob.getType() != EntityType.ZOMBIE || event.getSpawnType() != MobSpawnType.NATURAL) {
            return;
        }
        ServerLevel level = event.getLevel().getLevel();
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        double chance = CharredRules.spawnChance(level.getServer());
        if (chance <= 0 || level.getRandom().nextDouble() >= chance) {
            return;
        }
        Charred charred = ModEntities.CHARRED.get().create(level);
        if (charred == null) {
            return;
        }
        charred.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getXRot());
        charred.finalizeSpawn(event.getLevel(), event.getDifficulty(), MobSpawnType.NATURAL, null, null);
        event.getLevel().addFreshEntityWithPassengers(charred);
        event.setSpawnCancelled(true);
    }
}