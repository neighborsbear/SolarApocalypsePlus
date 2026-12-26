package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewChunk;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataSourceProviderV2;
import com.seibel.distanthorizons.core.level.DhClientServerLevel;
import com.seibel.distanthorizons.core.level.IDhLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;

/**
 * Distant Horizons 연동 중 공개 API 에 없는 부분 (44-3, DH 3.4.1 기준). DH 버전이 바뀌면 여기만 깨질 수 있고,
 * 깨지면 한 번 알리고 이 부분만 꺼진다.
 * DH 는 미리보기를 구역(64x64 열)으로 저장한다. 가장 자세한 구역은 청크 4x4 이고, 거친 구역은 열 하나가 여러 블록이다.
 */
public final class DhSections {
    /** 가장 자세한 구역 한 변의 청크 수. */
    private static final int CHUNKS = 4;

    /** 바꾸지 않는 열 (자료가 없거나, 실제 청크이거나, 이미 이 단계). */
    private static final int SKIP = -2;

    private static volatile boolean broken;
    private static final AtomicInteger APPLIED = new AtomicInteger();
    private static final AtomicLong NANOS = new AtomicLong();

    private DhSections() {
    }

    public static boolean isBroken() {
        return broken;
    }

    static void fail(Throwable error) {
        if (!broken) {
            broken = true;
            SolarApocalypsePlus.LOGGER.error("This Distant Horizons version is not fully supported: "
                    + "distant previews may show another stage, everything else keeps working", error);
        }
    }

    // ---- 화면에 올릴 때 단계 적용 (DH 스레드) ----

    /**
     * DH 가 저장된 구역을 화면용 자료로 바꾸기 직전. data 는 그때마다 새로 읽은 사본이라 저장된 자료는 바뀌지 않는다.
     * 대충 그린 열과, 청크로 만들었지만 월드에는 없는 열(PreviewStages 기록)만 바꾼다. 실제 청크의 모습은 그대로 둔다.
     * 지형과 설정이 서버에 있어 싱글플레이에서만 한다.
     */
    public static void beforeRender(FullDataSourceV2 data, IClientLevelWrapper client) {
        if (broken || data == null || client == null) {
            return;
        }
        try {
            Stage stage = Apocalypse.generationStage();
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (stage == null || server == null || !SapConfig.dhPreviews() || !PreviewChunk.changes(stage)
                    || !(client.getWrappedMcObject() instanceof Level level) || level.dimension() != Level.OVERWORLD) {
                return;
            }
            long start = System.nanoTime();
            applyStage(server.overworld(), client, data, stage);
            measure(System.nanoTime() - start);
        } catch (Throwable error) {
            fail(error);
        }
    }

    private static void measure(long nanos) {
        long total = NANOS.addAndGet(nanos);
        int count = APPLIED.incrementAndGet();
        if (count % 1000 == 0) {
            SolarApocalypsePlus.LOGGER.debug("Distant previews: stage applied {} times, {} ms each on average",
                    count, total / count / 1000 / 1000.0);
        }
    }

    private static FullDataSourceProviderV2 provider(IDhApiLevelWrapper wrapper) {
        IDhLevel level = wrapper instanceof ILevelWrapper internal ? internal.getDhLevel() : null;
        return level == null ? null : level.getFullDataProvider();
    }

    private static void applyStage(ServerLevel level, IDhApiLevelWrapper wrapper, FullDataSourceV2 data, Stage stage) {
        long section = data.getPos();
        int detail = DhSectionPos.getDetailLevel(section) - DhSectionPos.SECTION_MINIMUM_DETAIL_LEVEL;
        int width = data.getWidthInDataColumns() / 16;
        int[][] done = new int[width * width][];
        boolean any = false;
        for (int tile = 0; tile < done.length; tile++) {
            done[tile] = doneStages(data, stage, section, detail, tile / width * 16, tile % width * 16);
            any |= done[tile] != null;
        }
        if (any) {
            DhStageCache cache = new DhStageCache(data, stage.ordinal());
            cache.section(done, () -> compute(level, wrapper, data, stage, done, cache));
        }
    }

    private static void compute(ServerLevel level, IDhApiLevelWrapper wrapper, FullDataSourceV2 data, Stage stage,
                                int[][] done, DhStageCache cache) {
        long section = data.getPos();
        int detail = DhSectionPos.getDetailLevel(section) - DhSectionPos.SECTION_MINIMUM_DETAIL_LEVEL;
        int width = data.getWidthInDataColumns() / 16;
        // 겉흙 두께는 이웃 청크도 보므로, 열을 바꾸기 전에 모두 읽어 둔다
        Columns columns = new Columns(data, done, level.getMinBuildHeight());
        for (int tile = 0; tile < done.length; tile++) {
            int[] stages = done[tile];
            if (stages != null) {
                int baseX = tile / width * 16;
                int baseZ = tile % width * 16;
                int[] soilDepths = columns.soilDepths(baseX, baseZ);
                cache.tile(tile, baseX, baseZ, stages, soilDepths, () -> applyStage(level, wrapper, data, stage,
                        section, detail, baseX, baseZ, stages, columns, soilDepths));
            }
        }
    }

    /** 구역의 원래 열 [x * width + z]. */
    private static final class Columns {
        final int width;
        final List<DhApiTerrainDataPoint>[] points;
        final List<PreviewChunk.Run>[] runs;
        final int[] soilDepths;
        final Map<Holder<Biome>, IDhApiBiomeWrapper> biomes = new IdentityHashMap<>();

        @SuppressWarnings("unchecked")
        Columns(FullDataSourceV2 data, int[][] done, int minY) {
            width = data.getWidthInDataColumns();
            points = new List[width * width];
            runs = new List[width * width];
            int[] stored = new int[width * width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    int[] stages = done[(x >> 4) * (width / 16) + (z >> 4)];
                    if (stages != null && hasData(data, x, z)) {
                        read(data, x, z, minY);
                    }
                }
            }
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    int[] stages = done[(x >> 4) * (width / 16) + (z >> 4)];
                    // 실제 청크의 겉흙은 이미 닳았을 수 있어 짐작에 쓰지 않는다
                    if (runs[x * width + z] != null && stages[(x & 15) << 4 | z & 15] != SKIP) {
                        stored[x * width + z] = soilDepth(x, z);
                    }
                }
            }
            soilDepths = PreviewChunk.soilDepths(stored, width);
        }

        /** 16x16 열 묶음의 겉흙 두께. */
        int[] soilDepths(int baseX, int baseZ) {
            int[] depths = new int[256];
            for (int i = 0; i < 256; i++) {
                depths[i] = soilDepths[(baseX + (i >> 4)) * width + baseZ + (i & 15)];
            }
            return depths;
        }

        /** 저장된 겉흙 두께, 믿을 수 없으면 0. DH 는 구역 맨 바깥 열에서는 가려진 블록을 지우지 않는다. */
        private int soilDepth(int x, int z) {
            int index = x * width + z;
            int depth = PreviewChunk.storedSoilDepth(runs[index]);
            boolean border = x == 0 || z == 0 || x == width - 1 || z == width - 1;
            return depth == 0 || border || PreviewChunk.keepsHidden(runs[index], Arrays.asList(
                    runs[index - width], runs[index + width], runs[index - 1], runs[index + 1])) ? depth : 0;
        }

        private void read(FullDataSourceV2 data, int x, int z, int minY) {
            int index = x * width + z;
            points[index] = data.getApiDataPointColumn(x, z);
            List<PreviewChunk.Run> column = new ArrayList<>();
            for (DhApiTerrainDataPoint point : points[index]) {
                PreviewChunk.Run run = run(point, minY);
                if (run != null) {
                    column.add(run);
                    biomes.putIfAbsent(run.biome(), point.biomeWrapper);
                }
            }
            if (!column.isEmpty()) {
                runs[index] = column;
            }
        }
    }

    /** 대충 그린 열인가 (장식 단계를 거치지 않은 것). 거친 구역에서 내려받은 것도 대충 그린 것이다. */
    private static boolean isRough(int step) {
        return step == EDhApiWorldGenerationStep.DOWN_SAMPLED.value
                || step > EDhApiWorldGenerationStep.EMPTY.value && step <= EDhApiWorldGenerationStep.SURFACE.value;
    }

    /** 자료가 있는 열인가. 이웃 구역을 볼 때는 맞닿은 가장자리 열만 있다. */
    private static boolean hasData(FullDataSourceV2 data, int x, int z) {
        LongArrayList column = data.getColumnAtRelPos(x, z);
        return column != null && !column.isEmpty() && column.getLong(0) != 0;
    }

    /**
     * 16x16 열마다 이미 입혀져 저장된 단계, 바꾸지 않을 열은 {@link #SKIP}. 바꿀 열이 하나도 없으면 null.
     * 거친 구역은 열 하나를 블록 한 줄로 보고 16x16 열씩 청크 하나처럼 다룬다.
     */
    private static int[] doneStages(FullDataSourceV2 data, Stage stage, long section, int detail, int baseX, int baseZ) {
        int blockX = DhSectionPos.getMinCornerBlockX(section) + (baseX << detail);
        int blockZ = DhSectionPos.getMinCornerBlockZ(section) + (baseZ << detail);
        int[] done = new int[256];
        boolean any = false;
        for (int i = 0; i < 256; i++) {
            int x = baseX + (i >> 4);
            int z = baseZ + (i & 15);
            done[i] = SKIP;
            if (!hasData(data, x, z)) {
                continue;
            }
            int step = data.columnGenerationSteps.getByte(FullDataSourceV2.relativePosToIndex(x, z));
            if (isRough(step)) {
                done[i] = ChunkStages.UNKNOWN;
            } else if (step > EDhApiWorldGenerationStep.SURFACE.value) {
                int recorded = PreviewStages.recorded(ChunkPos.asLong(blockX + ((i >> 4) << detail) >> 4,
                        blockZ + ((i & 15) << detail) >> 4));
                if (recorded == Stage.GRACE.ordinal()) {
                    // 바닐라 모습
                    done[i] = ChunkStages.UNKNOWN;
                } else if (recorded != ChunkStages.UNKNOWN && recorded < stage.ordinal()) {
                    done[i] = recorded;
                }
            }
            any |= done[i] != SKIP;
        }
        return any ? done : null;
    }

    private static void applyStage(ServerLevel level, IDhApiLevelWrapper wrapper, FullDataSourceV2 data, Stage stage,
                                   long section, int detail, int baseX, int baseZ, int[] done, Columns source,
                                   int[] soilDepths) {
        int blockX = DhSectionPos.getMinCornerBlockX(section) + (baseX << detail);
        int blockZ = DhSectionPos.getMinCornerBlockZ(section) + (baseZ << detail);
        // 저장된 단계(+1)의 비트 모음. 보통 하나뿐이다
        int doneBits = 0;
        // 구역 자료의 높이는 월드 바닥이 0
        int minY = level.getMinBuildHeight();
        @SuppressWarnings("unchecked")
        List<PreviewChunk.Run>[] columns = new List[256];
        @SuppressWarnings("unchecked")
        List<DhApiTerrainDataPoint>[] originals = new List[256];
        for (int i = 0; i < 256; i++) {
            int index = (baseX + (i >> 4)) * source.width + baseZ + (i & 15);
            originals[i] = source.points[index];
            columns[i] = source.runs[index];
            if (done[i] != SKIP) {
                doneBits |= 1 << done[i] + 1;
            }
        }
        if (!fillMissing(columns)) {
            return;
        }
        Registry<Biome> registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        Map<BlockState, IDhApiBlockStateWrapper> blocks = new IdentityHashMap<>();
        for (int doneStage = ChunkStages.UNKNOWN; doneStage < stage.ordinal(); doneStage++) {
            if ((doneBits & 1 << doneStage + 1) == 0) {
                continue;
            }
            PreviewChunk chunk = new PreviewChunk(new ChunkPos(blockX >> 4, blockZ >> 4), level, registry, columns,
                    soilDepths);
            if (!chunk.advance(stage, doneStage)) {
                continue;
            }
            for (int i = 0; i < 256; i++) {
                if (done[i] != doneStage) {
                    continue;
                }
                int x = baseX + (i >> 4);
                int z = baseZ + (i & 15);
                int step = data.columnGenerationSteps.getByte(FullDataSourceV2.relativePosToIndex(x, z));
                data.setApiDataPointColumn(x, z, isRough(step) ? EDhApiWorldGenerationStep.SURFACE
                                : EDhApiWorldGenerationStep.fromValue(step),
                        points(chunk.runs(i >> 4, i & 15, columns[i]), originals[i], minY, wrapper, blocks, source.biomes));
            }
        }
    }

    /**
     * 바뀐 열을 DH 자료로. 하늘빛은 위에서부터 다시 세고(물·잎은 두께만큼 어두워진다),
     * 빛이 막힌 곳 아래(동굴, 처마 밑)는 원래 값을 그대로 쓴다.
     */
    private static List<DhApiTerrainDataPoint> points(List<PreviewChunk.Run> runs, List<DhApiTerrainDataPoint> original,
                                                      int minY, IDhApiLevelWrapper wrapper,
                                                      Map<BlockState, IDhApiBlockStateWrapper> blocks,
                                                      Map<Holder<Biome>, IDhApiBiomeWrapper> biomes) {
        List<DhApiTerrainDataPoint> points = new ArrayList<>(runs.size());
        int sky = 15;
        for (PreviewChunk.Run run : runs) {
            BlockState state = run.state();
            IDhApiBlockStateWrapper block = blocks.computeIfAbsent(state, key -> key.isAir()
                    ? DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper()
                    : DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[]{key}, wrapper));
            DhApiTerrainDataPoint before = pointAt(original, run.top() - 1 - minY);
            int light = state.getLightEmission();
            int skyLight = sky;
            if (before != null) {
                light = Math.max(light, before.blockLightLevel);
                skyLight = Math.max(sky, before.skyLightLevel);
            }
            points.add(DhApiTerrainDataPoint.create((byte) 0, light, skyLight,
                    run.bottom() - minY, run.top() - minY, block, biomes.get(run.biome())));
            sky = Math.max(0, sky - state.getLightBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                    * (run.top() - run.bottom()));
        }
        return points;
    }

    private static DhApiTerrainDataPoint pointAt(List<DhApiTerrainDataPoint> column, int y) {
        for (DhApiTerrainDataPoint point : column) {
            if (point != null && y >= point.bottomYBlockPos && y < point.topYBlockPos) {
                return point;
            }
        }
        return null;
    }

    /** 자료가 없는 열을 같은 줄의 가장자리 열로 채운다: 비워 두면 옆이 트인 것으로 보고 다르게 변한다. 하나도 없으면 false. */
    private static boolean fillMissing(List<PreviewChunk.Run>[] columns) {
        List<PreviewChunk.Run> any = null;
        for (List<PreviewChunk.Run> column : columns) {
            any = any == null ? column : any;
        }
        if (any == null) {
            return false;
        }
        List<PreviewChunk.Run>[] original = columns.clone();
        for (int i = 0; i < 256; i++) {
            for (int edge : new int[]{i & 15, 240 | i & 15, i & 240, i | 15}) {
                if (columns[i] == null) {
                    columns[i] = original[edge];
                }
            }
            if (columns[i] == null) {
                columns[i] = any;
            }
        }
        return true;
    }

    /** 미리보기 자료 하나를 블록 목록의 한 줄로. 쓸 수 없으면 null. */
    @SuppressWarnings("unchecked")
    static PreviewChunk.Run run(DhApiTerrainDataPoint point, int offsetY) {
        if (point == null || point.biomeWrapper == null
                || !(point.biomeWrapper.getWrappedMcObject() instanceof Holder<?> biome)) {
            return null;
        }
        // 공기는 래퍼 안이 비어 있다
        BlockState state = point.blockStateWrapper != null
                && point.blockStateWrapper.getWrappedMcObject() instanceof BlockState block
                ? block : Blocks.AIR.defaultBlockState();
        return new PreviewChunk.Run(point.bottomYBlockPos + offsetY, point.topYBlockPos + offsetY, state,
                (Holder<Biome>) biome);
    }

    /**
     * 화면의 구역을 모두 저장된 자료에서 다시 올리게 한다. DH 는 가까운 구역부터 올리고, 그때까지 옛 모습이 보인다.
     *
     * @return DH 가 아직 준비되지 않았으면 false
     */
    static boolean reload(IDhApiLevelWrapper wrapper) {
        IDhLevel level = wrapper instanceof ILevelWrapper internal ? internal.getDhLevel() : null;
        if (level instanceof DhClientServerLevel both) {
            both.clearRenderCache(false);
        }
        return level != null;
    }

    /** 이 청크가 DH 의 저장 대기열에 있는가. 있으면 DH 는 새 저장 요청을 버린다. */
    static boolean isQueued(IDhApiLevelWrapper wrapper, long chunk) {
        return wrapper instanceof ILevelWrapper internal && SharedApi.isChunkAtChunkPosAlreadyUpdating(internal,
                ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
    }

    /** 이 청크가 든 구역을 다시 올리게 한다 (서버 스레드). */
    static void reload(IDhApiLevelWrapper wrapper, long chunk) {
        IDhLevel level = wrapper instanceof ILevelWrapper internal ? internal.getDhLevel() : null;
        if (level instanceof DhClientServerLevel both) {
            both.clientside.reloadPos(DhSectionPos.encode(DhSectionPos.SECTION_MINIMUM_DETAIL_LEVEL,
                    Math.floorDiv(ChunkPos.getX(chunk), CHUNKS), Math.floorDiv(ChunkPos.getZ(chunk), CHUNKS)));
        }
    }

    // ---- 청크로 만들어진 미리보기 찾기 ----

    /**
     * 청크로 만들어졌지만 월드에는 없는 미리보기 청크를 모은다 (전용 스레드). 기록이 없으면 단계를 입히지 않으므로 찾아 둔다.
     *
     * @param real      실제로 생성된 청크인가 (확인하지 못해도 true)
     * @param cancelled 월드가 닫히는 중인가
     * @return 중간에 멈췄거나 DH 가 준비되지 않았으면 null
     */
    static LongArrayList findPreviews(IDhApiLevelWrapper wrapper, LongPredicate real, BooleanSupplier cancelled) {
        FullDataSourceProviderV2 provider = provider(wrapper);
        if (provider == null) {
            return null;
        }
        LongArrayList previews = new LongArrayList();
        ByteArrayList steps = new ByteArrayList();
        LongArrayList sections = provider.repo.getAllPositions();
        for (int i = 0; i < sections.size(); i++) {
            if (cancelled.getAsBoolean()) {
                return null;
            }
            long section = sections.getLong(i);
            if (DhSectionPos.getDetailLevel(section) != DhSectionPos.SECTION_MINIMUM_DETAIL_LEVEL) {
                continue;
            }
            steps.clear();
            provider.repo.getColumnGenerationStepForPos(section, steps);
            if (!steps.isEmpty()) {
                addPreviews(section, steps, real, previews);
            }
        }
        return previews;
    }

    private static void addPreviews(long section, ByteArrayList steps, LongPredicate real, LongArrayList previews) {
        int x = DhSectionPos.getMinCornerBlockX(section) >> 4;
        int z = DhSectionPos.getMinCornerBlockZ(section) >> 4;
        for (int i = 0; i < CHUNKS * CHUNKS; i++) {
            int chunkX = i / CHUNKS;
            int chunkZ = i % CHUNKS;
            int step = steps.getByte(FullDataSourceV2.relativePosToIndex(chunkX * 16, chunkZ * 16));
            long pos = ChunkPos.asLong(x + chunkX, z + chunkZ);
            if (step > EDhApiWorldGenerationStep.SURFACE.value && !real.test(pos)) {
                previews.add(pos);
            }
        }
    }

    /**
     * DH 는 바뀐 청크가 많이 밀려 있으면 먼 곳을 만들지 않는데, 후반 단계에서는 블록이 계속 변해 늘 밀려 있다.
     * 우리 세계가 변하는 동안은 그것과 상관없이 먼 곳을 만들게 한다.
     */
    public static boolean ignoreChunkUpdates() {
        return !broken && Apocalypse.generationStage() != null && SapConfig.dhPreviews();
    }

    /**
     * DH 는 틱 평균이 25ms 를 넘거나 50ms 넘는 틱이 섞이면 먼 곳 만들기를 멈추는데, 블록이 계속 변하면 늘 그렇다.
     * 우리 세계가 변하는 동안은 최근 100틱의 평균이 설정값보다 짧으면 계속 만들게 한다 (어느 스레드든).
     */
    public static boolean serverCanKeepUp() {
        if (!ignoreChunkUpdates()) {
            return false;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return false;
        }
        long total = 0;
        long[] times = server.getTickTimesNanos();
        for (long nanos : times) {
            total += nanos;
        }
        return total / times.length < SapConfig.dhMaxTickMillis() * 1_000_000L;
    }
}
