package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Clump;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import com.neighborsbear.solarapocalypseplus.world.block.SteamBlock;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 물 증발. 바닐라 무한 물 규칙과 흐름 때문에 사슬과 따로 처리한다.
 * - 물에 잠김 속성이 있는 블록(계단, 담장, 산호 부채 등): 물만 뺀다
 * - 물 블록(수원·흐르는 물), #water/evaporates (켈프, 해초, 거품 기둥): 옆이나 위에 물이 남아 있으면 증기, 아니면 공기
 * - 그 밖에 물이 든 블록(다른 모드)은 모르는 블록을 지우지 않도록 그대로 둔다
 * 증기는 물이 흘러들 수 없는 보이지 않는 블록이라, 남은 물이 빈자리로 흐르며 연쇄로 퍼지는 것(렉)을 막는다.
 * 지울 때는 이웃 갱신과 모양 갱신을 모두 끈다. 모양 갱신이 가면 옆 물 블록이 흐름 계산을 예약한다.
 * 증발한 자리 위의 #water/floats (수련잎 등)는 함께 지우고,
 * 증발한 자리와 이웃의 #water/dries_out (살아 있는 산호)는 죽음 검사를 예약한다.
 * 햇빛이 드는 곳에서는 무한 물 수원 생성도 막는다 (blocksSource).
 * 바이옴 태그 #water/late_evaporation (바다, 해변) 의 물은 lateEvaporation 이 켜진 단계(기본 3단계)부터 증발한다.
 * 시작 높이는 사슬과 따로 둔다 (2단계 사슬은 Y 63 부터지만, 해수면 Y 62 의 호수·강도 증발해야 하므로).
 * 즉시 증발 높이(instantMinY, 3단계 해수면 Y 63 부터 단계마다 내려감) 이상의 물은 지하 포함 모두 바로 사라진다.
 * floatingInstant 단계(기본 4단계부터)에는 증발할 수 있는 물 중 바로 아래가 비어 있는(공기·증기) 떠 있는 물이 바로 증발한다.
 * flowingInstant 단계(기본 4단계부터)에는 햇빛이 드는 흐르는 물이 바로 증발한다:
 * 새로 흘러 놓인 물은 이웃 알림 이벤트에서 위치를 모았다가(queueFlowing) 틱 끝에 처리하고(processPending),
 * 이미 있던 흐르는 물은 무작위 검사에서 만나면 바로 처리한다.
 * 확률 증발은 크기별(1×1×1, 3×3×3, 5×5×5)로 따로 굴려, 큰 것부터 처음 당첨된 크기 하나로 뭉텅이째 증발한다.
 * 높은 곳의 물일수록 확률이 커진다 (heightBonus).
 * 설정 값은 volatile 스냅샷이라 월드 생성 스레드에서도 읽을 수 있다. 틱당 한도(budget)는 서버 스레드 전용.
 */
public final class WaterEvaporation {
    public static final TagKey<Block> EVAPORATES = tag("water/evaporates");
    public static final TagKey<Block> FLOATS = tag("water/floats");
    public static final TagKey<Block> DRIES_OUT = tag("water/dries_out");
    /** 햇빛 물 전부 증발 때 물과 함께 지우는 블록 (얼음·눈) */
    public static final TagKey<Block> SWEEP_REMOVES = tag("water/sweep_removes");
    /** 늦게(lateEvaporation 단계부터) 증발하는 물의 바이옴 */
    public static final TagKey<Biome> LATE_BIOMES =
            TagKey.create(Registries.BIOME, SolarApocalypsePlus.id("water/late_evaporation"));

    /** 단계별 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    /** 뭉텅이 크기: 1×1×1, 3×3×3, 5×5×5. 확률 배열의 첫 번째 인덱스와 같은 순서 */
    public static final Clump[] CLUMPS = {Clump.ONE, Clump.THREE, Clump.FIVE};
    /** [크기][단계] 증발 확률 */
    public static final double[][] DEFAULT_CHANCE = {
            {0, 0, 0.05, 0.02, 0.01, 0.01, 0.01},   // 1×1×1
            {0, 0, 0, 0.03, 0.02, 0.02, 0.02},      // 3×3×3 (3단계부터, 한 칸보다 자주)
            {0, 0, 0, 0, 0.03, 0.04, 0.04}          // 5×5×5 (4단계부터, 가장 자주)
    };
    public static final double DEFAULT_HEIGHT_BONUS = 0.01;
    public static final int[] DEFAULT_COLUMNS = {0, 0, 1, 1, 2, 2, 3};
    /** 즉시 증발 높이: 3단계 해수면부터 단계마다 내려간다 */
    public static final int[] DEFAULT_INSTANT_MIN_Y = {BlockSampler.OFF, BlockSampler.OFF, BlockSampler.OFF, 63, 32, -16, -32};
    public static final boolean[] DEFAULT_FLOWING_INSTANT = {false, false, false, false, true, true, true};
    public static final boolean[] DEFAULT_FLOATING_INSTANT = {false, false, false, false, true, true, true};
    public static final boolean[] DEFAULT_LATE = {false, false, false, true, true, true, true};
    public static final int[] DEFAULT_MIN_Y = {BlockSampler.OFF, 63, 0, 8, -16, -16, -32};
    public static final int DEFAULT_MAX_PER_TICK = 4096;
    /** 햇빛 물 전부 증발(청크 전체 훑기)을 켜는 단계 기본값: 라스트부터 */
    public static final boolean[] DEFAULT_SUNLIT_SWEEP = {false, false, false, false, false, true, true};
    /** 훑은 청크를 다시 훑기까지 기다리는 틱 */
    public static final int DEFAULT_SWEEP_INTERVAL = 200;
    public static final int DEFAULT_MAX_PENDING = 65536;
    public static final int DEFAULT_TRANSITION_MAX_PER_TICK = 2048;
    public static final int DEFAULT_SUNLIGHT_MIN_SKY_LIGHT = 1;

    /** 바꿀 때 블록 갱신 방식: 클라이언트에만 알리고, 이웃 갱신·모양 갱신은 하지 않는다. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final Direction[] DIRECTIONS = Direction.values();

    private static volatile double[][] chance = copy(DEFAULT_CHANCE);
    private static volatile double heightBonus = DEFAULT_HEIGHT_BONUS;
    private static volatile boolean limitPerTick = false;
    private static volatile int maxPending = DEFAULT_MAX_PENDING;
    private static volatile int transitionMaxPerTick = DEFAULT_TRANSITION_MAX_PER_TICK;
    private static volatile int[] columns = DEFAULT_COLUMNS.clone();
    private static volatile int[] instantMinY = DEFAULT_INSTANT_MIN_Y.clone();
    private static volatile boolean[] flowingInstant = DEFAULT_FLOWING_INSTANT.clone();
    private static volatile boolean[] floatingInstant = DEFAULT_FLOATING_INSTANT.clone();
    private static volatile boolean[] late = DEFAULT_LATE.clone();
    private static volatile int[] minY = DEFAULT_MIN_Y.clone();
    /** 설정값 그대로의 값 (종말 BURN 적용 전) */
    private static volatile int[] configuredMinY = DEFAULT_MIN_Y.clone();
    private static volatile int[] configuredInstantMinY = DEFAULT_INSTANT_MIN_Y.clone();
    /** 종말 BURN: 종말 단계의 물이 월드 바닥까지 즉시 증발 */
    private static volatile boolean doomBurn;
    private static volatile int maxPerTick = DEFAULT_MAX_PER_TICK;
    private static volatile boolean stopInfiniteWater = true;
    private static volatile int sunlightMinSkyLight = DEFAULT_SUNLIGHT_MIN_SKY_LIGHT;
    private static volatile BlockState steam = Blocks.AIR.defaultBlockState();
    private static volatile boolean[] sunlitSweep = DEFAULT_SUNLIT_SWEEP.clone();
    private static volatile int sweepInterval = DEFAULT_SWEEP_INTERVAL;

    /** 이번 틱에 남은 증발 칸 수 (서버 스레드 전용) */
    private static int budget;
    /** 차원마다, 새로 흘러 놓인, 햇빛에 증발할 수 있는 흐르는 물 위치 (서버 스레드 전용) */
    private static final Map<ServerLevel, LongOpenHashSet> PENDING = new WeakHashMap<>();

    /** 차원마다 햇빛 물 전부 증발 기록: 다 훑은 청크 → 훑은 게임 시각. 단계가 바뀌면 비운다. */
    private static final class Swept {
        final Long2LongOpenHashMap chunks = new Long2LongOpenHashMap();
        int stage = -1;
    }

    /** 서버 스레드 전용. 월드가 바뀌면 새 레벨 객체라 새로 시작한다. */
    private static final Map<ServerLevel, Swept> SWEPT = new WeakHashMap<>();

    private WaterEvaporation() {
    }

    public static void configure(double[][] sizeChance, double bonus, int[] stageColumns, int[] stageInstantMinY,
                                 boolean[] stageFlowingInstant, boolean[] stageFloatingInstant,
                                 boolean[] stageLate, int[] stageMinY,
                                 boolean limit, int perTick, int pendingMax, int transitionPerTick,
                                 boolean stopInfinite, int sunlightSkyLight, BlockState steamState) {
        heightBonus = bonus;
        limitPerTick = limit;
        maxPending = pendingMax;
        transitionMaxPerTick = transitionPerTick;
        configuredInstantMinY = stageInstantMinY.clone();
        flowingInstant = stageFlowingInstant.clone();
        floatingInstant = stageFloatingInstant.clone();
        late = stageLate.clone();
        configuredMinY = stageMinY.clone();
        applyDoomBurn();
        chance = copy(sizeChance);
        columns = stageColumns.clone();
        maxPerTick = perTick;
        stopInfiniteWater = stopInfinite;
        sunlightMinSkyLight = sunlightSkyLight;
        steam = steamState;
    }

    /** 단계별: 햇빛 물 전부 증발(청크 전체 훑기)을 켤지, 훑은 청크를 다시 훑기까지의 틱. */
    /** 종말 방식이 BURN 이면 종말 단계에서 지하 포함 모든 물이 바로 사라진다. */
    public static void configureDoomBurn(boolean burn) {
        doomBurn = burn;
        applyDoomBurn();
    }

    private static void applyDoomBurn() {
        int[] stageMin = configuredMinY.clone();
        int[] instant = configuredInstantMinY.clone();
        if (doomBurn) {
            int doom = Stage.DOOM.ordinal();
            stageMin[doom] = DangerLine.EVERYWHERE;
            instant[doom] = DangerLine.EVERYWHERE;
        }
        minY = stageMin;
        instantMinY = instant;
    }

    public static void configureSweep(boolean[] stageSweep, int interval) {
        sunlitSweep = stageSweep.clone();
        sweepInterval = interval;
    }

    /** 이 단계에서 햇빛 물 전부 증발이 켜져 있는가. */
    public static boolean sunlitSweep(int stage) {
        return sunlitSweep[stage];
    }

    /** 이 단계에서 어느 크기든 확률 증발이 있는가. */
    public static boolean anyChance(int stage) {
        for (double[] sizes : chance) {
            if (sizes[stage] > 0) {
                return true;
            }
        }
        return false;
    }

    private static double[][] copy(double[][] values) {
        double[][] result = new double[values.length][];
        for (int i = 0; i < values.length; i++) {
            result[i] = values[i].clone();
        }
        return result;
    }

    public static int columns(int stage) {
        return columns[stage];
    }

    /** 이 단계에서 물이 변하기 시작하는 Y (사슬의 minY 와 별개). */
    public static int minY(int stage) {
        return minY[stage];
    }

    /** 이 단계에서 pos 의 물이 바이옴 때문에 아직 증발하지 않는가 (바다·해변은 lateEvaporation 단계부터). */
    private static boolean protectedByBiome(Level level, BlockPos pos, int stage) {
        return !late[stage] && level.getBiome(pos).is(LATE_BIOMES);
    }

    /** 이 단계에서 이 Y 이상의 물이 모두 즉시 사라진다 (최소 위치 정리, 새 청크). OFF = 없음. */
    public static int instantMinY(int stage) {
        return instantMinY[stage];
    }

    /** 이 단계에서 햇빛이 드는 흐르는 물이 바로 증발하는가. */
    public static boolean flowingInstant(int stage) {
        return flowingInstant[stage];
    }

    /** 떠 있는 물인가: 바로 아래가 비어 있다 (공기·증기). 위는 보지 않는다. */
    private static boolean isFloating(Level level, BlockPos pos) {
        BlockPos below = pos.below();
        return below.getY() >= level.getMinBuildHeight() && level.getBlockState(below).isAir();
    }

    /** 흐르는 물(수원이 아닌 물)인가. */
    private static boolean isFlowing(BlockState state) {
        return state.getFluidState().is(FluidTags.WATER) && !state.getFluidState().isSource();
    }

    /** pos 에 햇빛(하늘빛)이 기준 이상 드는가. */
    private static boolean sunlit(Level level, BlockPos pos) {
        return SunShield.sunlit(level, pos, sunlightMinSkyLight);
    }

    /**
     * 이웃 알림 이벤트(블록이 놓여 이웃에 알릴 때)에서 호출. 흐르는 물이 새로 놓였으면 위치를 모아 둔다.
     * 이벤트 안에서 바로 바꾸지 않고 틱 끝에 처리한다 (블록을 놓는 처리 도중에 다시 바꾸지 않도록).
     */
    public static void queueFlowing(LevelAccessor level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || !isFlowing(state)) {
            return;
        }
        // 오버월드와 행성 기후 목록의 곳만, 그곳의 단계로 (39-3)
        Stage stage = PlanetClimate.blockStage(server, Apocalypse.generationStage());
        if (stage == null || !flowingInstant[stage.ordinal()]) {
            return;
        }
        LongOpenHashSet pending = PENDING.computeIfAbsent(server, k -> new LongOpenHashSet());
        if (pending.size() < maxPending) {
            pending.add(pos.asLong());
        }
    }

    /** 모아 둔 흐르는 물 중 아직 흐르는 물이고 햇빛이 들면 증발시킨다. 틱당 한도와 별개 (모아 둘 수 있는 수로 제한). */
    static void processPending(ServerLevel level, int stage) {
        LongOpenHashSet pending = PENDING.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        if (flowingInstant[stage]) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int done = 0;
            for (LongIterator it = pending.iterator(); it.hasNext() && budget > 0; ) {
                // 시간 예산을 다 쓰면 남은 것은 다음 틱에 (64 개마다 확인)
                if ((++done & 63) == 0 && BlockSampler.outOfTime()) {
                    return;
                }
                pos.set(it.nextLong());
                it.remove();
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                if (chunk == null) {
                    continue;
                }
                BlockState state = chunk.getBlockState(pos);
                if (isFlowing(state) && pos.getY() >= minY[stage] && sunlit(level, pos)
                        && !protectedByBiome(level, pos, stage)) {
                    BlockState dried = dried(state);
                    if (dried != null) {
                        evaporate(level, chunk, pos.immutable(), dried);
                    }
                }
            }
        }
        pending.clear();
    }

    /**
     * 최소 위치 정리의 무작위 위치에서 호출. 즉시 증발 높이 이상의 물, 또는 햇빛이 드는 물 중
     * (flowingInstant 단계) 흐르는 물이나 (floatingInstant 단계) 떠 있는 물이면 바로 증발시킨다.
     */
    static void floorCheck(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState state, int stage) {
        if (budget <= 0) {
            return;
        }
        BlockState dried = dried(state);
        if (dried == null) {
            return;
        }
        boolean sunlitWater = (flowingInstant[stage] || floatingInstant[stage]) && pos.getY() >= minY[stage]
                && sunlit(level, pos) && !protectedByBiome(level, pos, stage);
        if (pos.getY() >= instantMinY[stage] || (sunlitSweep[stage] && sunlit(level, pos))
                || (sunlitWater && ((flowingInstant[stage] && isFlowing(state))
                || (floatingInstant[stage] && isFloating(level, pos))))) {
            evaporate(level, chunk, pos, dried);
        }
    }

    /** 최소 위치 정리에서 물을 볼 가장 낮은 Y. OFF 면 물은 보지 않는다. */
    static int floorLowestY(int stage) {
        if (sunlitSweep[stage]) {
            return -BlockSampler.OFF;
        }
        return flowingInstant[stage] || floatingInstant[stage]
                ? Math.min(minY[stage], instantMinY[stage]) : instantMinY[stage];
    }

    /** 단계 전환 완충 구간이 끝날 때의 틱당 한도. 구간 동안 비율을 곱해 쓴다. */
    static int transitionMaxPerTick() {
        return transitionMaxPerTick;
    }

    /**
     * 틱 시작 때 한도를 채운다. 제한을 끄면 사실상 무제한.
     * transitionLimit 이 0 이상이면(단계 전환 완충 구간) 제한 설정과 상관없이 그 값 이하로 둔다.
     */
    static void startTick(int transitionLimit) {
        budget = limitPerTick ? maxPerTick : Integer.MAX_VALUE;
        if (transitionLimit >= 0) {
            budget = Math.min(budget, transitionLimit);
        }
    }

    /** 이번 틱에 더 증발시킬 수 있는가. */
    static boolean hasBudget() {
        return budget > 0;
    }

    /** 물이 든 블록이면 증발한 뒤의 상태(증기 여부는 evaporate 에서 정함), 아니면(또는 모르는 블록이면) null. 어느 스레드에서도 호출 가능. */
    @Nullable
    public static BlockState dried(BlockState state) {
        if (!state.getFluidState().is(FluidTags.WATER)) {
            return null;
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) {
            return state.getValue(BlockStateProperties.WATERLOGGED)
                    ? state.setValue(BlockStateProperties.WATERLOGGED, false) : null;
        }
        if (state.getBlock() instanceof LiquidBlock || state.is(EVAPORATES)) {
            return Blocks.AIR.defaultBlockState();
        }
        return null;
    }

    /**
     * 청크에서 무작위 열 count 개를 골라, 맨 위(수련잎이면 그 아래)가 물이 든 블록이면 확률로 증발.
     * 수심과 상관없이 하늘에 드러난 수면이면 증발한다.
     * 고르게 내려가도록, 옆 열의 물이 이 열보다 높으면(옆 열의 한 칸 위가 물) 이 열은 건너뛴다.
     * 크기별 확률을 5 → 3 → 1 순서로 굴려 처음 당첨된 크기로 뭉텅이째 증발한다.
     * 확률 = 크기별 확률 × speed × (1 + (Y - 물 시작 높이) × heightBonus): 높은 곳일수록 빨리 마른다.
     */
    static void sampleChunk(ServerLevel level, LevelChunk chunk, RandomSource random, int stage,
                            double speed, int count) {
        double[][] sizeChance = chance;
        double bonus = heightBonus;
        int stageMinY = minY[stage];
        int stageInstantY = instantMinY[stage];
        boolean flowing = flowingInstant[stage];
        boolean floating = floatingInstant[stage];
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (int k = 0; k < count && budget > 0; k++) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            BlockPos pos = new BlockPos(minX + x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), minZ + z);
            BlockState state = chunk.getBlockState(pos);
            if (state.is(FLOATS)) {
                pos = pos.below();
                state = chunk.getBlockState(pos);
            }
            if (pos.getY() < stageMinY || pos.getY() < level.getMinBuildHeight()) {
                continue;
            }
            BlockState dried = dried(state);
            if (dried == null || protectedByBiome(level, pos, stage)) {
                continue;
            }
            // 즉시 증발 높이 이상, 햇빛 드는 흐르는 물, 떠 있는 물은 확률·비·고르게 내려가기와 상관없이 바로
            if (pos.getY() >= stageInstantY || (flowing && isFlowing(state) && sunlit(level, pos))
                    || (floating && isFloating(level, pos))) {
                evaporate(level, chunk, pos, dried);
                continue;
            }
            if (level.isRainingAt(pos.above())) {
                continue;
            }
            double factor = speed * (1 + Math.max(0, pos.getY() - stageMinY) * bonus);
            int size = -1;
            for (int s = sizeChance.length - 1; s >= 0; s--) {
                double p = sizeChance[s][stage] * factor;
                if (p > 0 && random.nextDouble() < p) {
                    size = s;
                    break;
                }
            }
            if (size < 0) {
                continue;
            }
            boolean neighborHigher = false;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                near.setWithOffset(pos, dir).move(Direction.UP);
                if (level.hasChunkAt(near) && level.getFluidState(near).is(FluidTags.WATER)) {
                    neighborHigher = true;
                    break;
                }
            }
            if (neighborHigher) {
                continue;
            }
            if (size == 0) {
                evaporate(level, chunk, pos, dried);
            } else {
                evaporateClump(level, pos, CLUMPS[size], stage);
            }
        }
    }

    /**
     * 햇빛 물 전부 증발 (sunlitSweep 단계): 플레이어에게 가까운 청크부터 고리 모양으로 넓혀 가며
     * 청크 단위로 256 열을 한꺼번에 훑어, 하늘 아래 물·얼음·눈을 단단한 땅까지 지운다 (sweepChunk).
     * 확률·비·높이·바이옴 보호·고르게 내려가기는 보지 않는다. 틱당 한도와 시간 예산은 청크 사이에서만 본다.
     * 다 훑은 청크는 sweepInterval 틱 동안 다시 보지 않는다. nanoLimit = 이번 틱에 쓸 수 있는 시간 (0 = 시간 예산까지).
     */
    static void sweep(ServerLevel level, int stage, int radius, long nanoLimit) {
        if (!sunlitSweep[stage] || budget <= 0) {
            return;
        }
        long now = level.getGameTime();
        Swept state = SWEPT.computeIfAbsent(level, k -> new Swept());
        Long2LongOpenHashMap swept = state.chunks;
        if (state.stage != stage) {
            swept.clear();
            state.stage = stage;
        }
        int interval = sweepInterval;
        if (swept.size() > 65536) {
            swept.long2LongEntrySet().removeIf(e -> now - e.getLongValue() >= interval);
        }
        long deadline = nanoLimit > 0 ? System.nanoTime() + nanoLimit : Long.MAX_VALUE;
        List<ServerPlayer> players = level.players();
        for (int d = 0; d <= radius; d++) {
            for (ServerPlayer player : players) {
                ChunkPos center = player.chunkPosition();
                // d 거리의 고리: 위·아래 줄 전체, 왼쪽·오른쪽 줄은 모서리 빼고
                int edge = d == 0 ? 1 : 8 * d;
                for (int n = 0; n < edge; n++) {
                    int dx;
                    int dz;
                    if (d == 0) {
                        dx = 0;
                        dz = 0;
                    } else if (n < 2 * d + 1) {
                        dx = n - d;
                        dz = -d;
                    } else if (n < 4 * d + 2) {
                        dx = n - 3 * d - 1;
                        dz = d;
                    } else if (n < 6 * d + 1) {
                        dx = -d;
                        dz = n - 5 * d - 1;
                    } else {
                        dx = d;
                        dz = n - 7 * d;
                    }
                    int cx = center.x + dx;
                    int cz = center.z + dz;
                    long key = ChunkPos.asLong(cx, cz);
                    if (swept.containsKey(key) && now - swept.get(key) < interval) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    // 한도·시간은 청크 사이에서만 본다: 한 번 시작한 청크는 통째로 지운다
                    if (budget <= 0 || BlockSampler.outOfTime() || System.nanoTime() > deadline) {
                        return;
                    }
                    sweepChunk(level, chunk);
                    swept.put(key, now);
                }
            }
        }
    }

    /**
     * 청크의 256 열을 한꺼번에 훑는다. 열마다 맨 위에서 단단한 땅이 나올 때까지 내려가며
     * 물이 든 블록(물만 뺀다), #water/sweep_removes (얼음·눈), #water/floats (수련잎)를 한 줄로 지운다.
     * 공기·증기·충돌 없는 블록은 지나가고, 그 밖의 블록(땅, 잎, 유리 등)에서 멈춘다.
     * 물에 잠긴 단단한 블록(계단 등)은 물만 빼고 거기서 멈춘다.
     * 청크 안에서는 틱당 한도를 보지 않는다. 증기는 다 지운 뒤 아직 물에 닿은 자리(옆 청크 경계 등)에만 놓는다.
     */
    private static void sweepChunk(ServerLevel level, LevelChunk chunk) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int bottom = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockPos> removed = new ArrayList<>();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                pos.set(minX + x, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), minZ + z);
                while (pos.getY() >= bottom) {
                    BlockState state = chunk.getBlockState(pos);
                    BlockState dried = state.is(SWEEP_REMOVES) || state.is(FLOATS) ? air : dried(state);
                    if (dried != null) {
                        budget--;
                        BlockPos at = pos.immutable();
                        level.setBlock(at, dried, FLAGS);
                        SupportCheck.changed(chunk, at, true);
                        scheduleDryOut(level, chunk, at);
                        SteamPuffs.add(level, at);
                        if (dried.isAir()) {
                            removed.add(at);
                        } else if (state.blocksMotion()) {
                            break;
                        }
                    } else if (!state.isAir() && state.blocksMotion()) {
                        break;
                    }
                    pos.move(Direction.DOWN);
                }
            }
        }
        BlockState steamState = steam;
        for (BlockPos at : removed) {
            if (SteamBlock.touchesWater(level, at)) {
                level.setBlock(at, steamState, FLAGS);
            }
        }
    }

    /**
     * pos 를 맨 위 가운데로 하는 뭉텅이 안의 물이 든 블록을 증발시킨다 (물 시작 높이 이상, 로드된 청크만).
     * 먼저 모두 지운 뒤 증기를 놓을지 정한다. 한 칸씩 하면 아직 안 지운 뭉텅이 안쪽 물 때문에 안쪽에도 증기가 생긴다.
     * 바이옴 보호는 호출 전에 기준점에서 확인했다.
     */
    static void evaporateClump(ServerLevel level, BlockPos center, Clump clump, int stage) {
        int stageMinY = Math.max(minY[stage], level.getMinBuildHeight());
        List<BlockPos> removed = new ArrayList<>();
        for (int i = 0; i < clump.count() && budget > 0; i++) {
            BlockPos pos = center.offset(clump.dx(i), clump.dy(i), clump.dz(i));
            if (pos.getY() < stageMinY || !level.hasChunkAt(pos)) {
                continue;
            }
            BlockState dried = dried(level.getBlockState(pos));
            if (dried == null) {
                continue;
            }
            budget--;
            BlockPos above = pos.above();
            if (level.getBlockState(above).is(FLOATS)) {
                level.setBlock(above, Blocks.AIR.defaultBlockState(), FLAGS);
            }
            level.setBlock(pos, dried, FLAGS);
            SupportCheck.changed(level, pos, true);
            SteamPuffs.add(level, pos);
            if (dried.isAir()) {
                removed.add(pos);
            }
            scheduleDryOut(level, level.getChunkAt(pos), pos);
        }
        BlockState steamState = steam;
        for (BlockPos pos : removed) {
            if (SteamBlock.touchesWater(level, pos)) {
                level.setBlock(pos, steamState, FLAGS);
            }
        }
    }

    /**
     * 무한 물 수원 생성을 막아야 하는가. pos/state 는 수원으로 세어지려는 이웃 물 (Forge 이벤트의 값).
     * 오버월드와 행성 기후 목록의 곳(그곳의 단계), 복원 상태 아님에서:
     * 즉시 증발 높이 이상이면 어디서나, 물 시작 높이 이상이고 증발 확률이 0 보다 큰 단계면
     * 햇빛(하늘빛)이 기준 이상 드는 물을 막는다 (지하여도). 하늘빛이 들지 않는 지하 무한 물 장치는 그대로 동작한다.
     */
    public static boolean blocksSource(Level level, BlockPos pos, BlockState state) {
        if (!stopInfiniteWater || !state.getFluidState().is(FluidTags.WATER)) {
            return false;
        }
        Stage stage = PlanetClimate.blockStage(level, Apocalypse.generationStage());
        if (stage == null) {
            return false;
        }
        int si = stage.ordinal();
        if (pos.getY() >= instantMinY[si]) {
            return true;
        }
        if (pos.getY() < minY[si]) {
            return false;
        }
        // 물 블록 자체는 하늘빛이 줄어 있으므로 바로 위 칸으로 본다
        return anyChance(si) && sunlit(level, pos.above())
                && !protectedByBiome(level, pos, si);
    }

    /**
     * 서버 월드에서 한 칸 증발. 이웃 갱신·모양 갱신 없이 바꾼다.
     * 공기가 될 자리의 옆이나 위에 물이 남아 있으면 증기를 놓아, 그 물이 흘러들지 못하게 한다.
     */
    static void evaporate(ServerLevel level, LevelChunk chunk, BlockPos pos, BlockState dried) {
        budget--;
        BlockPos above = pos.above();
        if (level.getBlockState(above).is(FLOATS)) {
            level.setBlock(above, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        BlockState result = dried.isAir() && SteamBlock.touchesWater(level, pos) ? steam : dried;
        level.setBlock(pos, result, FLAGS);
        SupportCheck.changed(chunk, pos, true);
        scheduleDryOut(level, chunk, pos);
        SteamPuffs.add(level, pos);
    }

    /**
     * pos 와 그 6방향의 #water/dries_out 블록(산호)에 죽음 검사를 예약한다.
     * 산호 식물·부채는 물이 빠질 때 스스로 예약하지만, 산호 블록은 이웃 갱신 때만 예약하므로 직접 한다.
     * 다른 청크를 불러오지 않도록 같은 청크 안의 블록만 본다.
     */
    public static void scheduleDryOut(LevelAccessor level, ChunkAccess chunk, BlockPos pos) {
        scheduleIfDries(level, chunk, pos);
        for (Direction dir : DIRECTIONS) {
            scheduleIfDries(level, chunk, pos.relative(dir));
        }
    }

    private static void scheduleIfDries(LevelAccessor level, ChunkAccess chunk, BlockPos pos) {
        if (pos.getX() >> 4 != chunk.getPos().x || pos.getZ() >> 4 != chunk.getPos().z
                || pos.getY() < chunk.getMinBuildHeight() || pos.getY() >= chunk.getMaxBuildHeight()) {
            return;
        }
        BlockState state = chunk.getBlockState(pos);
        if (state.is(DRIES_OUT)) {
            level.scheduleTick(pos, state.getBlock(), 60 + level.getRandom().nextInt(40));
        }
    }

    /**
     * 산호가 말라 죽은 상태 (물 없음). 죽은 짝은 이름으로 찾는다 (tube_coral → dead_tube_coral, 다른 모드도 같은 규칙이면 됨).
     * 짝이 없으면 null. 어느 스레드에서도 호출 가능.
     */
    @Nullable
    public static BlockState driedOut(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        Block dead = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "dead_" + id.getPath()))
                .orElse(null);
        if (dead == null) {
            return null;
        }
        BlockState result = dead.withPropertiesOf(state);
        return result.hasProperty(BlockStateProperties.WATERLOGGED)
                ? result.setValue(BlockStateProperties.WATERLOGGED, false) : result;
    }

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id(path));
    }
}
