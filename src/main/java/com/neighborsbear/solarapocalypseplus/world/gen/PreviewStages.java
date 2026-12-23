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

/**
 * 청크째로 만들어진 먼 거리 미리보기(Distant Horizons)에 어느 단계까지 입혀져 저장됐는지 청크마다 기록한다 (44-3, 44-4, 오버월드만).
 * 기록이 있는 청크만 화면에 올릴 때 지금 단계를 입힌다. 실제로 생성된 청크는 기록을 지운다.
 * 기록과 조회는 어느 스레드에서도 할 수 있고, 저장된 표는 서버 스레드에서만 고친다.
 */
public final class PreviewStages extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_previews";
    private static final int REGION_BITS = 5;
    private static final int REGION_SIZE = 1 << REGION_BITS;

    /** 실제로 생성된 청크의 미리보기를 DH 가 저장했다는 알림이 이만큼 안 오면 저장된 것으로 본다. */
    private static final long SAVE_WAIT_NANOS = TimeUnit.MINUTES.toNanos(5);

    /** 미리보기 모드가 있을 때만 true. 없으면 아무것도 기록하지 않는다. */
    private static volatile boolean active;
    private static volatile BooleanSupplier stagedOnScreen = () -> false;
    /** 지금 열린 월드의 표. */
    private static volatile PreviewStages current;
    /** 표에 아직 반영하지 않은 기록. 조회할 때는 이것이 먼저다. */
    private static final Map<Long, Integer> CHANGES = new ConcurrentHashMap<>();
    /** 미리보기만 있다가 실제로 생성됐지만, 새 모습이 아직 저장되지 않은 청크 → 로드된 시각. */
    private static final Map<Long, Long> UNSAVED = new ConcurrentHashMap<>();
    /** 실제 청크의 모습으로 저장되어 기록을 지운 청크. */
    private static final ConcurrentLinkedQueue<Long> REPLACED = new ConcurrentLinkedQueue<>();
    /** 이번에 월드를 연 뒤 로드된, 실제로 생성된 청크 (아직 파일에 저장되지 않았을 수 있다). */
    private static final Set<Long> REAL = ConcurrentHashMap.newKeySet();

    /** 리전 위치 → 청크 32x32 칸의 단계 + 1 (0 = 기록 없음) */
    private final Map<Long, byte[]> regions = new ConcurrentHashMap<>();
    /** 이 기능 이전에 청크로 만들어진, 기록이 없는 미리보기를 이미 찾아 기록했는가. */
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

    /** 이 청크가 실제로 생성되었다. 새 모습이 저장될 때까지는 옛 미리보기가 보이므로 기록은 그때 지운다. */
    public static void forget(ChunkPos pos) {
        if (active) {
            REAL.add(pos.toLong());
            if (recorded(pos.toLong()) != ChunkStages.UNKNOWN) {
                UNSAVED.putIfAbsent(pos.toLong(), System.nanoTime());
            }
        }
    }

    /** 이 청크의 미리보기가 새로 저장되었다 (어느 스레드든). 실제 청크의 모습이면 더는 건드리지 않는다. */
    public static void saved(long pos) {
        if (UNSAVED.remove(pos) != null) {
            CHANGES.put(pos, ChunkStages.UNKNOWN);
            REPLACED.add(pos);
        }
    }

    /** 실제 청크의 모습으로 바뀌어 기록을 지운 청크를 하나 꺼낸다. 없으면 null. */
    public static Long pollReplaced() {
        return REPLACED.poll();
    }

    /** 월드를 닫기 시작할 때: 실제로 생성된 청크의 기록이 다음까지 남지 않게 한다. */
    public static void saveAll() {
        UNSAVED.keySet().forEach(PreviewStages::saved);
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
        REPLACED.clear();
        REAL.clear();
    }

    /** 밀린 기록을 반영한 표 (서버 스레드). */
    public static PreviewStages get(MinecraftServer server) {
        PreviewStages stages = server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(PreviewStages::new, PreviewStages::load), FILE_NAME);
        current = stages;
        long now = System.nanoTime();
        UNSAVED.forEach((pos, loadedAt) -> {
            if (now - loadedAt > SAVE_WAIT_NANOS) {
                saved(pos);
            }
        });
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
        stages.scanned = tag.getBoolean("Scanned");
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
        tag.putBoolean("Scanned", scanned);
        return tag;
    }
}
