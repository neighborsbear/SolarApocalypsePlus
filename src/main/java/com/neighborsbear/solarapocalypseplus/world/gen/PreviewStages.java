package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;

/**
 * 청크째로 만들어진 먼 거리 미리보기(Distant Horizons)에 어느 단계까지 입혀져 저장됐는지 청크마다 기록한다 (44-3, 44-4, 오버월드만).
 * 기록이 있는 청크만 화면에 올릴 때 지금 단계를 입힌다.
 * 실제로 생성된 청크도, 가면 따라잡힐 청크(ChunkStages)면 저장된 모습의 단계를 적어 둔다. 플레이어가 머문 청크는 기록이 없다.
 * 기록과 조회는 어느 스레드에서도 할 수 있고, 저장된 표는 서버 스레드에서만 고친다.
 */
public final class PreviewStages extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_previews";
    private static final int REGION_BITS = 5;
    private static final int REGION_SIZE = 1 << REGION_BITS;

    /** 청크가 로드되거나 따라잡힌 뒤, 또는 DH 의 저장 대기열에서 빠진 뒤 이만큼 기다렸다가 저장을 부탁한다. */
    private static final long SETTLE_NANOS = TimeUnit.SECONDS.toNanos(10);
    /** DH 의 저장 대기열에서 빠진 뒤 이만큼 알림이 없으면 다시 부탁한다. */
    private static final long ANSWER_NANOS = TimeUnit.MINUTES.toNanos(1);
    /** 이만큼 부탁해도 알림이 없으면 이미 같은 모습으로 저장돼 있던 것으로 본다 (DH 는 같으면 알리지 않는다). */
    private static final int MAX_TRIES = 3;
    /** 한 번에 저장을 부탁하는 청크 수의 상한. */
    private static final int MAX_ASKS = 100;

    /**
     * 실제 청크의 새 모습이 저장되기를 기다리는 중.
     *
     * @param stage   실제 청크의 단계. 이 단계 이상인 모습이 저장되면 끝난다
     * @param askFrom 이 시각까지 알림이 없으면 저장을 부탁한다
     * @param askedAt 저장을 부탁했거나, 그 뒤 아직 대기열에 있는 것을 본 마지막 시각
     * @param tries   저장을 부탁한 횟수
     * @param after   새 모습의 단계, {@link ChunkStages#UNKNOWN} 이면 저장된 뒤 기록을 지운다
     */
    private record Waiting(int stage, long askFrom, long askedAt, int tries, int after) {
    }

    /** 미리보기 모드가 있을 때만 true. 없으면 아무것도 기록하지 않는다. */
    private static volatile boolean active;
    private static volatile BooleanSupplier stagedOnScreen = () -> false;
    /** 지금 열린 월드의 표. */
    private static volatile PreviewStages current;
    /** 표에 아직 반영하지 않은 기록. 조회할 때는 이것이 먼저다. */
    private static final Map<Long, Integer> CHANGES = new ConcurrentHashMap<>();
    /** 실제로 생성되거나 따라잡혔지만, 새 모습이 아직 저장되지 않은 청크. */
    private static final Map<Long, Waiting> UNSAVED = new ConcurrentHashMap<>();
    /** 미리보기 자료로 읽혔지만 아직 저장되지 않은 실제 청크 → 읽힐 때의 단계. */
    private static final Map<Long, Integer> BUILT = new ConcurrentHashMap<>();
    /** 실제 청크의 모습으로 저장되어 기록이 바뀐 청크. */
    private static final ConcurrentLinkedQueue<Long> REPLACED = new ConcurrentLinkedQueue<>();
    /** 이번에 월드를 연 뒤 로드된, 실제로 생성된 청크 (아직 파일에 저장되지 않았을 수 있다). */
    private static final Set<Long> REAL = ConcurrentHashMap.newKeySet();

    /** 리전 위치 → 청크 32x32 칸의 단계 + 1 (0 = 기록 없음) */
    private final Map<Long, byte[]> regions = new ConcurrentHashMap<>();
    /**
     * 기록이 없는 미리보기를 이미 찾아 기록했는가. 처음 판은 만들다 만 청크를 읽어 만든 미리보기를 남겼으므로,
     * 저장하는 이름을 바꿔(Scanned2) 그때의 월드도 한 번 더 찾는다.
     */
    private boolean scanned;

    public static boolean isActive() {
        return active;
    }

    /** @param stagedOnScreen 화면에 올릴 때 단계를 입히는가. 그렇다면 미리보기 청크는 바닐라 모습으로 만든다. */
    public static void activate(BooleanSupplier stagedOnScreen) {
        PreviewStages.stagedOnScreen = stagedOnScreen;
        active = true;
    }

    public static boolean isStagedOnScreen() {
        return stagedOnScreen.getAsBoolean();
    }

    /** 이 청크의 미리보기가 stage 단계까지 입혀져 만들어졌다. */
    public static void record(ChunkPos pos, int stage) {
        if (active && !REAL.contains(pos.toLong())) {
            CHANGES.put(pos.toLong(), stage);
        }
    }

    /** 이 청크의 미리보기에 입혀져 저장된 단계 (어느 스레드든). 기록이 없으면 {@link ChunkStages#UNKNOWN}. */
    public static int recorded(long pos) {
        Integer change = CHANGES.get(pos);
        if (change != null) {
            return change;
        }
        PreviewStages stages = current;
        return stages == null ? ChunkStages.UNKNOWN : stages.stage(pos);
    }

    /** 이 청크가 실제로 생성되었다: 이제 미리보기 만들기의 기록을 받지 않는다. */
    public static void markReal(long pos) {
        if (active) {
            REAL.add(pos);
        }
    }

    /**
     * 실제 청크가 로드되었거나 따라잡혔다 (서버 스레드). 새 모습이 저장될 때까지는 옛 미리보기가 보이므로
     * 기록은 그때 바꾼다. 월드를 닫을 때까지 저장되지 않으면 옛 기록이 남아 다음에도 단계가 입혀진다.
     *
     * @param stage     지금 단계
     * @param before    방금 바뀌기 전의 단계, 바뀌지 않았으면 stage 와 같다
     * @param catchesUp 단계가 오르면 따라잡힐 청크인가. 플레이어가 머문 청크는 아니다
     */
    static void real(long pos, int before, int stage, boolean catchesUp) {
        if (!active) {
            return;
        }
        REAL.add(pos);
        int recorded = recorded(pos);
        int after = catchesUp ? stage : ChunkStages.UNKNOWN;
        if (before == stage && (recorded == after || recorded == ChunkStages.UNKNOWN)) {
            if (recorded != after) {
                CHANGES.put(pos, after);
            }
            UNSAVED.remove(pos);
            return;
        }
        if (recorded == ChunkStages.UNKNOWN) {
            // 저장된 미리보기는 바뀌기 전 모습이다. 단계를 모르면 바닐라 모습으로 본다
            CHANGES.put(pos, Math.max(before, 0));
        }
        UNSAVED.put(pos, new Waiting(stage, System.nanoTime() + SETTLE_NANOS, 0, 0, after));
    }

    /** 플레이어가 머문 청크가 언로드된다 (서버 스레드): 더는 따라잡히지 않으므로 저장된 모습 그대로 보여 준다. */
    static void lived(long pos) {
        if (!active || recorded(pos) == ChunkStages.UNKNOWN) {
            return;
        }
        Waiting waiting = UNSAVED.computeIfPresent(pos, (key, old) ->
                new Waiting(old.stage(), old.askFrom(), old.askedAt(), old.tries(), ChunkStages.UNKNOWN));
        if (waiting == null) {
            CHANGES.put(pos, ChunkStages.UNKNOWN);
            REPLACED.add(pos);
        }
    }

    /** 실제 청크의 미리보기가 stage 단계의 모습으로 저장되었다 (어느 스레드든). */
    public static void saved(long pos, int stage) {
        BUILT.computeIfPresent(pos, (key, built) -> built <= stage ? null : built);
        Waiting waiting = UNSAVED.get(pos);
        if (waiting != null && stage >= waiting.stage()) {
            finish(pos, waiting);
        } else if (stage != ChunkStages.UNKNOWN) {
            // 아직 새 모습은 아니어도 저장된 모습의 단계는 정확히 안다. 플레이어가 머문 청크(기록 없음)는 그대로 둔다
            int recorded = recorded(pos);
            if (recorded != ChunkStages.UNKNOWN && recorded != stage) {
                CHANGES.put(pos, stage);
                REPLACED.add(pos);
            }
        }
    }

    /** 실제 청크의 지금 모습이 미리보기 자료로 읽힌다 (어느 스레드든). 저장되면 {@link #saved(long, int)} 가 불린다. */
    public static void built(long pos, int stage) {
        if (active) {
            BUILT.put(pos, stage);
        }
    }

    private static void finish(long pos, Waiting waiting) {
        if (UNSAVED.remove(pos, waiting)) {
            CHANGES.put(pos, waiting.after());
            REPLACED.add(pos);
        }
    }

    /**
     * 새 모습이 저장됐다는 알림이 오지 않은 청크의 저장을 부탁한다 (서버 스레드).
     * DH 는 같은 청크가 이미 대기 중이거나 대기열이 넘치면 바뀐 청크를 알리지 않고 버리고, 바쁘면 저장이 몇 분씩 밀린다.
     *
     * @param queued DH 의 저장 대기열에 있는가. 그동안은 부탁해도 버려지므로 기다린다
     * @param ask    저장을 부탁한다. 청크가 로드돼 있지 않아 못 하면 false
     */
    public static void askUnsaved(LongPredicate queued, LongPredicate ask) {
        long now = System.nanoTime();
        int asks = 0;
        for (Map.Entry<Long, Waiting> entry : UNSAVED.entrySet()) {
            long pos = entry.getKey();
            Waiting waiting = entry.getValue();
            if (now - waiting.askFrom() < 0) {
                continue;
            }
            boolean asked = waiting.tries() > 0;
            if (queued.test(pos) || BUILT.getOrDefault(pos, ChunkStages.UNKNOWN) >= waiting.stage()) {
                // 이미 새 모습을 읽었으면 저장만 남았다. 바쁘면 몇 분 걸리지만 저장되면 반드시 알림이 온다
                UNSAVED.replace(pos, waiting, new Waiting(waiting.stage(),
                        asked ? waiting.askFrom() : now + SETTLE_NANOS, now, waiting.tries(), waiting.after()));
            } else if (asked && now - waiting.askedAt() <= ANSWER_NANOS) {
                continue;
            } else if (waiting.tries() >= MAX_TRIES) {
                finish(pos, waiting);
            } else if (asks < MAX_ASKS) {
                // 알림이 먼저 와도 놓치지 않게 부탁하기 전에 적는다
                Waiting next = new Waiting(waiting.stage(), waiting.askFrom(), now, waiting.tries() + 1, waiting.after());
                if (UNSAVED.replace(pos, waiting, next)) {
                    if (ask.test(pos)) {
                        asks++;
                    } else {
                        UNSAVED.replace(pos, next, waiting);
                    }
                }
            }
        }
    }

    /** 실제 청크의 모습으로 저장되어 기록이 바뀐 청크를 하나 꺼낸다. 없으면 null. */
    public static Long pollReplaced() {
        return REPLACED.poll();
    }

    /** 이번에 월드를 연 뒤 로드된 적이 있는, 실제로 생성된 청크인가 (어느 스레드든). */
    public static boolean isReal(long pos) {
        return REAL.contains(pos);
    }

    /** 월드가 닫혔다: 남은 것을 버린다 (다음 월드에 섞이지 않게). */
    public static void clearPending() {
        current = null;
        CHANGES.clear();
        UNSAVED.clear();
        BUILT.clear();
        REPLACED.clear();
        REAL.clear();
    }

    /** 밀린 기록을 반영한 표 (서버 스레드). */
    public static PreviewStages get(MinecraftServer server) {
        PreviewStages stages = server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(PreviewStages::new, PreviewStages::load), FILE_NAME);
        current = stages;
        // 표에 먼저 쓰고 지운다: 그 사이 조회해도 빠지지 않는다
        CHANGES.forEach((pos, stage) -> {
            stages.set(pos, stage);
            CHANGES.remove(pos, stage);
        });
        return stages;
    }

    public boolean isScanned() {
        return scanned;
    }

    public void setScanned() {
        scanned = true;
        setDirty();
    }

    private int stage(long pos) {
        byte[] region = regions.get(regionKey(pos));
        return region == null ? ChunkStages.UNKNOWN : region[index(pos)] - 1;
    }

    /** stage = {@link ChunkStages#UNKNOWN} 이면 기록을 지운다. */
    public void set(long pos, int stage) {
        long key = regionKey(pos);
        byte[] region = regions.get(key);
        if (region == null) {
            if (stage == ChunkStages.UNKNOWN) {
                return;
            }
            region = new byte[REGION_SIZE * REGION_SIZE];
            regions.put(key, region);
        }
        byte value = (byte) (stage + 1);
        int index = index(pos);
        if (region[index] != value) {
            region[index] = value;
            setDirty();
        }
    }

    private static long regionKey(long pos) {
        return ChunkPos.asLong(ChunkPos.getX(pos) >> REGION_BITS, ChunkPos.getZ(pos) >> REGION_BITS);
    }

    private static int index(long pos) {
        return (ChunkPos.getX(pos) & (REGION_SIZE - 1)) | (ChunkPos.getZ(pos) & (REGION_SIZE - 1)) << REGION_BITS;
    }

    private static PreviewStages load(CompoundTag tag, HolderLookup.Provider registries) {
        PreviewStages stages = new PreviewStages();
        stages.scanned = tag.getBoolean("Scanned2");
        for (Tag element : tag.getList("Regions", Tag.TAG_COMPOUND)) {
            CompoundTag region = (CompoundTag) element;
            stages.regions.put(region.getLong("Pos"),
                    Arrays.copyOf(region.getByteArray("Stages"), REGION_SIZE * REGION_SIZE));
        }
        return stages;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, byte[]> entry : regions.entrySet()) {
            boolean used = false;
            for (byte value : entry.getValue()) {
                used |= value != 0;
            }
            if (used) {
                CompoundTag region = new CompoundTag();
                region.putLong("Pos", entry.getKey());
                region.putByteArray("Stages", entry.getValue().clone());
                list.add(region);
            }
        }
        tag.put("Regions", list);
        tag.putBoolean("Scanned2", scanned);
        return tag;
    }
}
