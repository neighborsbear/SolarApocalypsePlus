package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.DangerTable;
import com.neighborsbear.solarapocalypseplus.core.HeatModel;
import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** 생물의 열기, 더위 상태이상, 열사병 피해, 발화를 처리한다. 서버에서만 호출. */
public final class HeatSystem {
    private static final String HEAT_KEY = "SolarApocalypsePlusHeat";
    private static final int PLAYER_PERIOD = 20; // 1초
    private static final int MOB_PERIOD = 40;    // 2초
    private static final ResourceKey<DamageType> HEAT_STROKE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SolarApocalypsePlus.id("heat_stroke"));

    private static volatile HeatModel model = HeatModel.DEFAULT;
    private static volatile DangerTable danger = DangerTable.DEFAULT;
    private static Supplier<MobEffect> heatEffect;

    private HeatSystem() {
    }

    public static void configure(HeatModel newModel, DangerTable newDanger) {
        model = newModel;
        danger = newDanger;
    }

    public static DangerTable danger() {
        return danger;
    }

    public static void setHeatEffect(Supplier<MobEffect> effect) {
        heatEffect = effect;
    }

    public static boolean hasHeatEffect(LivingEntity entity) {
        return entity.hasEffect(heatEffect.get());
    }

    /** 표시용 열기 (반올림한 정수). */
    public static int getHeat(LivingEntity entity) {
        return (int) Math.round(getHeatValue(entity));
    }

    private static double getHeatValue(LivingEntity entity) {
        return entity.getPersistentData().getFloat(HEAT_KEY);
    }

    private static void setHeat(LivingEntity entity, double heat) {
        entity.getPersistentData().putFloat(HEAT_KEY, (float) HeatModel.clamp(heat));
    }

    /** 매 틱 호출되지만, 엔티티별로 주기에 맞는 틱에만 실제로 계산한다. */
    public static void tick(LivingEntity entity) {
        Level level = entity.level();
        if (level.isClientSide()) {
            return;
        }
        int period = entity instanceof Player ? PLAYER_PERIOD : MOB_PERIOD;
        if ((level.getGameTime() + entity.getId()) % period != 0) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }

        boolean exempt = entity.getType().is(ModTags.HEAT_IMMUNE)
                || (entity instanceof Player player && (player.isCreative() || player.isSpectator()));
        if (exempt) {
            setHeat(entity, 0);
            entity.removeEffect(heatEffect.get());
            return;
        }

        int seconds = period / 20;
        BlockPos head = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
        boolean inWater = entity.isInWater();
        boolean inRain = level.isRainingAt(head);

        double sunRate = 0;
        double ambientRate = 0;
        boolean fire = false;

        boolean active = level.dimension() == Level.OVERWORLD && !ApocalypseData.get(server).isRestored();
        if (active) {
            ProgressState state = Apocalypse.current(server);
            DangerLine line = danger.get(state.stage());
            boolean exposedToSun = level.isDay() && level.canSeeSky(head) && !inRain;

            if (exposedToSun) {
                sunRate = danger.sunRate(state, model.interpolate());
            }
            if (entity.getY() >= line.ambientMinY()) {
                ambientRate = danger.ambientRate(state, model.interpolate());
            }
            fire = (line.fireSky() && exposedToSun) || entity.getY() >= line.fireMinY();
        }

        double heat = model.next(getHeatValue(entity), sunRate, ambientRate, inWater, inRain, seconds);
        setHeat(entity, heat);
        int amplifier = applyEffect(entity, heat, inWater, period);

        // 발화: 물·비·거품 속이거나 불 면역이면 붙지 않는다. 화염 저항은 바닐라가 피해를 막는다.
        if (fire && !entity.isInWaterRainOrBubble() && !entity.fireImmune()) {
            entity.setSecondsOnFire(seconds + 2);
        }

        // 열사병: 더위 Ⅳ 에서만 피해 (물속이면 상태이상이 없으므로 해당 없음)
        if (amplifier >= HeatModel.STROKE_AMPLIFIER && model.strokeDamage() > 0) {
            entity.hurt(heatStroke(level), (float) (model.strokeDamage() * seconds));
        }
    }

    /** 마신 아이템의 태그에 따라 열기를 낮춘다. */
    public static void onConsumed(LivingEntity entity, ItemStack stack) {
        int amount;
        if (stack.is(ModTags.DRINKS_LARGE)) {
            amount = model.drinkLarge();
        } else if (stack.is(ModTags.DRINKS_MEDIUM)) {
            amount = model.drinkMedium();
        } else if (stack.is(ModTags.DRINKS_SMALL)) {
            amount = model.drinkSmall();
        } else {
            return;
        }
        double heat = HeatModel.clamp(getHeatValue(entity) - amount);
        setHeat(entity, heat);
        applyEffect(entity, heat, false, PLAYER_PERIOD);
    }

    /** 상태이상을 걸거나 지우고, 적용된 증폭값을 돌려준다 (없으면 -1). */
    private static int applyEffect(LivingEntity entity, double heat, boolean inWater, int period) {
        MobEffect effect = heatEffect.get();
        int amplifier = inWater ? -1 : model.amplifierFor(heat);
        if (amplifier < 0) {
            entity.removeEffect(effect);
        } else {
            // 다음 계산 때까지 끊기지 않도록 주기보다 조금 길게
            entity.addEffect(new MobEffectInstance(effect, period + 40, amplifier, false, true, true));
        }
        return amplifier;
    }

    private static DamageSource heatStroke(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(HEAT_STROKE));
    }
}