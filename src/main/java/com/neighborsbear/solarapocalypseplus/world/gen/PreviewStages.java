package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Arrays;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 먼 거리 미리보기(Distant Horizons)가 어느 단계의 모습으로 만들어졌는지 청크마다 저장한다 (44-3, 오버월드만).
 * 실제로 생성된 청크는 기록을 지운다: 기록이 있는 청크의 미리보기만 고쳐 쓴다.
 * 기록·삭제 요청은 어느 스레드에서도 할 수 있고, 저장된 표는 서버 스레드에서만 만진다.
 */
public final class PreviewStages extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_previews";
    private static final int REGION_BITS = 5;
    private static final int REGION_SIZE = 1 << REGION_BITS;

    private record Change(long pos, int stage) {
    }

    /** 미리보기 모드가 있을 때만 true. 없으면 아무것도 기록하지 않는다. */
    private static volatile boolean active;
    private static final ConcurrentLinkedQueue<Change> CHANGES = new ConcurrentLinkedQueue<>();
    /** 이번에 월드를 연 뒤 로드된, 실제로 생성된 청크 (아직 파일에 저장되지 않았을 수 있다). */
    private static final Set<Long> REAL = ConcurrentHashMap.newKeySet();

    /** 리전 위치 → 청크 32x32 칸의 단계 + 1 (0 = 기록 없음) */
    private final Long2ObjectOpenHashMap<byte[]> regions = new Long2ObjectOpenHashMap<>();
    /** 이 기능 이전에 청크로 만들어진, 기록이 없는 미리보기를 이미 찾아 기록했는가. */
    private boolean scanned;

    public static boolean isActive() {
        return active;
    }

    public static void activate() {
        active = true;
    }

    /** 이 청크의 미리보기가 stage 단계의 모습으로 만들어졌다. */
    public static void record(ChunkPos pos, int stage) {
        if (active) {
            CHANGES.add(new Change(pos.toLong(), stage));
        }
    }

    /** 이 청크가 실제로 생성되었다: 미리보기를 더는 건드리지 않는다. */
    public static void forget(ChunkPos pos) {
        if (active) {
            REAL.add(pos.toLong());
            record(pos, ChunkStages.UNKNOWN);
        }
    }

    /** 이번에 월드를 연 뒤 로드된 적이 있는, 실제로 생성된 청크인가 (어느 스레드든). */
    public static boolean isReal(long pos) {
        return REAL.contains(pos);
    }

    /** 월드가 닫혔다: 저장하지 못한 요청을 버린다 (다음 월드에 섞이지 않게). */
    public static void clearPending() {
        CHANGES.clear();
        REAL.clear();
    }

    /** 밀린 기록을 반영한 표 (서버 스레드). */
    public static PreviewStages get(MinecraftServer server) {
        PreviewStages stages = server.overworld().getDataStorage()
                .computeIfAbsent(PreviewStages::load, PreviewStages::new, FILE_NAME);
        Change change;
        while ((change = CHANGES.poll()) != null) {
            stages.set(change.pos(), change.stage());
        }
        return stages;
    }

    public boolean isScanned() {
        return scanned;
    }

    public void setScanned() {
        scanned = true;
        setDirty();
    }

    public int stage(long pos) {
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

    /** stage 보다 낮은 단계로 기록된 청크를 가까운 리전부터 모은다. limit 를 넘으면 그 리전까지만. */
    public LongArrayList behind(int stage, List<ChunkPos> centers, int limit) {
        List<Long2ObjectMap.Entry<byte[]>> sorted = new ArrayList<>(regions.long2ObjectEntrySet());
        sorted.sort(Comparator.comparingLong(entry -> {
            int x = (ChunkPos.getX(entry.getLongKey()) << REGION_BITS) + REGION_SIZE / 2;
            int z = (ChunkPos.getZ(entry.getLongKey()) << REGION_BITS) + REGION_SIZE / 2;
            return distance(x, z, centers);
        }));
        LongArrayList found = new LongArrayList();
        for (Long2ObjectMap.Entry<byte[]> entry : sorted) {
            if (found.size() >= limit) {
                break;
            }
            int baseX = ChunkPos.getX(entry.getLongKey()) << REGION_BITS;
            int baseZ = ChunkPos.getZ(entry.getLongKey()) << REGION_BITS;
            byte[] region = entry.getValue();
            for (int i = 0; i < region.length; i++) {
                if (region[i] != 0 && region[i] - 1 < stage) {
                    found.add(ChunkPos.asLong(baseX + (i & (REGION_SIZE - 1)), baseZ + (i >> REGION_BITS)));
                }
            }
        }
        return found;
    }

    /** 가장 가까운 중심까지 거리의 제곱 (청크). */
    public static long distance(int x, int z, List<ChunkPos> centers) {
        long best = Long.MAX_VALUE;
        for (ChunkPos center : centers) {
            long dx = x - center.x;
            long dz = z - center.z;
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best;
    }

    private static long regionKey(long pos) {
        return ChunkPos.asLong(ChunkPos.getX(pos) >> REGION_BITS, ChunkPos.getZ(pos) >> REGION_BITS);
    }

    private static int index(long pos) {
        return (ChunkPos.getX(pos) & (REGION_SIZE - 1)) | (ChunkPos.getZ(pos) & (REGION_SIZE - 1)) << REGION_BITS;
    }

    private static PreviewStages load(CompoundTag tag) {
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
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Long2ObjectMap.Entry<byte[]> entry : regions.long2ObjectEntrySet()) {
            boolean used = false;
            for (byte value : entry.getValue()) {
                used |= value != 0;
            }
            if (used) {
                CompoundTag region = new CompoundTag();
                region.putLong("Pos", entry.getLongKey());
                region.putByteArray("Stages", entry.getValue().clone());
                list.add(region);
            }
        }
        tag.put("Regions", list);
        tag.putBoolean("Scanned", scanned);
        return tag;
    }
}
