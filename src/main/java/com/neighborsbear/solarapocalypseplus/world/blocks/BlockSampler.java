package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.ChainProgress;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;

import java.util.List;

/**
 * 플레이어 주변의 로드된 청크(렌더 거리)에서 블록 사슬을 진행시킨다.
 * 1) 지표 검사: 무작위 열의 맨 위 블록을 확률로 한두 칸 전진
 *    (SURFACE 사슬은 나뭇잎을 무시한 맨 위, TOP 사슬은 잎·풀까지 포함한 맨 위)
 *    같은 열의 진짜 맨 위 블록이 #heat/ignites 이면 낮·비 아님일 때 단계별 확률로 옆 빈칸에 불을 놓는다
 * 2) 노출 검사: 구간 곳곳을 검사해, 하늘빛이 드는 공기에 닿은 TOP 사슬 블록(잎·식물 옆면 등)을 확률로 진행
 * 3) 최소 위치 정리: 구간 곳곳을 검사해 최소 위치보다 뒤에 있는 블록을 즉시 올림
 */
public final class BlockSampler {
    public static final int OFF = 2048;
    /** 단계별 블록 변형 시작 Y 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final int[] DEFAULT_MIN_Y = {OFF, 63, 63, 8, -16, -16, -56};
    /** 하늘 아래 발화 확률 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_SKY_IGNITION = {0, 0, 0, 0.0005, 0.002, 0.01, 0.01};
    /** 하늘 아래에서 불이 붙는 블록 */
    public static final TagKey<Block> IGNITES = TagKey.create(Registries.BLOCK, SolarApocalypsePlus.id("heat/ignites"));

    private static final Direction[] DIRECTIONS = Direction.values();

    private static volatile boolean enabled = true;
    private static volatile int radius = 0;
    private static volatile int floorSamplesPerSection = 5;
    private static volatile double speedMultiplier = 1.0;
    private static volatile int[] minY = DEFAULT_MIN_Y.clone();
    private static volatile double[] skyIgnition = DEFAULT_SKY_IGNITION.clone();
    private static volatile int exposedSamplesPerSection = 2;
    private static volatile int exposedMinSkyLight = 10;

    private BlockSampler() {
    }

    public static void configure(boolean isEnabled, int chunkRadius, int floorSamples, double speed, int[] stageMinY,
                                 double[] stageSkyIgnition, int exposedSamples, int exposedSkyLight) {
        skyIgnition = stageSkyIgnition.clone();
        exposedSamplesPerSection = exposedSamples;
        exposedMinSkyLight = exposedSkyLight;
        enabled = isEnabled;
        radius = chunkRadius;
        floorSamplesPerSection = floorSamples;
        speedMultiplier = speed;
        minY = stageMinY.clone();
    }

    /** 이 단계에서 블록이 변하기 시작하는 Y. 청크 생성 처리에서도 쓴다. */
    public static int minY(Stage stage) {
        return minY[stage.ordinal()];
    }

    /** 서버 레벨 틱마다 호출. */
    public static void tick(ServerLevel level) {
        if (!enabled || level.dimension() != Level.OVERWORLD || level.players().isEmpty()) {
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
        int stage = Apocalypse.current(server).stage().ordinal();
        int stageMinY = minY[stage];
        if (stageMinY >= OFF) {
            return;
        }

        int surfaceColumns = 0;
        int topColumns = 0;
        boolean anyFloor = false;
        boolean anyExposed = false;
        for (BlockChain chain : chains) {
            if (chain.mode() == ChainMode.SURFACE) {
                surfaceColumns = Math.max(surfaceColumns, chain.columns()[stage]);
            } else if (chain.mode() == ChainMode.TOP) {
                topColumns = Math.max(topColumns, chain.columns()[stage]);
                for (double p : chain.step()[stage]) {
                    anyExposed |= p > 0;
                }
            }
            anyFloor |= chain.floor()[stage] > 0;
        }
        int columns = Math.max(surfaceColumns, topColumns);
        double ignition = skyIgnition[stage] > 0 && level.isDay()
                && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK) ? skyIgnition[stage] : 0;
        int floorSamples = anyFloor ? floorSamplesPerSection : 0;
        int exposedSamples = anyExposed ? exposedSamplesPerSection : 0;
        if (columns == 0 && floorSamples == 0 && exposedSamples == 0) {
            return;
        }

        int r = radius > 0 ? radius : server.getPlayerList().getViewDistance();
        double speed = speedMultiplier;
        RandomSource random = level.getRandom();
        LongOpenHashSet visited = new LongOpenHashSet();
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int cx = center.x + dx;
                    int cz = center.z + dz;
                    if (!visited.add(ChunkPos.asLong(cx, cz))) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) {
                        continue;
                    }
                    if (columns > 0) {
                        sampleSurface(level, chunk, random, chains, stage, stageMinY, surfaceColumns, topColumns,
                                speed, ignition);
                    }
                    if (exposedSamples > 0) {
                        sampleExposed(level, chunk, random, chains, stage, stageMinY, exposedSamples, speed);
                    }
                    if (floorSamples > 0) {
                        enforceFloor(level, chunk, random, chains, stage, stageMinY, floorSamples);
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
                                      int surfaceColumns, int topColumns, double speed, double ignition) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int columns = Math.max(surfaceColumns, topColumns);
        for (int k = 0; k < columns; k++) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            int surfaceY = Integer.MIN_VALUE;
            if (k < surfaceColumns) {
                surfaceY = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                sampleAt(level, chunk, random, chains, stage, stageMinY, speed, k, ChainMode.SURFACE,
                        new BlockPos(minX + x, surfaceY, minZ + z), false);
            }
            if (k < topColumns || ignition > 0) {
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
                if (ignition > 0) {
                    ignite(level, chunk, random, stageMinY, ignition * speed, top);
                }
            }
        }
    }

    /**
     * 구간 곳곳의 무작위 위치가 TOP 사슬 블록이고, 하늘빛이 기준 이상인 공기에 닿아 있으면 확률로 진행.
     * 나무 옆면·아랫면도 시들고, 하늘빛이 안 드는 지하 농장·동굴·실내 안쪽은 그대로다.
     */
    private static void sampleExposed(ServerLevel level, LevelChunk chunk, RandomSource random,
                                      List<BlockChain> chains, int stage, int stageMinY, int samples, double speed) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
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
                if (code == BlockChains.NONE) {
                    continue;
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
                    if (f > factor && level.getBrightness(LightLayer.SKY, neighbor) >= minSky) {
                        factor = f;
                    }
                }
                if (factor <= 0) {
                    continue;
                }
                int current = code & 0xFF;
                int next = ChainProgress.next(current, chain.last(), chain.step()[stage], chain.jump()[stage],
                        chain.floor()[stage], speed * factor, random.nextDouble());
                if (next != current) {
                    advance(level, pos, state, chain, next);
                }
            }
        }
    }

    /** 하늘에 드러난 맨 위 블록이 #heat/ignites 이고 불에 타는 블록이면, 확률로 옆(위·옆·아래) 빈칸 하나에 불을 놓는다. */
    private static void ignite(ServerLevel level, LevelChunk chunk, RandomSource random, int stageMinY,
                               double chance, BlockPos pos) {
        if (pos.getY() < stageMinY || pos.getY() < level.getMinBuildHeight() || random.nextDouble() >= chance) {
            return;
        }
        BlockState state = chunk.getBlockState(pos);
        if (!state.is(IGNITES) || !state.ignitedByLava()) {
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
        if (firePos == null || level.isRainingAt(firePos)) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, firePos);
        if (fire.canSurvive(level, firePos)) {
            level.setBlockAndUpdate(firePos, fire);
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
            if (level.getBrightness(LightLayer.SKY, pos) < minSky) {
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
        int next = ChainProgress.next(current, chain.last(), chain.step()[stage], chain.jump()[stage],
                chain.floor()[stage], speed, random.nextDouble());
        if (next != current) {
            advance(level, pos, state, chain, next);
        }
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
        level.setBlock(pos, result, Block.UPDATE_ALL);
    }

    /** 구간 곳곳을 검사해, 최소 위치보다 뒤에 있는 블록을 즉시 최소 위치로 올린다. */
    private static void enforceFloor(ServerLevel level, LevelChunk chunk, RandomSource random,
                                     List<BlockChain> chains, int stage, int stageMinY, int samples) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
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
                if (code == BlockChains.NONE) {
                    continue;
                }
                BlockChain chain = chains.get(code >> 8);
                int floor = Math.min(chain.floor()[stage], chain.last());
                if ((code & 0xFF) < floor) {
                    advance(level, new BlockPos(minX + x, baseY + y, minZ + z), state, chain, floor);
                }
            }
        }
    }
}