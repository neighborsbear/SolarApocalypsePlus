package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.ChainProgress;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;

import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 플레이어 주변의 로드된 청크(렌더 거리)에서 블록 사슬을 진행시킨다.
 * 1) 지표 검사: 무작위 열의 맨 위 블록을 확률로 한두 칸 전진
 *    (SURFACE 사슬은 나뭇잎을 무시한 맨 위, TOP 사슬은 잎·풀까지 포함한 맨 위)
 *    같은 열의 진짜 맨 위 블록이 불에 탈 수 있으면(canIgnite) 낮·비 아님일 때 단계별 확률로 옆 빈칸에 불을 놓는다
 *    그 블록이 #heat/burns_in_sun(레일·TNT·횃불 등)이고 하늘이 보이면 burnInSunChance 로 바로 탄다
 * 2) 노출 검사: 구간 곳곳을 검사해, 하늘빛이 드는 공기에 닿은 TOP 사슬 블록(잎·식물 옆면 등)을 확률로 진행.
 *    불에 탈 수 있는 블록(집 벽·처마 등)이면 1) 과 같은 확률로 그 공기 칸에 불을 놓는다
 * 3) 최소 위치 정리: 구간 곳곳을 검사해 최소 위치보다 뒤에 있는 블록을 즉시 올림
 * 단계가 바뀐 직후(와 월드를 처음 불러온 직후) transitionSeconds 동안은 검사 수와 물 증발 한도를
 * 시작 비율에서 1 까지 서서히 늘린다. 한꺼번에 많은 블록이 바뀌어 렉이 튀는 것을 막는다.
 * 틱마다 이 작업 전체가 WorkBudget 이 정한 시간을 넘으면 그 틱은 거기서 멈춘다 (남은 일은 다음 틱).
 * 4) 물 증발 (WaterEvaporation): 자체 무작위 열의 맨 위 물, 즉시 단계면 3) 에서 모든 물. 틱당 한도 공유
 */
public final class BlockSampler {
    public static final int OFF = 2048;
    /** 단계별 블록 변형 시작 Y 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final int[] DEFAULT_MIN_Y = {OFF, 63, 63, 8, -16, -16, -32};
    /** 하늘 아래 발화 확률 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_SKY_IGNITION = {0, 0, 0, 0.005, 0.02, 0.1, 0.2};
    /** 하늘에 드러난 채 검사에 걸리면 바로 타는 블록 기본 확률: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_BURN_IN_SUN = {0, 0, 0, 0.9, 0.95, 1, 1};
    /** 하늘에 드러나면 바로 타는 블록 (레일, TNT, 횃불, 레버 등) */
    public static final TagKey<Block> BURNS_IN_SUN = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("heat/burns_in_sun"));
    /** 하늘 아래에서 불이 붙는 블록 */
    public static final TagKey<Block> IGNITES = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("heat/ignites"));
    /** 불에 타더라도 하늘 아래 발화에서 빼는 블록 */
    public static final TagKey<Block> NO_IGNITION = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("heat/no_ignition"));
    /** 이웃 영향에서 마그마로 보는 블록 (마그마 블록, 흑요석 마그마 블록) */
    public static final TagKey<Block> MAGMA = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("heat/magma"));

    private static final Direction[] DIRECTIONS = Direction.values();

    private static volatile boolean enabled = true;
    private static volatile int radius = 0;
    /** 구간(16×16×16)당 틱마다 최소 위치 정리로 검사하는 위치 수 기본값 (소수는 확률로 반올림): 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_FLOOR_SAMPLES = {5, 5, 5.2, 5.4, 5.7, 6, 6.5};
    /** 구간당 틱마다 노출 검사(TOP 사슬·발화)로 검사하는 위치 수 기본값 */
    public static final double[] DEFAULT_EXPOSED_SAMPLES = {2, 2, 2.1, 2.2, 2.4, 2.6, 3};
    private static volatile double[] floorSamplesPerSection = DEFAULT_FLOOR_SAMPLES.clone();
    private static volatile double speedMultiplier = 1.0;
    private static volatile int[] minY = DEFAULT_MIN_Y.clone();
    /** 설정값 그대로의 단계별 시작 높이 (종말 BURN 적용 전) */
    private static volatile int[] configuredMinY = DEFAULT_MIN_Y.clone();
    /** 종말 BURN: 종말 단계의 시작 높이를 월드 바닥 아래로 */
    private static volatile boolean doomBurn;
    private static volatile double[] skyIgnition = DEFAULT_SKY_IGNITION.clone();
    private static volatile double[] burnInSun = DEFAULT_BURN_IN_SUN.clone();
    private static volatile double[] exposedSamplesPerSection = DEFAULT_EXPOSED_SAMPLES.clone();
    private static volatile int exposedMinSkyLight = 10;
    private static volatile int transitionTicks = 600;
    private static volatile double transitionStartRatio = 0.1;
    /** 벌레 먹은 블록이 검사에 걸렸을 때 원래 블록으로 돌아갈 확률 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_INFESTED_CHANCE = {0, 0, 0.9, 0.95, 1, 1, 1};
    private static volatile double[] infestedChance = DEFAULT_INFESTED_CHANCE.clone();

    /** 이번 틱 작업을 멈출 시각 (System.nanoTime). 서버 스레드 전용. */
    private static long deadline = Long.MAX_VALUE;

    /** 단계 전환 감지용, 차원마다 {단계, 시작 게임 시각} (서버 스레드 전용). 월드가 바뀌면 새로 시작한다. */
    private static final Map<ServerLevel, long[]> TRANSITIONS = new WeakHashMap<>();
    /** 이번 틱에 라스트 일괄 소멸을 하는가 (발화 배율 0 인 곳은 안 함). 서버 스레드 전용. */
    private static boolean burnAwayAllowed = true;

    private BlockSampler() {
    }

    public static void configure(boolean isEnabled, int chunkRadius, double[] floorSamples, double speed,
                                 int[] stageMinY, double[] stageSkyIgnition, double[] stageBurnInSun,
                                 double[] exposedSamples,
                                 int exposedSkyLight) {
        skyIgnition = stageSkyIgnition.clone();
        burnInSun = stageBurnInSun.clone();
        exposedSamplesPerSection = exposedSamples.clone();
        exposedMinSkyLight = exposedSkyLight;
        enabled = isEnabled;
        radius = chunkRadius;
        floorSamplesPerSection = floorSamples.clone();
        speedMultiplier = speed;
        configuredMinY = stageMinY.clone();
        applyDoomBurn();
    }

    /** 단계 전환 완충 구간 설정. seconds 0 = 끔. */
    /** 종말 방식이 BURN 이면 종말 단계에서 높이 제한 없이 모든 곳의 블록이 변한다. */
    public static void configureDoomBurn(boolean burn) {
        doomBurn = burn;
        applyDoomBurn();
    }

    private static void applyDoomBurn() {
        int[] values = configuredMinY.clone();
        if (doomBurn) {
            values[Stage.DOOM.ordinal()] = DangerLine.EVERYWHERE;
        }
        minY = values;
    }

    public static void configureTransition(int seconds, double startRatio) {
        transitionTicks = seconds * 20;
        transitionStartRatio = startRatio;
    }

    /** 단계별: 벌레 먹은 블록이 검사에 걸렸을 때 원래 블록으로 돌아갈 확률 (단계별 시작 높이 위). */
    public static void configureInfested(double[] stageChance) {
        infestedChance = stageChance.clone();
    }

    /** 이 단계에서 벌레 먹은 블록이 원래 블록으로 돌아갈 확률. 어느 스레드에서도 호출 가능. */
    public static double infestedChance(int stage) {
        return infestedChance[stage];
    }

    /**
     * 벌레 먹은 블록이면 원래 블록(상태 유지), 아니면 null. 바꿔 끼우는 것이라 은좀벌레는 나오지 않는다.
     * 어느 스레드에서도 호출 가능 (새 청크 처리에서도 쓴다).
     */
    public static BlockState infestedHost(BlockState state) {
        return state.getBlock() instanceof InfestedBlock infested ? infested.hostStateByInfested(state) : null;
    }

    /** 이번 틱의 시간 예산을 다 썼는가. */
    static boolean outOfTime() {
        return System.nanoTime() > deadline;
    }

    /** n 에 ratio 를 곱한 값을 확률로 반올림한다 (예: 2 × 0.1 = 0.2 → 20% 확률로 1). 평균이 맞는다. */
    private static int scaled(int n, double ratio, RandomSource random) {
        if (ratio >= 1 || n == 0) {
            return n;
        }
        double value = n * ratio;
        int whole = (int) value;
        return whole + (random.nextDouble() < value - whole ? 1 : 0);
    }

    /** 소수 n 에 ratio(1 이하만 적용)를 곱한 값을 확률로 반올림한다 (예: 5.2 → 80% 확률로 5, 20% 확률로 6). */
    private static int scaled(double n, double ratio, RandomSource random) {
        double value = n * Math.min(1, ratio);
        int whole = (int) value;
        return whole + (random.nextDouble() < value - whole ? 1 : 0);
    }

    /** 이 단계에서 블록이 변하기 시작하는 Y. 청크 생성 처리에서도 쓴다. */
    public static int minY(Stage stage) {
        return minY[stage.ordinal()];
    }

    /** 이번 틱의 곳에서 라스트 일괄 소멸을 하는가 (발화 배율 0 인 곳은 안 함). */
    private static boolean burnAway(int stage) {
        return burnAwayAllowed && BurnAway.active(stage);
    }

    /** 서버 레벨 틱마다 호출. */
    public static void tick(ServerLevel level) {
        if (!enabled || level.players().isEmpty()) {
            return;
        }
        // 오버월드와 행성 기후 목록의 곳(39-3)만. 행성은 그곳의 단계 상한과 블록 변화 배율을 따른다.
        PlanetClimate.Planet planet = PlanetClimate.blockPlanet(level);
        if (planet == null) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (ApocalypseData.get(server).isRestored()) {
            return;
        }
        List<BlockChain> chains = BlockChains.chains();
        if (chains.isEmpty()) {
            return;
        }
        Stage blockStage = PlanetClimate.blockStage(level, Apocalypse.current(server).stage());
        int stage = blockStage.ordinal();
        // 바닐라는 렌더 거리보다 한 칸 바깥 청크까지 보내므로 (ChunkMap.isChunkInRange), 보이는 곳은 모두 돌도록 1 을 더한다
        int r = radius > 0 ? radius : server.getPlayerList().getViewDistance() + 1;
        // 보이지 않는 곳에 옛 단계로 남은 청크를 따라잡힌다
        long budgetNanos = WorkBudget.perLevel();
        long began = System.nanoTime();
        ChunkStages.tick(level, blockStage);
        double weathering = planet.weathering();
        double burning = planet.burning();
        double melting = planet.melting();
        double evaporation = planet.evaporation();
        burnAwayAllowed = burning > 0;
        int stageMinY = minY[stage];
        int waterMinY = WaterEvaporation.minY(stage);
        if (stageMinY >= OFF && waterMinY >= OFF) {
            return;
        }
        // 따라잡기가 쓴 만큼 빼되, 보이는 곳의 변화가 멈추지 않게 조금은 남긴다
        long nowNanos = System.nanoTime();
        deadline = budgetNanos > 0
                ? nowNanos + Math.max(budgetNanos - (nowNanos - began), WorkBudget.reserved()) : Long.MAX_VALUE;

        int surfaceColumns = 0;
        int topColumns = 0;
        boolean anyFloor = false;
        boolean anyExposed = false;
        int meltSamples = 0;
        for (BlockChain chain : chains) {
            if (chain.mode() == ChainMode.SURFACE) {
                surfaceColumns = Math.max(surfaceColumns, chain.columns()[stage]);
            } else if (chain.mode() == ChainMode.TOP) {
                topColumns = Math.max(topColumns, chain.columns()[stage]);
                for (double p : chain.step()[stage]) {
                    anyExposed |= p > 0;
                }
            } else if (chain.mode() == ChainMode.EXPOSED) {
                boolean moves = chain.jump()[stage] > 0;
                for (double p : chain.step()[stage]) {
                    moves |= p > 0;
                }
                if (moves) {
                    meltSamples = Math.max(meltSamples, chain.columns()[stage]);
                }
            }
            anyFloor |= chain.floor()[stage] > 0;
        }
        int columns = Math.max(surfaceColumns, topColumns);
        boolean fireAllowed = level.isDay() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK);
        // 하늘 아래 발화는 전체 속도 배율도 받는다 (풍화 배율은 받지 않음)
        double ignition = fireAllowed ? skyIgnition[stage] * burning * speedMultiplier : 0;
        double burn = fireAllowed ? Math.min(1, burnInSun[stage] * burning) : 0;
        if (melting <= 0) {
            meltSamples = 0;
        }
        // 물 증발: 자체 열 수로 검사하고, 즉시 단계면 최소 위치 정리에서도 물을 지운다. 둘 다 틱당 한도를 함께 쓴다.
        int waterFloorY = WaterEvaporation.floorLowestY(stage);
        boolean waterAny = (WaterEvaporation.anyChance(stage) && speedMultiplier * evaporation > 0) || waterFloorY < OFF;
        int waterColumns = waterAny ? WaterEvaporation.columns(stage) : 0;

        // 단계 전환 완충 구간: 단계가 바뀌었거나 월드를 처음 불러왔으면 지금부터 시작
        long now = level.getGameTime();
        long[] transition = TRANSITIONS.get(level);
        if (transition == null || transition[0] != stage) {
            transition = new long[]{stage, now};
            TRANSITIONS.put(level, transition);
        }
        double ratio = 1;
        int waterLimit = -1;
        long elapsed = now - transition[1];
        if (transitionTicks > 0 && elapsed >= 0 && elapsed < transitionTicks) {
            double start = transitionStartRatio;
            ratio = start + (1 - start) * elapsed / transitionTicks;
            waterLimit = (int) Math.ceil(WaterEvaporation.transitionMaxPerTick() * ratio);
        }
        WaterEvaporation.startTick(waterLimit);
        // 이웃 갱신 없이 바뀐 곳 위의 받침 잃은 블록(사탕수수 등)을 아이템으로 부순다
        SupportCheck.process(level);
        // 이벤트로 모아 둔, 새로 흘러 놓인 물을 먼저 처리한다 (흐르는 물 즉시 증발)
        WaterEvaporation.processPending(level, stage);
        // 햇빛 물 전부 증발: 렌더 거리 안 청크를 플레이어에게 가까운 것부터 훑는다. 다른 블록 작업 몫으로 시간 예산의 절반은 남긴다
        WaterEvaporation.sweep(level, stage, r, budgetNanos / 2);
        double floorSamples = anyFloor || waterFloorY < OFF || (infestedChance[stage] > 0 && stageMinY < OFF)
                ? floorSamplesPerSection[stage] : 0;
        double exposedSamples = anyExposed || ignition > 0 || burn > 0 ? exposedSamplesPerSection[stage] : 0;
        if (columns == 0 && floorSamples == 0 && exposedSamples == 0 && waterColumns == 0 && meltSamples == 0) {
            return;
        }

        double speed = speedMultiplier;
        RandomSource random = level.getRandom();
        LongOpenHashSet visited = new LongOpenHashSet();
        // 물 증발 한도에 걸려도 한쪽 청크만 처리되지 않게, 도는 시작 위치를 틱마다 무작위로 바꾼다
        int size = 2 * r + 1;
        int offsetX = random.nextInt(size);
        int offsetZ = random.nextInt(size);
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) {
                    // 시간 예산을 다 쓰면 이번 틱은 여기까지 (시작 위치가 무작위라 한쪽만 밀리지 않는다)
                    if (outOfTime()) {
                        return;
                    }
                    int cx = center.x - r + (i + offsetX) % size;
                    int cz = center.z - r + (j + offsetZ) % size;
                    if (!visited.add(ChunkPos.asLong(cx, cz))) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    // 완충 구간에는 검사 수에 비율을 곱한다 (청크마다 확률 반올림)
                    int surfaceNow = scaled(surfaceColumns, ratio, random);
                    int topNow = scaled(topColumns, ratio, random);
                    // 바로 타는 블록은 맨 위 블록 검사로 주로 잡으므로 사슬 열이 0이어도 돌린다
                    if (surfaceNow > 0 || topNow > 0 || burn > 0) {
                        sampleSurface(level, chunk, random, chains, stage, stageMinY, surfaceNow, topNow,
                                speed * weathering, ignition, burn);
                    }
                    int waterNow = scaled(waterColumns, ratio, random);
                    if (waterNow > 0 && WaterEvaporation.hasBudget()) {
                        WaterEvaporation.sampleChunk(level, chunk, random, stage, speedMultiplier * evaporation,
                                waterNow);
                    }
                    int exposedNow = scaled(exposedSamples, ratio, random);
                    if (exposedNow > 0) {
                        sampleExposed(level, chunk, random, chains, stage, Math.max(stageMinY, skyMinY(chunk)),
                                exposedNow, speed * weathering, ignition, burn);
                    }
                    int meltNow = scaled(meltSamples, ratio, random);
                    if (meltNow > 0) {
                        // 하늘빛이 필요한 단계면 땅속 구간은 건너뛴다
                        int meltMinY = BlockChains.meltSkyOnly(stage)
                                ? Math.max(stageMinY, skyMinY(chunk)) : stageMinY;
                        sampleMelt(level, chunk, random, chains, stage, meltMinY, meltNow, speed * melting);
                    }
                    int floorNow = scaled(floorSamples, ratio, random);
                    if (floorNow > 0) {
                        enforceFloor(level, chunk, random, chains, stage, stageMinY, floorNow, waterFloorY);
                    }
                }
            }
        }
    }

    /**
     * 무작위 열을 골라, 나뭇잎을 무시한 맨 위 블록(SURFACE 사슬)과
     * 잎·풀을 포함한 맨 위 블록(TOP 사슬)을 사슬에 따라 진행. 물이 맨 위면 해당 없음.
     */
    private static void sampleSurface(ServerLevel level, LevelChunk chunk, RandomSource random,
                                      List<BlockChain> chains, int stage, int stageMinY,
                                      int surfaceColumns, int topColumns, double speed, double ignition,
                                      double burn) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int columns = Math.max(Math.max(surfaceColumns, topColumns), burn > 0 ? 1 : 0);
        for (int k = 0; k < columns; k++) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            int surfaceY = Integer.MIN_VALUE;
            if (k < surfaceColumns) {
                surfaceY = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                sampleAt(level, chunk, random, chains, stage, stageMinY, speed, k, ChainMode.SURFACE,
                        new BlockPos(minX + x, surfaceY, minZ + z), false);
            }
            if (k < topColumns || ignition > 0 || burn > 0) {
                int topY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                BlockPos top = new BlockPos(minX + x, topY, minZ + z);
                // 높이가 같아도 검사한다: 눈 블록·얼음처럼 단단한 TOP 블록은 SURFACE 높이와 같다.
                // 사슬마다 검사 방식이 하나라 같은 블록이 두 번 진행되지는 않는다.
                if (k < topColumns) {
                    sampleAt(level, chunk, random, chains, stage, stageMinY, speed, k, ChainMode.TOP, top, false);
                    BlockPos underWater = belowSunlitWater(level, chunk, top);
                    if (underWater != null) {
                        sampleAt(level, chunk, random, chains, stage, stageMinY, speed, k, ChainMode.TOP, underWater,
                                true);
                    }
                }
                if (burn > 0 && top.getY() >= stageMinY && top.getY() >= level.getMinBuildHeight()
                        && burnInSun(level, top, chunk.getBlockState(top), burn, random)) {
                    continue;
                }
                if (ignition > 0 || burnAway(stage)) {
                    ignite(level, chunk, random, stage, stageMinY, ignition, top);
                }
            }
        }
    }

    /**
     * 구간 곳곳의 무작위 위치가 TOP 사슬 블록이고, 하늘빛이 기준 이상인 공기에 닿아 있으면 확률로 진행.
     * 나무 옆면·아랫면도 시들고, 하늘빛이 안 드는 지하 농장·동굴·실내 안쪽은 그대로다.
     */
    private static void sampleExposed(ServerLevel level, LevelChunk chunk, RandomSource random,
                                      List<BlockChain> chains, int stage, int stageMinY, int samples, double speed,
                                      double ignition, double burn) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int minSky = exposedMinSkyLight;
        boolean anyTop = false;
        for (BlockChain chain : chains) {
            anyTop |= chain.mode() == ChainMode.TOP;
        }
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < stageMinY) {
                continue;
            }
            for (int k = 0; k < samples; k++) {
                int x = random.nextInt(16);
                int y = random.nextInt(16);
                int z = random.nextInt(16);
                if (baseY + y < stageMinY) {
                    continue;
                }
                BlockState state = section.getBlockState(x, y, z);
                if (state.isAir()) {
                    continue;
                }
                if (burn > 0 && state.is(BURNS_IN_SUN)
                        && burnInSun(level, new BlockPos(minX + x, baseY + y, minZ + z), state, burn, random)) {
                    continue;
                }
                // 불에 탈 수 있는 블록이 하늘빛 드는 공기에 닿아 있으면 확률로 그 칸에 불 (사슬 블록이 아니어도)
                // 일괄 소멸 단계에는 확률 없이, 불 대신 맞닿은 불에 타는 블록을 통째로 지운다
                boolean burnAway = burnAway(stage);
                if ((ignition > 0 && random.nextDouble() < ignition) || burnAway) {
                    BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                    if (canIgnite(level, pos, state)) {
                        int start = random.nextInt(DIRECTIONS.length);
                        for (int i = 0; i < DIRECTIONS.length; i++) {
                            neighbor.setWithOffset(pos, DIRECTIONS[(start + i) % DIRECTIONS.length]);
                            if (level.hasChunkAt(neighbor) && level.isEmptyBlock(neighbor)
                                    && SunShield.sunlit(level, neighbor, minSky)) {
                                if (burnAway) {
                                    BurnAway.consume(level, pos, stageMinY);
                                } else {
                                    placeFire(level, neighbor.immutable());
                                }
                                break;
                            }
                        }
                    }
                }
                if (!anyTop) {
                    continue;
                }
                int code = BlockChains.lookup(state);
                DerivedBlock derived = null;
                if (code == BlockChains.NONE) {
                    // 이끼 낀 계단·반 블록·담장 등: 재료(이끼 낀 블록)와 같은 확률로 이끼가 벗겨진다
                    derived = BlockChains.derived(state);
                    if (derived == null || derived.counterpart() == null) {
                        continue;
                    }
                    code = BlockChains.lookup(derived.material().defaultBlockState());
                    if (code == BlockChains.NONE) {
                        continue;
                    }
                }
                BlockChain chain = chains.get(code >> 8);
                if (chain.mode() != ChainMode.TOP) {
                    continue;
                }
                BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                // 하늘빛 드는 공기에 닿으면 1배, (waterMultiplier > 0 인 사슬이) 하늘빛 드는 물에 닿으면 그 배율. 둘 다면 큰 쪽.
                double water = chain.waterMultiplier();
                double factor = 0;
                for (Direction dir : DIRECTIONS) {
                    neighbor.setWithOffset(pos, dir);
                    if (!level.hasChunkAt(neighbor)) {
                        continue;
                    }
                    BlockState near = level.getBlockState(neighbor);
                    double f = near.isAir() ? 1 : water > 0 && near.getFluidState().is(FluidTags.WATER) ? water : 0;
                    if (f > factor && SunShield.sunlit(level, neighbor, minSky)) {
                        factor = f;
                    }
                }
                if (factor <= 0) {
                    continue;
                }
                int current = code & 0xFF;
                factor *= neighborFactor(level, pos, code, stage);
                int next = ChainProgress.next(current, BlockChains.limit(chain), chain.step()[stage],
                        chain.jump()[stage], chain.floor()[stage], speed * factor, random.nextDouble());
                if (next != current) {
                    if (derived != null) {
                        level.setBlock(pos, withSameProperties(state, derived.counterpart()), Block.UPDATE_ALL);
                    } else {
                        advance(level, pos, state, chain, next);
                    }
                }
            }
        }
    }

    /**
     * 하늘 아래 발화 대상인가: 불에 탈 수 있는 블록(바닐라 불 번짐 표·Forge isFlammable, 또는 용암에 불붙는 블록)이나
     * #heat/ignites. #heat/no_ignition 은 제외.
     */
    private static boolean canIgnite(ServerLevel level, BlockPos pos, BlockState state) {
        return burnable(level, pos, state);
    }

    /**
     * 불에 타는 블록인가 (하늘 아래 발화와 같은 판정). 월드 생성 중 청크(BlockGetter)에서도 쓸 수 있다.
     * 불 번짐 표는 위치와 상관없으므로 생성 스레드에서도 안전하다.
     */
    public static boolean burnable(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.is(NO_IGNITION)) {
            return false;
        }
        return state.is(IGNITES) || state.ignitedByLava() || state.isFlammable(level, pos, Direction.UP);
    }

    /** 새 청크에서 불에 타는 블록을 모두 지우기 시작하는 단계 (기본 라스트) */
    private static volatile Stage chunkBurnStage = Stage.LAST;

    public static void configureChunkBurn(Stage stage) {
        chunkBurnStage = stage;
    }

    /** 이 단계의 새 청크에서 불에 타는 블록을 모두 지우는가. 어느 스레드에서도 호출 가능. */
    public static boolean chunkBurns(Stage stage) {
        return stage.ordinal() >= chunkBurnStage.ordinal();
    }

    /**
     * #heat/burns_in_sun 블록이 하늘에 드러나 있으면(하늘빛 15, 빛을 막는 블록은 위 칸) 확률로 바로 태운다. 비가 오면 타지 않는다.
     * TNT 는 바닐라 불처럼 점화되어 터지고(onCaughtFire), 그 자리는 불이 버틸 수 있으면 불, 아니면 공기가 된다.
     * 탔으면 true.
     */
    private static boolean burnInSun(ServerLevel level, BlockPos pos, BlockState state, double chance,
                                     RandomSource random) {
        if (!state.is(BURNS_IN_SUN) || !state.getFluidState().isEmpty() || random.nextDouble() >= chance) {
            return false;
        }
        // 빛을 막는 블록(TNT)은 자기 칸의 하늘빛이 0 이라 바로 위 칸으로 판정한다
        BlockPos sky = state.canOcclude() ? pos.above() : pos;
        if (!level.canSeeSky(sky) || level.isRainingAt(sky)) {
            return false;
        }
        state.onCaughtFire(level, pos, Direction.UP, null);
        level.removeBlock(pos, false);
        BlockState fire = BaseFireBlock.getState(level, pos);
        if (fire.canSurvive(level, pos)) {
            level.setBlockAndUpdate(pos, fire);
        }
        return true;
    }

    /** 비가 오지 않고 불이 버틸 수 있으면 불을 놓는다. */
    private static void placeFire(ServerLevel level, BlockPos firePos) {
        if (level.isRainingAt(firePos)) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, firePos);
        if (fire.canSurvive(level, firePos)) {
            level.setBlockAndUpdate(firePos, fire);
        }
    }

    /** 하늘에 드러난 맨 위 블록이 발화 대상(canIgnite)이면, 확률로 옆(위·옆·아래) 빈칸 하나에 불을 놓는다. */
    private static void ignite(ServerLevel level, LevelChunk chunk, RandomSource random, int stage, int stageMinY,
                               double chance, BlockPos pos) {
        if (pos.getY() < stageMinY || pos.getY() < level.getMinBuildHeight()) {
            return;
        }
        // 일괄 소멸 단계: 확률 없이, 맞닿은 불에 타는 블록을 통째로 지운다
        if (burnAway(stage)) {
            BurnAway.consume(level, pos, stageMinY);
            return;
        }
        if (random.nextDouble() >= chance) {
            return;
        }
        BlockState state = chunk.getBlockState(pos);
        if (!canIgnite(level, pos, state)) {
            return;
        }
        // 비어 있는 이웃 칸(위·옆·아래) 중 무작위 시작점부터 처음 만나는 칸
        BlockPos firePos = null;
        int start = random.nextInt(DIRECTIONS.length);
        for (int i = 0; i < DIRECTIONS.length; i++) {
            BlockPos candidate = pos.relative(DIRECTIONS[(start + i) % DIRECTIONS.length]);
            if (level.hasChunkAt(candidate) && level.isEmptyBlock(candidate)) {
                firePos = candidate;
                break;
            }
        }
        if (firePos != null) {
            placeFire(level, firePos);
        }
    }

    /**
     * 맨 위 블록이 물이면 물을 따라 내려가, 물 아래 첫 블록의 위치를 돌려준다.
     * 그 바로 위 물의 하늘빛이 기준 이상일 때만 (물속은 한 칸마다 하늘빛이 줄어 얕은 곳만 해당). 아니면 null.
     */
    private static BlockPos belowSunlitWater(ServerLevel level, LevelChunk chunk, BlockPos top) {
        if (!chunk.getBlockState(top).getFluidState().is(FluidTags.WATER)) {
            return null;
        }
        int minSky = exposedMinSkyLight;
        BlockPos.MutableBlockPos pos = top.mutable();
        // 하늘빛 15 에서 기준까지 줄어드는 칸 수만큼만 내려가면 충분하다
        for (int i = 0; i <= 15 - minSky && pos.getY() > level.getMinBuildHeight(); i++) {
            if (!SunShield.sunlit(level, pos, minSky)) {
                return null;
            }
            pos.move(Direction.DOWN);
            if (!chunk.getBlockState(pos).getFluidState().is(FluidTags.WATER)) {
                return pos.immutable();
            }
        }
        return null;
    }

    /**
     * pos 의 블록이 mode 사슬에 속하면 확률로 진행.
     * inWater 면 waterMultiplier > 0 인 사슬만, 확률에 그 배율을 곱해 진행한다.
     */
    private static void sampleAt(ServerLevel level, LevelChunk chunk, RandomSource random,
                                 List<BlockChain> chains, int stage, int stageMinY, double speed,
                                 int k, ChainMode mode, BlockPos pos, boolean inWater) {
        if (pos.getY() < stageMinY || pos.getY() < level.getMinBuildHeight()) {
            return;
        }
        BlockState state = chunk.getBlockState(pos);
        int code = BlockChains.lookup(state);
        if (code == BlockChains.NONE) {
            return;
        }
        BlockChain chain = chains.get(code >> 8);
        if (chain.mode() != mode || k >= chain.columns()[stage]) {
            return;
        }
        if (inWater) {
            if (chain.waterMultiplier() <= 0) {
                return;
            }
            speed *= chain.waterMultiplier();
        }
        int current = code & 0xFF;
        speed *= neighborFactor(level, pos, code, stage);
        int next = ChainProgress.next(current, BlockChains.limit(chain), chain.step()[stage], chain.jump()[stage],
                chain.floor()[stage], speed, random.nextDouble());
        if (next != current) {
            advance(level, pos, state, chain, next);
        }
    }

    /**
     * SURFACE·TOP 사슬의 이웃 영향: 동서남북 4칸 중 하나라도 같은 사슬의 더 뒤 칸 블록이면 단계별 배율, 아니면 1.
     * code 는 검사한 블록의 사슬 코드 (사슬 번호 << 8 | 칸). 로드되지 않은 이웃은 건너뛴다 (청크를 불러오지 않게).
     */
    private static double neighborFactor(ServerLevel level, BlockPos pos, int code, int stage) {
        double bonus = BlockChains.neighborBonus(stage);
        if (bonus == 1) {
            return 1;
        }
        int chainIndex = code >> 8;
        int current = code & 0xFF;
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            near.setWithOffset(pos, dir);
            if (!level.hasChunkAt(near)) {
                continue;
            }
            int nearCode = BlockChains.lookup(level.getBlockState(near));
            if (nearCode != BlockChains.NONE && nearCode >> 8 == chainIndex && (nearCode & 0xFF) > current) {
                return bonus;
            }
        }
        return 1;
    }

    /**
     * EXPOSED 사슬(암석): 구간마다 무작위 위치를 골라, 공기나 용암에 닿은 사슬 블록을 진행한다.
     * meltSkyOnly 단계에서는 닿은 칸의 하늘빛이 exposedMinSkyLight 이상이어야 한다.
     * 사슬마다 구간당 검사 수는 columns. rockMelting 이 꺼져 있으면 용암 바로 앞에서 멈춘다.
     */
    private static void sampleMelt(ServerLevel level, LevelChunk chunk, RandomSource random,
                                   List<BlockChain> chains, int stage, int stageMinY, int samples, double speed) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        boolean skyOnly = BlockChains.meltSkyOnly(stage);
        int minSky = exposedMinSkyLight;
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < stageMinY) {
                continue;
            }
            for (int k = 0; k < samples; k++) {
                int x = random.nextInt(16);
                int y = random.nextInt(16);
                int z = random.nextInt(16);
                if (baseY + y < stageMinY) {
                    continue;
                }
                BlockState state = section.getBlockState(x, y, z);
                int code = BlockChains.lookup(state);
                DerivedBlock derived = null;
                if (code == BlockChains.NONE) {
                    // 레시피로 만든 블록(화로·돌 계단 등)은 재료 블록과 같은 칸으로 본다
                    derived = BlockChains.derived(state);
                    if (derived == null) {
                        continue;
                    }
                    code = BlockChains.lookup(derived.material().defaultBlockState());
                    if (code == BlockChains.NONE) {
                        continue;
                    }
                }
                BlockChain chain = chains.get(code >> 8);
                if (chain.mode() != ChainMode.EXPOSED || k >= chain.columns()[stage]) {
                    continue;
                }
                int current = code & 0xFF;
                int limit = BlockChains.limit(chain);
                if (current >= limit) {
                    continue;
                }
                // 난수를 먼저 굴려, 이웃 영향을 최대로 받아도 그대로일 블록은 이웃을 보지 않는다 (확률은 같다)
                double roll = random.nextDouble();
                boolean gravelRoll = BlockChains.gravelBranch(chain, current)
                        && random.nextDouble() < BlockChains.gravelChance(stage) * speed;
                double neighborBonus = BlockChains.meltNeighborBonus(stage);
                if (!gravelRoll && ChainProgress.next(current, limit, chain.step()[stage], chain.jump()[stage],
                        chain.floor()[stage], speed * Math.max(1, neighborBonus), roll) == current) {
                    continue;
                }
                BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                boolean exposed = false;
                boolean lavaNear = false;
                boolean magmaNear = false;
                boolean waterNear = false;
                for (Direction dir : DIRECTIONS) {
                    neighbor.setWithOffset(pos, dir);
                    int nx = x + dir.getStepX();
                    int ny = y + dir.getStepY();
                    int nz = z + dir.getStepZ();
                    BlockState near;
                    if (((nx | ny | nz) & ~15) == 0) {
                        near = section.getBlockState(nx, ny, nz); // 같은 구간이면 월드를 거치지 않고 바로 읽는다
                    } else if (((nx | nz) & ~15) == 0) {
                        near = chunk.getBlockState(neighbor);
                    } else if (level.hasChunkAt(neighbor)) {
                        near = level.getBlockState(neighbor);
                    } else {
                        continue;
                    }
                    boolean lava = near.getFluidState().is(FluidTags.LAVA);
                    lavaNear |= lava;
                    magmaNear |= near.is(MAGMA);
                    waterNear |= near.getFluidState().is(FluidTags.WATER);
                    if (!near.isAir() && !lava) {
                        continue;
                    }
                    if (skyOnly && !SunShield.sunlit(level, neighbor, minSky)) {
                        continue;
                    }
                    exposed = true;
                }
                if (!exposed || (waterNear && state.is(BlockChains.NEEDS_DRY))) {
                    continue;
                }
                // 이웃 영향: 마그마가 되기 전의 돌은 옆에 마그마·용암이, 마그마는 옆에 용암이 있으면 더 빨리
                double chance = speed;
                boolean isMagma = state.is(MAGMA);
                if (isMagma ? lavaNear : lavaNear || magmaNear) {
                    chance *= neighborBonus;
                }
                int next = ChainProgress.next(current, limit, chain.step()[stage], chain.jump()[stage],
                        chain.floor()[stage], chance, roll);
                // 자갈 갈림: 마그마가 되지 않은 조약돌은 따로 자갈 확률을 굴린다 (마그마 속도는 그대로)
                boolean toGravel = next == current && gravelRoll;
                if (derived != null && derived.small()) {
                    // 작은 블록(버튼·발판)은 재료 블록이 진행할 때 사라진다
                    if (next > current || toGravel) {
                        place(level, pos, state, Blocks.AIR.defaultBlockState());
                    }
                    continue;
                }
                if (toGravel) {
                    // 자갈은 자기 사슬(기본: 풍화 모래 칸)을 따라간다
                    place(level, pos, state, BlockChains.gravel());
                    continue;
                }
                if (chain.meltAt() > 0 && next >= chain.meltAt()) {
                    next = BlockChains.capForFlow(chain, next, lavaCouldFlow(level, pos));
                }
                if (next > current) {
                    advance(level, pos, state, chain, next);
                }
            }
        }
    }

    /**
     * 하늘빛이 필요한 검사(노출·발화·하늘 아래 암석)를 시작할 Y: 청크 가운데와 네 모서리 지표 높이 중 가장 낮은 값 - 16.
     * 그보다 아래 구간은 하늘빛이 거의 없어 건너뛴다 (지표보다 깊은 협곡은 덜 검사된다).
     */
    private static int skyMinY(LevelChunk chunk) {
        int low = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8);
        low = Math.min(low, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0));
        low = Math.min(low, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 15, 0));
        low = Math.min(low, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 15));
        low = Math.min(low, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, 15, 15));
        return low - 16;
    }

    /** 이 칸이 용암이 되면 옆이나 아래로 흘러 나가는가. 로드되지 않은 이웃은 막힌 것으로 본다 (청크를 불러오지 않게). */
    private static boolean lavaCouldFlow(ServerLevel level, BlockPos pos) {
        for (Direction dir : DIRECTIONS) {
            if (dir == Direction.UP) {
                continue;
            }
            BlockPos near = pos.relative(dir);
            if (level.hasChunkAt(near) && BlockChains.lavaCanEnter(level.getBlockState(near))) {
                return true;
            }
        }
        return false;
    }

    /** to 블록의 기본 상태에 from 의 같은 상태 값(방향·위아래·물 잠김 등)을 옮긴다. 어느 스레드에서도 호출 가능. */
    public static BlockState withSameProperties(BlockState from, Block to) {
        BlockState out = to.defaultBlockState();
        for (Property<?> property : from.getProperties()) {
            if (out.hasProperty(property)) {
                out = copy(from, out, property);
            }
        }
        return out;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }

    /** 사슬의 target 위치로 바꾼다. dropItems 사슬이 마지막 위치로 가면 아이템을 떨어뜨리며 부순다. */
    private static void advance(ServerLevel level, BlockPos pos, BlockState state, BlockChain chain, int target) {
        if (chain.dropItems() && target == chain.last()) {
            BlockPos breakPos = pos;
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                    && level.getBlockState(pos.below()).is(state.getBlock())) {
                breakPos = pos.below();
            }
            level.destroyBlock(breakPos, true);
            return;
        }
        place(level, pos, state, chain.results()[target]);
    }

    /**
     * 사슬 결과 블록을 놓는다. 두 칸짜리 식물(큰 풀, 큰 꽃 등)은 아래 칸에 결과를 놓고 위 칸은 비운다.
     * 위 칸을 먼저 이웃 갱신 없이 지워서, 반쪽이 부서지며 아이템이 떨어지지 않게 한다.
     */
    public static void place(ServerLevel level, BlockPos pos, BlockState state, BlockState result) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            BlockPos lower = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                    ? pos.below() : pos;
            BlockPos upper = lower.above();
            if (level.getBlockState(upper).is(state.getBlock())) {
                level.setBlock(upper, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (level.getBlockState(lower).is(state.getBlock())) {
                level.setBlock(lower, result, Block.UPDATE_ALL);
            }
            return;
        }
        removeDripstone(level, pos, Direction.DOWN, result);
        removeDripstone(level, pos, Direction.UP, result);
        level.setBlock(pos, result, Block.UPDATE_ALL);
    }

    /**
     * pos 가 result 로 바뀌면 받침을 잃는 뾰족한 점적석 줄(tip 방향으로 자란 것)을 아이템 없이 지운다.
     * 바닐라에 맡기면 칸마다 낙하 엔티티나 아이템이 되어, 점적석 동굴이 무너질 때 수천 개가 쌓인다.
     * 떨어지는 블록(생석회·자갈 등)은 곧 빠질 수 있으므로 받침으로 보지 않는다.
     */
    private static void removeDripstone(ServerLevel level, BlockPos pos, Direction tip, BlockState result) {
        BlockPos.MutableBlockPos cursor = pos.mutable().move(tip);
        BlockState state = level.getBlockState(cursor);
        if (!hangsToward(state, tip)
                || (!(result.getBlock() instanceof FallingBlock) && result.isFaceSturdy(level, pos, tip))) {
            return;
        }
        while (hangsToward(state, tip)) {
            BlockPos current = cursor.immutable();
            BlockState next = level.getBlockState(cursor.move(tip));
            // 끝 칸만 이웃에 알린다 (맞닿아 있던 반대쪽 줄의 끝 모양이 바뀌게)
            int flags = hangsToward(next, tip) ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL;
            level.setBlock(current, state.getFluidState().createLegacyBlock(), flags);
            state = next;
        }
    }

    private static boolean hangsToward(BlockState state, Direction tip) {
        return state.is(Blocks.POINTED_DRIPSTONE) && state.getValue(PointedDripstoneBlock.TIP_DIRECTION) == tip;
    }

    /**
     * 구간 곳곳을 검사해, 최소 위치보다 뒤에 있는 블록을 즉시 최소 위치로 올린다.
     * waterMinY 가 OFF 가 아니면 그 높이 이상의 물이 든 블록도 검사해,
     * 즉시 증발 높이 이상이거나 햇빛 드는 흐르는 물이면 증발시킨다 (WaterEvaporation.floorCheck).
     */
    private static void enforceFloor(ServerLevel level, LevelChunk chunk, RandomSource random,
                                     List<BlockChain> chains, int stage, int stageMinY, int samples, int waterMinY) {
        int lowest = Math.min(stageMinY, waterMinY);
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < lowest) {
                continue;
            }
            for (int k = 0; k < samples; k++) {
                int x = random.nextInt(16);
                int y = random.nextInt(16);
                int z = random.nextInt(16);
                if (baseY + y < lowest) {
                    continue;
                }
                BlockState state = section.getBlockState(x, y, z);
                int code = BlockChains.lookup(state);
                if (code == BlockChains.NONE) {
                    if (baseY + y >= waterMinY) {
                        WaterEvaporation.floorCheck(level, chunk, new BlockPos(minX + x, baseY + y, minZ + z), state,
                                stage);
                    }
                    if (baseY + y < stageMinY) {
                        continue;
                    }
                    // 벌레 먹은 블록: 단계별 확률로 원래 블록으로 (이후 그 블록의 사슬이 이어 간다)
                    BlockState host = infestedHost(state);
                    if (host != null) {
                        if (random.nextDouble() < infestedChance[stage]) {
                            level.setBlock(new BlockPos(minX + x, baseY + y, minZ + z), host, Block.UPDATE_ALL);
                        }
                        continue;
                    }
                    // 이끼 낀 계단 등: 재료(이끼 낀 블록)의 최소 위치를 넘었으면 바로 이끼를 벗긴다
                    DerivedBlock derived = BlockChains.derived(state);
                    if (derived != null && derived.counterpart() != null) {
                        int materialCode = BlockChains.lookup(derived.material().defaultBlockState());
                        if (materialCode != BlockChains.NONE) {
                            BlockChain chain = chains.get(materialCode >> 8);
                            if ((materialCode & 0xFF) < Math.min(chain.floor()[stage], BlockChains.limit(chain))) {
                                level.setBlock(new BlockPos(minX + x, baseY + y, minZ + z),
                                        withSameProperties(state, derived.counterpart()), Block.UPDATE_ALL);
                            }
                        }
                    }
                    continue;
                }
                if (baseY + y < stageMinY) {
                    continue;
                }
                BlockChain chain = chains.get(code >> 8);
                int floor = Math.min(chain.floor()[stage], BlockChains.limit(chain));
                if ((code & 0xFF) < floor) {
                    BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                    if (chain.meltAt() > 0 && floor >= chain.meltAt()) {
                        floor = BlockChains.capForFlow(chain, floor, lavaCouldFlow(level, pos));
                    }
                    if ((code & 0xFF) < floor) {
                        advance(level, pos, state, chain, floor);
                    }
                }
            }
        }
    }
}