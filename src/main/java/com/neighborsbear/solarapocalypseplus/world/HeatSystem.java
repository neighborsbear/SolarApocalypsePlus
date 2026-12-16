package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.DangerTable;
import com.neighborsbear.solarapocalypseplus.core.DoomMode;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.core.HeatModel;
import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** 생물의 열기, 더위 상태이상, 열사병 피해, 발화를 처리한다. 서버에서만 호출. */
public final class HeatSystem {
    private static final String HEAT_KEY = "SolarApocalypsePlusHeat";
    private static final int PLAYER_PERIOD = 20; // 1초
    private static final int MOB_PERIOD = 40;    // 2초
    /** 열사병이 없는 단계의 최대 증폭값 (더위 Ⅲ) */
    private static final int NO_STROKE_MAX = HeatModel.STROKE_AMPLIFIER - 1;
    private static final ResourceKey<DamageType> HEAT_STROKE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SolarApocalypsePlus.id("heat_stroke"));
    /** 종말 END 의 지속 피해 (방어구·효과·저항·마법 부여 무시) */
    private static final ResourceKey<DamageType> DOOM_END =
            ResourceKey.create(Registries.DAMAGE_TYPE, SolarApocalypsePlus.id("doom_end"));

    private static volatile HeatModel model = HeatModel.DEFAULT;
    private static volatile DangerTable danger = DangerTable.DEFAULT;
    private static Supplier<MobEffect> heatEffect;
    private static volatile DoomMode doomMode = DoomMode.SURVIVE;
    /** END 의 초당 피해 */
    private static volatile double endDamage = 2.0;
    /** 삼켜진 행성(DimensionLock)에 있는 생물이 받는 초당 피해 */
    private static volatile double engulfedDamage = 4.0;
    /** 플레이어 체온을 다른 모드(TaN)가 맡는가. 맡으면 플레이어 열사병 피해에 playerStrokeFactor 를 곱한다 (상태이상은 그대로). */
    private static volatile boolean playersExternal = false;
    private static volatile double playerStrokeFactor = 0.0;
    private static volatile ExternalTemperature externalTemperature = ExternalTemperature.NONE;
    /** 다른 모드(TaN) 목마름 방식일 때 플레이어별 {더위 증폭값, 쌓인 초} */
    private static final Map<Player, int[]> THIRST_HEAT = Collections.synchronizedMap(new WeakHashMap<>());

    private HeatSystem() {
    }

    public static void configure(HeatModel newModel, DangerTable newDanger) {
        model = newModel;
        danger = newDanger;
    }

    public static void configureDoom(DoomMode mode, double damagePerSecond) {
        doomMode = mode;
        endDamage = damagePerSecond;
    }

    /** 오버월드 밖에서 열기가 있는 차원과 그 배율 (Ad Astra 달 등). 0 이하는 넣지 않는다. */
    private static volatile java.util.Map<net.minecraft.resources.ResourceLocation, Double> dimensionHeat = java.util.Map.of();

    public static void configureDimensions(java.util.Map<net.minecraft.resources.ResourceLocation, Double> multipliers) {
        java.util.Map<net.minecraft.resources.ResourceLocation, Double> map = new java.util.HashMap<>();
        multipliers.forEach((id, value) -> {
            if (value > 0) {
                map.put(id, value);
            }
        });
        dimensionHeat = java.util.Map.copyOf(map);
    }

    /** 이 차원의 열기 배율: 오버월드 1, 설정한 다른 차원(달 등)은 그 값, 그 밖은 0 (열기 없음). */
    public static double dimensionMultiplier(Level level) {
        if (level.dimension() == Level.OVERWORLD) {
            return 1.0;
        }
        return dimensionHeat.getOrDefault(level.dimension().location(), 0.0);
    }

    public static void configureEngulfed(double damagePerSecond) {
        engulfedDamage = damagePerSecond;
    }

    /** 종말 방식이 END 이고 지금 종말 단계인가 (복원되면 아님). 오버월드의 생물이 모두 타 죽는다. */
    /** 플레이어 체온을 다른 모드가 맡는지와, 그때 이 모드의 열사병 피해 배율. */
    public static void configureExternalTemperature(boolean external, double strokeFactor) {
        playersExternal = external;
        playerStrokeFactor = strokeFactor;
    }

    /** 플레이어 체온을 맡는 다른 모드와의 연결점 (platform 쪽이 넣어 준다). */
    public static void setExternalTemperature(ExternalTemperature temperature) {
        externalTemperature = temperature;
    }

    public static boolean endActive(MinecraftServer server) {
        return doomMode == DoomMode.END && !ApocalypseData.get(server).isRestored()
                && Apocalypse.current(server).stage() == Stage.DOOM;
    }

    public static DangerTable danger() {
        return danger;
    }

    public static DoomMode doomMode() {
        return doomMode;
    }

    public static void setHeatEffect(Supplier<MobEffect> effect) {
        heatEffect = effect;
    }

    /** 현재 더위 상태이상 증폭값 (0 = Ⅰ … 3 = Ⅳ). 없으면 -1. */
    public static int heatAmplifier(LivingEntity entity) {
        MobEffectInstance instance = entity.getEffect(heatEffect.get());
        return instance == null ? -1 : instance.getAmplifier();
    }

    /** 열사병 피해를 받지 않는가: 언데드이거나 no_heat_stroke 태그. (1.21 포팅 시 #minecraft:undead 태그로 교체) */
    public static boolean isStrokeImmune(LivingEntity entity) {
        return entity.getMobType() == MobType.UNDEAD || entity.getType().is(ModTags.NO_HEAT_STROKE);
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
        if ((level.getGameTime() + entity.getId()) % MeteorHeat.PERIOD == 0) {
            MeteorHeat.tick(entity);
        }
        int period = entity instanceof Player ? PLAYER_PERIOD : MOB_PERIOD;
        if ((level.getGameTime() + entity.getId()) % period != 0) {
            return;
        }
        // 갑옷 거치대처럼 heat/burns 태그인 것은 비생물 엔티티 규칙(EntityHeat)으로만 탄다
        if (entity.getType().is(ModTags.HEAT_BURNS)) {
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
        // 삼켜진 행성: 무엇을 해도(물속·장비·상태이상 무시) 불타며 지속 피해로 죽는다
        if (DimensionLock.isEngulfed(server, level.dimension())) {
            int seconds = period / 20;
            entity.setSecondsOnFire(seconds + 2);
            if (engulfedDamage > 0) {
                entity.hurt(damage(level, DOOM_END), (float) (engulfedDamage * seconds));
            }
            return;
        }

        int seconds = period / 20;
        BlockPos head = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
        boolean inWater = entity.isInWater();
        boolean inRain = level.isRainingAt(head);

        // 두건은 열기가 없는 곳에서도 마르고 젖는다
        boolean wetHood = HeatGear.tickHood(entity, inWater, inRain, seconds);
        double sunRate = 0;
        double ambientRate = 0;
        boolean fire = false;
        boolean strokeAllowed = false;
        double protection = 0;

        // 오버월드와, 열기 배율을 준 다른 차원(Ad Astra 달 등: 같은 태양이라 같은 단계·위험 표, 열기만 배율)
        double dimension = dimensionMultiplier(level);
        boolean active = dimension > 0 && !ApocalypseData.get(server).isRestored();
        if (active) {
            ProgressState state = Apocalypse.current(server);
            DangerLine line = danger.get(state.stage());
            boolean exposedToSun = level.isDay() && level.canSeeSky(head) && !inRain;
            boolean aboveFireLine = entity.getY() >= line.fireMinY();
            // 우산: 햇빛 열기를 막는다. 반사 우산은 하늘 아래 발화도 막고 주변 열기를 줄인다. 발화선은 못 막는다.
            HeatGear.Umbrella umbrella = HeatGear.umbrella(entity);
            boolean reflective = umbrella != null && umbrella.reflective();
            // 내열 장비: 부위마다 주변 열기를 줄이고, 4부위면 발화선 위에서도 불이 붙지 않는다. 하늘 아래 발화는 못 막는다.
            int armorPieces = HeatGear.heatArmorPieces(entity);

            if (exposedToSun && umbrella == null) {
                sunRate = danger.sunRate(state, model.interpolate()) * dimension;
                if (wetHood) {
                    sunRate *= HeatGear.wetHoodSunFactor();
                }
            }
            // 장비 배율은 모두 곱하고, 합친 감소율은 상한(기본 70%)까지
            double ambientFactor = HeatGear.armorAmbientFactor(armorPieces);
            if (reflective) {
                ambientFactor *= HeatGear.reflectiveAmbientFactor();
            }
            if (wetHood) {
                ambientFactor *= HeatGear.wetHoodAmbientFactor();
            }
            // 다른 모드(TaN) 목마름 방식: 보호가 클수록 열기당 목마름이 적다
            protection = HeatGear.protection(ambientFactor);
            if (entity.getY() >= line.ambientMinY()) {
                ambientRate = danger.ambientRate(state, model.interpolate()) * dimension;
                ambientRate *= HeatGear.limitAmbientFactor(ambientFactor);
            }
            fire = (line.fireSky() && exposedToSun && !reflective)
                    || (aboveFireLine && !HeatGear.fullHeatArmor(armorPieces));
            strokeAllowed = line.heatStroke();
            if (umbrella != null) {
                HeatGear.wear(entity, umbrella, state.stage(), exposedToSun, aboveFireLine, seconds);
            }
            if (armorPieces > 0 && aboveFireLine) {
                HeatGear.wearArmor(entity, seconds);
            }
        }
        // 종말 END: 물속이어도 불이 붙고(바닐라가 물속 불은 끈다) 지속 피해로 결국 죽는다
        boolean end = active && endActive(server);

        int maxAmplifier = strokeAllowed ? HeatModel.STROKE_AMPLIFIER : NO_STROKE_MAX;
        boolean hadHeat = entity.hasEffect(heatEffect.get());
        int amplifier;
        if (playersExternal && entity instanceof Player player) {
            // 다른 모드(TaN)가 맡으면 열기 값을 쓰지 않는다: 쌓였을 열기만큼 목마름이 줄고, 0 칸이면 더위
            setHeat(entity, 0);
            amplifier = thirstHeat(player, sunRate + ambientRate, protection, inWater, inRain, seconds, maxAmplifier);
            applyAmplifier(entity, amplifier, period);
            // 도전과제 "갈증 해결": 마셔서 목마름이 생겨 더위가 풀림
            if (hadHeat && amplifier < 0 && !inWater && entity instanceof ServerPlayer serverPlayer
                    && !externalTemperature.thirstEmpty(player)) {
                SapAdvancements.award(serverPlayer, SapAdvancements.THIRST_QUENCHED);
            }
        } else {
            double heat = model.next(getHeatValue(entity), sunRate, ambientRate, inWater, inRain, seconds);
            setHeat(entity, heat);
            amplifier = applyEffect(entity, heat, inWater, period, maxAmplifier);
        }
        // 도전과제 "물속으로 피신": 더위 상태이상이 물속에서 풀림
        if (hadHeat && amplifier < 0 && inWater && entity instanceof ServerPlayer player) {
            SapAdvancements.award(player, SapAdvancements.WATER_REFUGE);
        }

        // 발화: 물·비·거품 속이거나 불 면역이면 붙지 않는다. 화염 저항은 바닐라가 피해를 막는다.
        if (fire && !entity.isInWaterRainOrBubble() && !entity.fireImmune()) {
            entity.setSecondsOnFire(seconds + 2);
        }
        if (end) {
            entity.setSecondsOnFire(seconds + 2);
            if (endDamage > 0) {
                entity.hurt(damage(level, DOOM_END), (float) (endDamage * seconds));
            }
        }

        // 다른 모드(TaN)가 플레이어 체온을 맡으면 더위 단계·불 조건·내열 장비를 넘겨 준다
        if (playersExternal && entity instanceof Player player) {
            boolean fireExposed = (fire && !entity.isInWaterRainOrBubble() && !entity.fireImmune()) || end;
            externalTemperature.update(player, amplifier, seconds, fireExposed,
                    HeatGear.fullHeatArmor(HeatGear.heatArmorPieces(entity)));
        }

        // 열사병: 더위 Ⅳ 일 때만 피해. 언데드는 Ⅳ 가 되어도 피해를 받지 않는다.
        // 다른 모드(TaN)가 플레이어 체온을 맡으면 플레이어 피해는 설정 배율만큼 (기본 0, TaN 열사병이 맡음)
        double stroke = model.strokeDamage() * seconds;
        if (playersExternal && entity instanceof Player) {
            stroke *= playerStrokeFactor;
        }
        if (amplifier >= HeatModel.STROKE_AMPLIFIER && stroke > 0 && !isStrokeImmune(entity)) {
            entity.hurt(heatStroke(level), (float) stroke);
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
        cool(entity, amount);
    }

    /** 마셔서 열기를 amount 만큼 낮추고 상태이상을 다시 정한다. */
    public static void cool(LivingEntity entity, double amount) {
        // 다른 모드(TaN) 목마름 방식: 이 모드의 음료는 더위 단계를 처음부터
        if (playersExternal && entity instanceof Player player) {
            THIRST_HEAT.remove(player);
        }
        double heat = HeatModel.clamp(getHeatValue(entity) - amount);
        setHeat(entity, heat);
        boolean hadHeat = entity.hasEffect(heatEffect.get());
        // 마신 직후에는 Ⅳ 를 새로 만들지 않는다. 다음 계산에서 단계에 맞게 다시 정해진다.
        int amplifier = applyEffect(entity, heat, false, PLAYER_PERIOD, NO_STROKE_MAX);
        // 도전과제 "갈증 해결": 마셔서 더위 상태이상이 풀림
        if (hadHeat && amplifier < 0 && entity instanceof ServerPlayer player) {
            SapAdvancements.award(player, SapAdvancements.THIRST_QUENCHED);
        }
    }

    /**
     * 다른 모드(TaN) 목마름 방식의 더위 단계. 물속이거나 목마름이 남아 있으면 없음.
     * 목마름이 0 칸이고 열기를 받으면 바로 Ⅰ, heatStepSeconds 마다 한 단계씩 오르고, 받지 않으면(그늘·비) 같은 간격으로 내려간다.
     */
    private static int thirstHeat(Player player, double gainRate, double protection, boolean inWater, boolean inRain,
                                  int seconds, int maxAmplifier) {
        int[] state = THIRST_HEAT.computeIfAbsent(player, p -> new int[]{-1, 0});
        double gain = inWater || inRain ? 0 : gainRate * seconds;
        boolean empty = gain > 0
                ? externalTemperature.drainThirst(player, gain, protection)
                : externalTemperature.thirstEmpty(player);
        int step = Math.max(1, externalTemperature.heatStepSeconds());
        if (inWater || !empty) {
            state[0] = -1;
            state[1] = 0;
        } else if (gain > 0) {
            if (state[0] < 0) {
                state[0] = 0;
                state[1] = 0;
            } else {
                state[1] += seconds;
                if (state[1] >= step) {
                    state[0]++;
                    state[1] = 0;
                }
            }
        } else if (state[0] >= 0) {
            state[1] += seconds;
            if (state[1] >= step) {
                state[0]--;
                state[1] = 0;
            }
        }
        state[0] = Math.min(state[0], maxAmplifier);
        return state[0];
    }

    /** 상태이상을 증폭값대로 걸거나(0 이상) 지운다(-1). */
    private static void applyAmplifier(LivingEntity entity, int amplifier, int period) {
        if (amplifier < 0) {
            entity.removeEffect(heatEffect.get());
        } else {
            entity.addEffect(new MobEffectInstance(heatEffect.get(), period + 40, amplifier, false, true, true));
        }
    }

    /** 상태이상을 걸거나 지우고, 적용된 증폭값을 돌려준다 (없으면 -1). */
    private static int applyEffect(LivingEntity entity, double heat, boolean inWater, int period, int maxAmplifier) {
        MobEffect effect = heatEffect.get();
        int amplifier = inWater ? -1 : Math.min(model.amplifierFor(heat), maxAmplifier);
        if (amplifier < 0) {
            entity.removeEffect(effect);
        } else {
            // 다음 계산 때까지 끊기지 않도록 주기보다 조금 길게
            entity.addEffect(new MobEffectInstance(effect, period + 40, amplifier, false, true, true));
        }
        return amplifier;
    }

    private static DamageSource heatStroke(Level level) {
        return damage(level, HEAT_STROKE);
    }

    private static DamageSource damage(Level level, ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }
}