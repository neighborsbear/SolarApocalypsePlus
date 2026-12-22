package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewChunk;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.data.IDhApiTerrainDataCache;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiChunkModifiedEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Distant Horizons 연동 (44-3): 먼 거리 미리보기를 지금 단계의 모습으로 보여 준다.
 * 대충 그린 구역은 바닐라 모습으로 저장해 두고 화면에 올릴 때 단계를 입히며 (DhSections), 단계가 바뀌면 화면만 다시 올린다.
 * 청크로 만든 미리보기는 단계가 입혀져 저장되므로 지금 단계의 모습으로 고쳐 쓴다.
 * DH 가 있을 때만 로드되는 선택 연동. 실제로 생성된 청크의 미리보기는 건드리지 않는다.
 * 서버 스레드가 고칠 청크를 가까운 곳부터 고르고, 전용 스레드 하나가 읽기·변환·쓰기를 한다 (DH 읽기는 기다리므로).
 */
public final class DistantHorizonsCompat {
    /** DH 에 맡기고 아직 저장되지 않은 청크 수의 상한. 바뀐 청크와 같은 대기열을 쓰므로 조금만. */
    private static final int MAX_IN_FLIGHT = 100;
    /** 저장 알림이 이만큼 안 오면 끝난 것으로 본다. 읽지 못한 청크도 이만큼 뒤에 다시 시도한다. */
    private static final long WAIT_NANOS = TimeUnit.SECONDS.toNanos(60);
    private static final long RESCAN_NANOS = TimeUnit.SECONDS.toNanos(10);
    private static final int SCAN_LIMIT = 4096;
    /** 단계가 바뀐 뒤, 옛 단계로 화면에 올리던 DH 작업이 끝날 때까지 기다리는 시간. */
    private static final long RELOAD_DELAY_NANOS = TimeUnit.SECONDS.toNanos(2);

    private enum Outcome { SAVED, UNCHANGED, GENERATED, RETRY }

    private record Result(long pos, Outcome outcome, int session) {
    }

    private record Flight(int stage, long startedAt) {
    }

    private record Job(long pos, int doneStage) {
    }

    private record Found(LongArrayList previews, int session) {
    }

    private static final ConcurrentLinkedQueue<Result> RESULTS = new ConcurrentLinkedQueue<>();
    // 아래 표는 서버 스레드 전용
    private static final Map<Long, Flight> IN_FLIGHT = new HashMap<>();
    private static final Map<Long, Long> RETRY_AT = new HashMap<>();
    private static LongArrayList todo = new LongArrayList();
    private static int todoStage = ChunkStages.UNKNOWN;
    private static long scannedAt;
    /** 월드를 연 뒤 화면의 미리보기가 어느 단계인지 정했는가. */
    private static boolean opened;
    private static int shownStage = ChunkStages.UNKNOWN;
    /** 화면을 다시 올릴 시각, 0 = 할 일 없음. */
    private static long reloadAt;

    private static volatile Found found;

    private static ExecutorService worker;
    private static volatile boolean busy;
    /** 월드가 닫힐 때마다 오른다: 이전 월드의 작업은 멈추고 결과는 버린다. */
    private static volatile int session;
    private static volatile boolean broken;

    private DistantHorizonsCompat() {
    }

    public static void init() {
        try {
            DhApi.events.bind(DhApiChunkModifiedEvent.class, new SavedListener());
            PreviewStages.activate();
        } catch (Throwable error) {
            fail(error);
        }
    }

    /** DH 가 청크의 미리보기를 저장한 뒤 (DH 스레드). */
    public static final class SavedListener extends DhApiChunkModifiedEvent {
        @Override
        public void onChunkModified(DhApiEventParam<EventParam> input) {
            if (input.value.levelWrapper.getWrappedMcObject() instanceof ServerLevel level
                    && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                RESULTS.add(new Result(ChunkPos.asLong(input.value.chunkX, input.value.chunkZ), Outcome.SAVED, session));
            }
        }
    }

    /** 1초마다 (서버 스레드). */
    public static void tick(MinecraftServer server) {
        PreviewStages stages = PreviewStages.get(server);
        long now = System.nanoTime();
        finish(stages, now);
        Stage stage = Apocalypse.generationStage();
        ServerLevel level = server.overworld();
        if (!DhSections.isBroken()) {
            try {
                refresh(server, stage, now);
            } catch (Throwable error) {
                DhSections.fail(error);
            }
        }
        if (broken || stage == null || !SapConfig.dhPreviews() || level.players().isEmpty()) {
            return;
        }
        List<ChunkPos> centers = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            centers.add(player.chunkPosition());
        }
        if (!DhSections.isBroken()) {
            try {
                scan(stages, level, now);
            } catch (Throwable error) {
                DhSections.fail(error);
            }
        }
        if (busy) {
            return;
        }
        if (stage.ordinal() != todoStage || now - scannedAt > RESCAN_NANOS) {
            todoStage = stage.ordinal();
            scannedAt = now;
            RETRY_AT.values().removeIf(time -> time - now <= 0);
            todo = sorted(stages.behind(todoStage, centers, SCAN_LIMIT + RETRY_AT.size()), centers);
        }
        int count = Math.min(SapConfig.dhChunksPerSecond(), MAX_IN_FLIGHT - IN_FLIGHT.size());
        List<Job> jobs = new ArrayList<>();
        while (jobs.size() < count && !todo.isEmpty()) {
            long pos = todo.removeLong(todo.size() - 1);
            int done = stages.stage(pos);
            if (done == ChunkStages.UNKNOWN || done >= todoStage || IN_FLIGHT.containsKey(pos)
                    || RETRY_AT.containsKey(pos)) {
                continue;
            }
            if (level.getChunkSource().hasChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos))) {
                stages.set(pos, ChunkStages.UNKNOWN);
                continue;
            }
            IN_FLIGHT.put(pos, new Flight(todoStage, now));
            jobs.add(new Job(pos, done));
        }
        if (jobs.isEmpty()) {
            return;
        }
        int current = session;
        start(() -> run(level, stage, jobs, current), current);
    }

    /** 단계가 바뀌었으면 화면의 미리보기를 다시 올리게 한다 (단계는 올릴 때 입혀진다). */
    private static void refresh(MinecraftServer server, Stage stage, long now) {
        int shown = stage == null || !SapConfig.dhPreviews() ? ChunkStages.UNKNOWN : stage.ordinal();
        if (!opened || shown != shownStage) {
            // 월드를 막 열었으면 처음부터 지금 단계로 올라간다
            reloadAt = opened ? now + RELOAD_DELAY_NANOS : 0;
            opened = true;
            shownStage = shown;
        }
        if (reloadAt != 0 && now - reloadAt >= 0) {
            IDhApiLevelWrapper wrapper = wrapper(server.overworld());
            if (wrapper != null && DhSections.reload(wrapper)) {
                reloadAt = 0;
            }
        }
    }

    /** 이 기능 이전에 청크로 만들어진, 기록이 없는 미리보기를 월드마다 한 번 찾아 기록한다. */
    private static void scan(PreviewStages stages, ServerLevel level, long now) {
        if (stages.isScanned()) {
            return;
        }
        Found ready = found;
        if (ready != null) {
            found = null;
            if (ready.session() == session) {
                for (long pos : ready.previews()) {
                    // 기록이 없으면 바닐라 모습으로 보고 고친다
                    if (stages.stage(pos) == ChunkStages.UNKNOWN) {
                        stages.set(pos, Stage.GRACE.ordinal());
                    }
                }
                stages.setScanned();
                scannedAt = now - RESCAN_NANOS - 1;
            }
        } else if (!busy) {
            int current = session;
            start(() -> find(level, current), current);
        }
    }

    /** 전용 스레드에서 실행한다. 끝날 때까지 busy. */
    private static void start(Runnable task, int current) {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "SolarApocalypsePlus DH previews");
                thread.setDaemon(true);
                thread.setPriority(Thread.MIN_PRIORITY);
                return thread;
            });
        }
        busy = true;
        worker.execute(() -> {
            try {
                task.run();
            } catch (Throwable error) {
                // 월드가 닫히는 중이면 DH 가 먼저 닫힌 것
                if (session == current) {
                    fail(error);
                }
            } finally {
                busy = false;
            }
        });
    }

    /** 월드를 닫기 시작할 때: 남은 작업을 멈추고, 저장된 것까지 기록한다. */
    public static void stop(MinecraftServer server) {
        finish(PreviewStages.get(server), System.nanoTime());
        session++;
        IN_FLIGHT.clear();
        RETRY_AT.clear();
        todo.clear();
        todoStage = ChunkStages.UNKNOWN;
        opened = false;
        reloadAt = 0;
        found = null;
    }

    /** 끝난 작업을 표에 반영한다. */
    private static void finish(PreviewStages stages, long now) {
        Result result;
        while ((result = RESULTS.poll()) != null) {
            Flight flight = result.session() == session ? IN_FLIGHT.remove(result.pos()) : null;
            if (flight == null) {
                continue;
            }
            switch (result.outcome()) {
                case SAVED, UNCHANGED -> markDone(stages, result.pos(), flight.stage());
                case GENERATED -> stages.set(result.pos(), ChunkStages.UNKNOWN);
                case RETRY -> RETRY_AT.put(result.pos(), now + WAIT_NANOS);
            }
        }
        IN_FLIGHT.entrySet().removeIf(entry -> {
            if (busy || now - entry.getValue().startedAt() < WAIT_NANOS) {
                return false;
            }
            markDone(stages, entry.getKey(), entry.getValue().stage());
            return true;
        });
    }

    /** 그 사이 실제로 생성되어 기록이 지워진 청크는 그대로 둔다. */
    private static void markDone(PreviewStages stages, long pos, int stage) {
        if (stages.stage(pos) != ChunkStages.UNKNOWN) {
            stages.set(pos, stage);
        }
    }

    /** 가까운 것이 끝에 오게 정렬한다. 같은 DH 구역(4x4 청크)끼리 모아 읽기를 줄인다. */
    private static LongArrayList sorted(LongArrayList found, List<ChunkPos> centers) {
        long[] keys = new long[found.size()];
        for (int i = 0; i < keys.length; i++) {
            int x = (ChunkPos.getX(found.getLong(i)) >> 2 << 2) + 2;
            int z = (ChunkPos.getZ(found.getLong(i)) >> 2 << 2) + 2;
            long distance = Math.min(PreviewStages.distance(x, z, centers), Integer.MAX_VALUE);
            keys[i] = distance << 32 | i;
        }
        Arrays.sort(keys);
        LongArrayList result = new LongArrayList(keys.length);
        for (int i = keys.length - 1; i >= 0; i--) {
            result.add(found.getLong((int) keys[i]));
        }
        return result;
    }

    // ---- 전용 스레드 ----

    private static void run(ServerLevel level, Stage stage, List<Job> jobs, int current) {
        IDhApiLevelWrapper wrapper = wrapper(level);
        try (IDhApiTerrainDataCache cache = wrapper == null ? null : DhApi.Delayed.terrainRepo.createSoftCache()) {
            for (Job job : jobs) {
                if (session != current) {
                    return;
                }
                Outcome outcome = Outcome.RETRY;
                try {
                    if (wrapper != null) {
                        outcome = rewrite(level, wrapper, cache, new ChunkPos(job.pos()), stage, job.doneStage());
                    }
                } finally {
                    // SAVED 는 DH 가 저장했을 때 SavedListener 가 알린다
                    if (outcome != Outcome.SAVED) {
                        RESULTS.add(new Result(job.pos(), outcome, current));
                    }
                }
            }
        }
    }

    /** 기록이 없는 미리보기를 찾는다. DH 가 준비되지 않았으면 다음 틱에 다시 한다. */
    private static void find(ServerLevel level, int current) {
        IDhApiLevelWrapper wrapper = wrapper(level);
        if (wrapper == null) {
            return;
        }
        Map<Path, Boolean> regions = new HashMap<>();
        try {
            LongArrayList previews = DhSections.findPreviews(wrapper, pos -> PreviewStages.isReal(pos)
                    || level.getChunkSource().hasChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos))
                    || savedState(level, new ChunkPos(pos), regions) != null, () -> session != current);
            if (previews != null) {
                found = new Found(previews, current);
            }
        } catch (Throwable error) {
            if (session == current) {
                DhSections.fail(error);
            }
        }
    }

    private static IDhApiLevelWrapper wrapper(ServerLevel level) {
        if (DhApi.Delayed.worldProxy == null || DhApi.Delayed.terrainRepo == null
                || !DhApi.Delayed.worldProxy.worldLoaded() || DhApi.Delayed.worldProxy.getReadOnly()) {
            return null;
        }
        for (IDhApiLevelWrapper wrapper : DhApi.Delayed.worldProxy.getAllLoadedLevelWrappers()) {
            if (wrapper.getWrappedMcObject() == level) {
                return wrapper;
            }
        }
        return null;
    }

    private static Outcome rewrite(ServerLevel level, IDhApiLevelWrapper wrapper, IDhApiTerrainDataCache cache,
                                   ChunkPos pos, Stage stage, int doneStage) {
        Outcome saved = savedState(level, pos, new HashMap<>());
        if (saved != null) {
            return saved;
        }
        DhApiResult<DhApiTerrainDataPoint[][][]> read =
                DhApi.Delayed.terrainRepo.getAllTerrainDataAtChunkPos(wrapper, pos.x, pos.z, cache);
        if (!read.success || read.payload == null) {
            return Outcome.RETRY;
        }
        List<PreviewChunk.Run>[] columns = columns(read.payload);
        if (columns == null) {
            return Outcome.RETRY;
        }
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        PreviewChunk chunk = new PreviewChunk(pos, level, biomes, columns);
        if (!chunk.advance(stage, doneStage)) {
            return Outcome.UNCHANGED;
        }
        boolean accepted = DhApi.Delayed.terrainRepo
                .overwriteChunkDataAsync(wrapper, new Object[]{chunk, level}).success;
        return accepted ? Outcome.SAVED : Outcome.RETRY;
    }

    /**
     * 월드 파일에 완성된 청크가 있으면 GENERATED, 확인하지 못하면 RETRY, 없으면 null.
     *
     * @param regions 리전 파일이 있는지 이미 확인한 것
     */
    private static Outcome savedState(ServerLevel level, ChunkPos pos, Map<Path, Boolean> regions) {
        // 없는 리전 파일을 읽으려 하면 빈 파일이 생기므로 먼저 확인한다
        Path region = DimensionType.getStorageFolder(level.dimension(),
                        level.getServer().getWorldPath(LevelResource.ROOT))
                .resolve("region").resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
        if (!regions.computeIfAbsent(region, Files::exists)) {
            return null;
        }
        CollectFields visitor = new CollectFields(new FieldSelector(StringTag.TYPE, "Status"));
        try {
            level.getChunkSource().chunkScanner().scanChunk(pos, visitor).get(10, TimeUnit.SECONDS);
        } catch (Exception error) {
            return Outcome.RETRY;
        }
        return visitor.getResult() instanceof CompoundTag tag && tag.contains("Status")
                && ChunkStatus.byName(tag.getString("Status")).getChunkType() == ChunkStatus.ChunkType.LEVELCHUNK
                ? Outcome.GENERATED : null;
    }

    /** 미리보기 자료를 열마다 블록 목록으로. 빠진 열이 있으면 null. */
    @SuppressWarnings("unchecked")
    private static List<PreviewChunk.Run>[] columns(DhApiTerrainDataPoint[][][] data) {
        List<PreviewChunk.Run>[] columns = new List[256];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                List<PreviewChunk.Run> column = new ArrayList<>();
                for (DhApiTerrainDataPoint point : data[x][z]) {
                    PreviewChunk.Run run = DhSections.run(point, 0);
                    if (run != null) {
                        column.add(run);
                    }
                }
                if (column.isEmpty()) {
                    return null;
                }
                columns[x * 16 + z] = column;
            }
        }
        return columns;
    }

    /** 맞지 않는 DH 버전 등: 한 번 알리고 이 연동만 끈다. */
    private static void fail(Throwable error) {
        if (!broken) {
            broken = true;
            SolarApocalypsePlus.LOGGER.error("Distant Horizons preview update stopped, everything else keeps working", error);
        }
    }
}
