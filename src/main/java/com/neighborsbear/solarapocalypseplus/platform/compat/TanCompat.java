package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.platform.BeltDrink;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import toughasnails.api.temperature.ITemperature;
import toughasnails.api.temperature.TemperatureHelper;
import toughasnails.api.temperature.TemperatureLevel;
import toughasnails.api.thirst.IThirst;
import toughasnails.api.thirst.ThirstHelper;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tough As Nails 체온·목마름 연동. TaN 이 있을 때만 이 클래스를 불러온다 (ModList 확인 후).
 * 플레이어만 (몹은 이 모드의 내장 시스템):
 * - 이 모드의 열기 값은 쓰지 않는다: 열기가 쌓이던 속도만큼 목마름이 준다 (열기 1 = compat.tanThirstPerHeat 칸, 장비 보호가 클수록
 *   compat.tanThirstPerHeatGeared 쪽으로, 수분 보충은 0 으로).
 *   목마름이 0 칸이면 바로 더위 Ⅰ, compat.tanHeatStepSeconds 마다 한 단계씩 (HeatSystem.thirstHeat). 마시면 바로 풀린다.
 * - 목마름이 다 떨어지면 더위 단계만큼 TaN 체온을 올린다 (compat.tanSteps). TaN 목마름이 꺼져 있으면 바로 올린다.
 * - 이 모드가 불을 붙이는 조건(내열 장비 없이)이면 목마름과 상관없이 바로 HOT.
 * - 내열 장비 4부위면 체온이 WARM 을 넘지 않는다 (TaN 열사병 없음, compat.tanArmorCap).
 * TaN 은 체온이 목표로 천천히 바뀌므로, 이 모드가 체온을 바꿀 때는 바로 그 단계로 맞춘다.
 */
public final class TanCompat {
    /** 지금 TaN 이 플레이어 체온을 맡는가 (설정을 불러올 때 정한다) */
    private static volatile boolean active;
    /** 플레이어별 마지막 열기 계산 결과 */
    private static final Map<Player, State> STATES = Collections.synchronizedMap(new WeakHashMap<>());

    /** 플레이어별 아직 깎지 않은 목마름 (칸 미만의 나머지) */
    private static final Map<Player, Double> THIRST_CARRY = Collections.synchronizedMap(new WeakHashMap<>());

    private record State(int amplifier, boolean fireExposed, boolean fullHeatArmor) {
    }

    private TanCompat() {
    }

    public static void init() {
        TemperatureHelper.registerPlayerTemperatureModifier(TanCompat::modify);
        BeltDrink.setAllowed(TanCompat::canDrink);
        HeatSystem.setExternalTemperature(new com.neighborsbear.solarapocalypseplus.world.ExternalTemperature() {
            @Override
            public boolean drainThirst(Player player, double heatGain, double protection) {
                return TanCompat.drainThirst(player, heatGain, protection);
            }

            @Override
            public boolean thirstEmpty(Player player) {
                return TanCompat.thirstEmpty(player);
            }

            @Override
            public int heatStepSeconds() {
                return SapConfig.tanHeatStepSeconds();
            }

            @Override
            public void update(Player player, int amplifier, int seconds, boolean fireExposed, boolean fullHeatArmor) {
                TanCompat.update(player, amplifier, seconds, fireExposed, fullHeatArmor);
            }
        });
    }

    /** 허리띠 칸의 TaN 수통은 손에 들 때처럼 TaN 이 허락할 때(목마를 때)만 마신다. 다른 수통은 상관없다. */
    private static boolean canDrink(Player player, ItemStack stack) {
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id == null || !id.getNamespace().equals("toughasnails") || ThirstHelper.canDrink(player, false);
    }

    /** TaN 체온 기능이 켜져 있는가 */
    public static boolean temperatureEnabled() {
        return TemperatureHelper.isTemperatureEnabled();
    }

    public static void setActive(boolean value) {
        active = value;
        if (!value) {
            STATES.clear();
            THIRST_CARRY.clear();
        }
    }

    /** 이 모드에서 쌓였을 열기만큼 목마름을 줄인다 (열기 1 당 장비 보호에 따른 칸 수, 수분 보충은 비움). 0 칸이면 true. */
    private static boolean drainThirst(Player player, double heatGain, double protection) {
        if (!ThirstHelper.isThirstEnabled()) {
            return true;
        }
        IThirst thirst = ThirstHelper.getThirst(player);
        int left = thirst.getThirst();
        double perHeat = SapConfig.tanThirstPerHeat(protection);
        if (left <= 0 || heatGain <= 0 || perHeat <= 0) {
            THIRST_CARRY.remove(player);
            return left <= 0;
        }
        // 수분 보충이 목마름을 대신 막지 않게 비운다
        thirst.setHydration(0.0f);
        double want = heatGain * perHeat + THIRST_CARRY.getOrDefault(player, 0.0);
        int points = Math.min((int) want, left);
        thirst.setThirst(left - points);
        if (left - points <= 0) {
            THIRST_CARRY.remove(player);
            return true;
        }
        THIRST_CARRY.put(player, want - points);
        return false;
    }

    /** HeatSystem 이 플레이어 열기를 계산할 때마다: 체온을 바로 맞춘다. */
    private static void update(Player player, int amplifier, int seconds, boolean fireExposed, boolean fullHeatArmor) {
        if (!active || player.level().isClientSide()) {
            return;
        }
        STATES.put(player, new State(amplifier, fireExposed, fullHeatArmor));
        if (!TemperatureHelper.isTemperatureEnabled()) {
            return;
        }
        // TaN 의 느린 변화 대신, 이 모드가 정한 단계로 바로 맞춘다
        ITemperature data = TemperatureHelper.getTemperatureData(player);
        TemperatureLevel current = data.getLevel();
        TemperatureLevel wanted = modify(player, current);
        if (wanted != current) {
            data.setLevel(wanted);
            data.setTargetLevel(wanted);
            data.setChangeDelayTicks(0);
        }
        // 내열 장비 4부위: 이미 쌓인 열사병도 바로 푼다
        if (fullHeatArmor && SapConfig.tanArmorCap() && data.getHyperthermiaTicks() > 0) {
            data.setHyperthermiaTicks(0);
        }
    }

    private static TemperatureLevel modify(Player player, TemperatureLevel current) {
        if (!active || player.level().isClientSide()) {
            return current;
        }
        State state = STATES.get(player);
        if (state == null) {
            return current;
        }
        TemperatureLevel result = current;
        if (state.fireExposed()) {
            result = TemperatureLevel.HOT;
        } else if (state.amplifier() >= 0 && thirstEmpty(player)) {
            int steps = SapConfig.tanSteps(state.amplifier());
            if (steps > 0) {
                result = result.increment(steps);
            }
        }
        if (state.fullHeatArmor() && SapConfig.tanArmorCap() && result == TemperatureLevel.HOT) {
            result = TemperatureLevel.WARM;
        }
        return result;
    }

    /** 목마름이 다 떨어졌는가. TaN 목마름이 꺼져 있으면 항상 그렇다고 본다 (더위가 바로 체온으로). */
    private static boolean thirstEmpty(Player player) {
        if (!ThirstHelper.isThirstEnabled()) {
            return true;
        }
        IThirst thirst = ThirstHelper.getThirst(player);
        return thirst.getThirst() <= 0;
    }
}
