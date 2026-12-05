package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.DangerTable;
import com.neighborsbear.solarapocalypseplus.core.HeatModel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** 생물의 열기 누적과 더위 상태이상을 처리한다. 서버에서만 호출. */
public final class HeatSystem {
    private static final String HEAT_KEY = "SolarApocalypsePlusHeat";
    private static final int PLAYER_PERIOD = 20; // 1초
    private static final int MOB_PERIOD = 40;    // 2초

    private static volatile HeatModel model = HeatModel.DEFAULT;
    private static volatile DangerTable danger = DangerTable.DEFAULT;
    private static Supplier<MobEffect> heatEffect;

    private HeatSystem() {
    }

    public static void configure(HeatModel newModel, DangerTable newDanger) {
        model = newModel;
        danger = newDanger;
    }

    public static void setHeatEffect(Supplier<MobEffect> effect) {
        heatEffect = effect;
    }

    public static int getHeat(LivingEntity entity) {
        return entity.getPersistentData().getInt(HEAT_KEY);
    }

    private static void setHeat(LivingEntity entity, int heat) {
        entity.getPersistentData().putInt(HEAT_KEY, HeatModel.clamp(heat));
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

        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) {
            setHeat(entity, 0);
            entity.removeEffect(heatEffect.get());
            return;
        }

        boolean active = level.dimension() == Level.OVERWORLD && !ApocalypseData.get(server).isRestored();
        boolean sun = false;
        boolean ambient = false;
        if (active) {
            DangerLine line = danger.get(Apocalypse.current(server).stage());
            BlockPos head = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
            sun = line.sunHeat() && level.isDay() && level.canSeeSky(head) && !level.isRainingAt(head);
            ambient = entity.getY() >= line.ambientMinY();
        }
        boolean inWater = entity.isInWater();

        int heat = model.next(getHeat(entity), sun, ambient, inWater, period / 20);
        setHeat(entity, heat);
        applyEffect(entity, heat, inWater, period);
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
        int heat = HeatModel.clamp(getHeat(entity) - amount);
        setHeat(entity, heat);
        applyEffect(entity, heat, false, PLAYER_PERIOD);
    }

    private static void applyEffect(LivingEntity entity, int heat, boolean inWater, int period) {
        MobEffect effect = heatEffect.get();
        int amplifier = model.amplifierFor(heat);
        if (amplifier < 0 || inWater) {
            entity.removeEffect(effect);
        } else {
            // 다음 계산 때까지 끊기지 않도록 주기보다 조금 길게
            entity.addEffect(new MobEffectInstance(effect, period + 40, amplifier, false, true, true));
        }
    }
}