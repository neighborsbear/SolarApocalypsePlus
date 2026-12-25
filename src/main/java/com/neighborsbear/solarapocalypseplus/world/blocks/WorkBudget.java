package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.BlockWorkMode;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * 틱마다 블록 변화(사슬, 물 증발, 뒤처진 청크 따라잡기)에 쓸 시간. 모든 차원이 하나를 나눠 쓴다.
 * AUTO 는 지난 틱들에서 다른 작업이 쓴 시간을 재서, 한 틱(50ms)에서 남는 시간의 일부만 쓴다.
 * 설정 값 말고는 서버 스레드 전용.
 */
public final class WorkBudget {
    private static final long TICK_NANOS = 50_000_000L;
    /** 다른 작업 시간 평균에 새 틱을 섞는 비율 (약 1초에 걸쳐 따라간다) */
    private static final double SMOOTHING = 0.05;
    /** 한 틱이 이보다 길면 이만큼으로 본다: 저장 등으로 한 번 튄 틱에 끌려가지 않게 */
    private static final long SPIKE_NANOS = 4 * TICK_NANOS;
    /** 아직 잰 틱이 없을 때 */
    private static final long FIRST_NANOS = 15_000_000L;

    private static volatile BlockWorkMode mode = BlockWorkMode.AUTO;
    private static volatile long customNanos = FIRST_NANOS;
    private static volatile double share = 0.5;
    private static volatile long minNanos = 3_000_000L;

    private static int lastTick = -1;
    /** 이번 틱에 블록 변화가 쓴 시간 */
    private static long used;
    /** 다른 작업이 틱마다 쓰는 시간의 평균, 음수 = 아직 모름 */
    private static double other = -1;
    /** 이번 틱에 쓸 시간, 0 = 제한 없음 */
    private static long total = FIRST_NANOS;
    private static int activeLevels = 1;
    /** 따라잡기가 쓴 시간. 한도를 넘긴 만큼은 다음 틱에서 갚는다 (시작한 청크는 끝까지 처리하므로 넘칠 수 있다). */
    private static long catchUpUsed;

    private WorkBudget() {
    }

    /** maxMillis = CUSTOM 의 시간 (0 = 제한 없음), spareShare·minMillis = AUTO 의 남는 시간 비율과 최소 시간. */
    public static void configure(BlockWorkMode newMode, int maxMillis, double spareShare, int minMillis) {
        mode = newMode;
        customNanos = maxMillis * 1_000_000L;
        share = spareShare;
        minNanos = minMillis * 1_000_000L;
    }

    /** 월드를 새로 열 때. */
    public static void reset() {
        lastTick = -1;
        used = 0;
        other = -1;
        total = FIRST_NANOS;
        activeLevels = 1;
        catchUpUsed = 0;
    }

    /** 차원 틱마다 부른다. 서버 틱마다 한 번만 새로 계산한다. */
    public static void startTick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (tick == lastTick) {
            return;
        }
        if (lastTick >= 0 && tick == lastTick + 1) {
            long[] times = server.getTickTimesNanos();
            long rest = Math.max(0, Math.min(times[lastTick % times.length], SPIKE_NANOS) - used);
            other = other < 0 ? rest : other + (rest - other) * SMOOTHING;
        }
        lastTick = tick;
        used = 0;
        total = budget();
        catchUpUsed = total > 0 ? Math.max(0, catchUpUsed - total / 2) : 0;
        int levels = 0;
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.players().isEmpty() && PlanetClimate.blockPlanet(level) != null) {
                levels++;
            }
        }
        activeLevels = Math.max(1, levels);
    }

    private static long budget() {
        if (mode == BlockWorkMode.CUSTOM) {
            return customNanos;
        }
        long spare = other < 0 ? FIRST_NANOS : (long) ((TICK_NANOS - other) * share);
        return Math.max(minNanos, spare);
    }

    /** 이번 틱에 차원 하나가 쓸 시간, 0 = 제한 없음. */
    static long perLevel() {
        return total <= 0 ? 0 : Math.max(1, total / activeLevels);
    }

    /** 따라잡기가 시간을 많이 써도 보이는 곳의 변화에 남겨 두는 시간. */
    static long reserved() {
        return Math.min(perLevel(), minNanos);
    }

    /** 블록 변화가 쓴 시간을 더한다. */
    public static void add(long nanos) {
        used += nanos;
    }

    /** 뒤처진 청크를 하나 더 처리해도 되는가 (이번 틱 시간의 절반까지). */
    public static boolean canCatchUp() {
        return total <= 0 || catchUpUsed < total / 2;
    }

    public static void addCatchUp(long nanos) {
        catchUpUsed += nanos;
    }
}
