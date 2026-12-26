package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkType;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.apache.commons.lang3.ArrayUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Distant Horizons 연동 (44-3, 44-4): 먼 거리 미리보기를 지금 단계의 모습으로 보여 준다.
 * 미리보기는 바닐라 모습으로 저장해 두고 화면에 올릴 때 단계를 입히며 (DhSections), 단계가 바뀌면 화면만 다시 올린다.
 * DH 가 있을 때만 로드되는 선택 연동. 플레이어가 머문 실제 청크의 미리보기는 건드리지 않는다.
 */
public final class DistantHorizonsCompat {
    /** 단계가 바뀐 뒤, 옛 단계로 화면에 올리던 DH 작업이 끝날 때까지 기다리는 시간. */
    private static final long RELOAD_DELAY_NANOS = TimeUnit.SECONDS.toNanos(2);

    /** @param reals 가면 따라잡힐 실제 청크 → 저장된 단계 */
    private record Found(LongArrayList previews, Map<Long, Integer> reals, int session) {
    }

    // 서버 스레드 전용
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

    private DistantHorizonsCompat() {
    }

    public static void init() {
        try {
            PreviewStages.activate(DistantHorizonsCompat::stagedOnScreen);
        } catch (Throwable error) {
            SolarApocalypsePlus.LOGGER.error("Distant Horizons compatibility is off, everything else keeps working", error);
        }
    }

    /** 화면이 서버와 같은 게임에 있을 때만. 전용 서버는 지금 단계를 입힌 채 만들어 보낸다. */
    private static boolean stagedOnScreen() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return !DhSections.isBroken() && SapConfig.dhPreviews() && server != null && !server.isDedicatedServer();
    }

    /** 1초마다 (서버 스레드). */
    public static void tick(MinecraftServer server) {
        PreviewStages stages = PreviewStages.get(server);
        if (DhSections.isBroken()) {
            return;
        }
        long now = System.nanoTime();
        Stage stage = Apocalypse.generationStage();
        try {
            refresh(server, stage, now);
            if (stage != null && SapConfig.dhPreviews()) {
                scan(stages, server.overworld(), now);
            }
        } catch (Throwable error) {
            DhSections.fail(error);
        }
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
        IDhApiLevelWrapper wrapper = wrapper(server.overworld());
        if (wrapper != null) {
            PreviewStages.askUnsaved(pos -> DhSections.isQueued(wrapper, pos),
                    pos -> save(server.overworld(), wrapper, pos));
        }
        if (reloadAt != 0 && now - reloadAt >= 0 && wrapper != null && DhSections.reload(wrapper)) {
            reloadAt = 0;
        }
        // 실제 청크의 모습으로 저장된 직후 기록이 바뀌기 전에 올라간 구역이 있을 수 있다
        Set<Long> sections = new HashSet<>();
        Long pos;
        while ((pos = PreviewStages.pollReplaced()) != null) {
            if (wrapper != null && sections.add(ChunkPos.asLong(ChunkPos.getX(pos) >> 2, ChunkPos.getZ(pos) >> 2))) {
                DhSections.reload(wrapper, pos);
            }
        }
    }

    /** 실제 청크의 지금 모습을 미리보기로 저장하게 한다. 로드돼 있지 않으면 false. */
    private static boolean save(ServerLevel level, IDhApiLevelWrapper wrapper, long pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(pos), ChunkPos.getZ(pos));
        if (chunk == null) {
            return false;
        }
        DhApi.Delayed.terrainRepo.overwriteChunkDataAsync(wrapper, new Object[]{chunk, level});
        return true;
    }

    /**
     * DH 가 미리보기를 만들려고 읽은 청크 파일이 완성된 청크인가 (DH 스레드).
     * 바닐라는 실제 청크 바깥에 나무·눈이 없는 만들다 만 청크를 저장해 두는데, DH 는 구분하지 않고 완성된 것으로 읽는다.
     */
    public static boolean isComplete(CompoundTag chunk) {
        ChunkStatus status = ChunkStatus.byName(chunk.getString("Status"));
        return !chunk.contains("Status") || status.getChunkType() == ChunkType.LEVELCHUNK;
    }

    /** 이 기능 이전에 청크로 만들어진, 기록이 없는 미리보기와 실제 청크를 월드마다 한 번 찾아 기록한다. */
    private static void scan(PreviewStages stages, ServerLevel level, long now) {
        if (stages.isScanned()) {
            return;
        }
        Found ready = found;
        if (ready != null) {
            found = null;
            if (ready.session() == session) {
                for (long pos : ready.previews()) {
                    // 기록이 없으면 바닐라 모습으로 본다
                    if (PreviewStages.recorded(pos) == ChunkStages.UNKNOWN) {
                        PreviewStages.record(new ChunkPos(pos), Stage.GRACE.ordinal());
                    }
                }
                // 예전 판은 실제 청크의 기록을 지웠으므로 청크 파일의 단계로 되살린다
                ready.reals().forEach((pos, stage) -> {
                    if (PreviewStages.recorded(pos) == ChunkStages.UNKNOWN) {
                        PreviewStages.record(new ChunkPos(pos), stage);
                    }
                });
                stages.setScanned();
                if (!ready.previews().isEmpty() || !ready.reals().isEmpty()) {
                    reloadAt = now;
                }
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
                    DhSections.fail(error);
                }
            } finally {
                busy = false;
            }
        });
    }

    /** 월드를 닫기 시작할 때: 남은 작업을 멈추고, 밀린 기록을 표에 반영한다. */
    public static void stop(MinecraftServer server) {
        PreviewStages.get(server);
        session++;
        opened = false;
        reloadAt = 0;
        found = null;
        DhStageCache.clear();
    }

    // ---- 전용 스레드 ----

    /** 기록이 없는 미리보기를 찾는다. DH 가 준비되지 않았으면 다음 틱에 다시 한다. */
    private static void find(ServerLevel level, int current) {
        IDhApiLevelWrapper wrapper = wrapper(level);
        if (wrapper == null) {
            return;
        }
        Map<Path, Boolean> regions = new HashMap<>();
        Map<Long, Integer> reals = new HashMap<>();
        try {
            LongArrayList previews = DhSections.findPreviews(wrapper, pos -> PreviewStages.isReal(pos)
                    || level.getChunkSource().hasChunk(ChunkPos.getX(pos), ChunkPos.getZ(pos))
                    || isSaved(level, new ChunkPos(pos), regions, reals), () -> session != current);
            if (previews != null) {
                found = new Found(previews, reals, current);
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

    /**
     * 월드 파일에 완성된 청크가 있는가. 확인하지 못하면 있는 것으로 본다.
     *
     * @param regions 리전 파일이 있는지 이미 확인한 것
     * @param reals   가면 따라잡힐 완성된 청크면 여기에 단계를 더한다
     */
    private static boolean isSaved(ServerLevel level, ChunkPos pos, Map<Path, Boolean> regions,
                                   Map<Long, Integer> reals) {
        // 없는 리전 파일을 읽으려 하면 빈 파일이 생기므로 먼저 확인한다
        Path region = DimensionType.getStorageFolder(level.dimension(),
                        level.getServer().getWorldPath(LevelResource.ROOT))
                .resolve("region").resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
        if (!regions.computeIfAbsent(region, Files::exists)) {
            return false;
        }
        CollectFields visitor = new CollectFields(ArrayUtils.add(ChunkStages.savedFields(),
                new FieldSelector(StringTag.TYPE, "Status")));
        try {
            level.getChunkSource().chunkScanner().scanChunk(pos, visitor).get(10, TimeUnit.SECONDS);
        } catch (Exception error) {
            return true;
        }
        if (!(visitor.getResult() instanceof CompoundTag tag) || !tag.contains("Status") || !isComplete(tag)) {
            return false;
        }
        int stage = ChunkStages.savedStage(tag);
        if (stage != ChunkStages.UNKNOWN) {
            reals.put(pos.toLong(), stage);
        }
        return true;
    }
}
