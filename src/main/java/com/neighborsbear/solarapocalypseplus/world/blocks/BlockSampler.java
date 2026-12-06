package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.ChainProgress;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * 플레이어 주변의 로드된 청크(렌더 거리)에서 블록 사슬을 진행시킨다.
 * 1) 지표 검사: 무작위 열의 맨 위 블록을 확률로 한두 칸 전진
 *    (SURFACE 사슬은 나뭇잎을 무시한 맨 위, TOP 사슬은 잎·풀까지 포함한 맨 위)
 * 2) 최소 위치 정리: 구간 곳곳을 검사해 최소 위치보다 뒤에 있는 블록을 즉시 올림
 */
public final class BlockSampler {
    public static final int OFF = 2048;
    /** 단계별 블록 변형 시작 Y 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final int[] DEFAULT_MIN_Y = {OFF, 63, 63, 8, -16, -16, -56};

    private static volatile boolean enabled = true;
    private static volatile int radius = 0;
    private static volatile int floorSamplesPerSection = 5;
    private static volatile double speedMultiplier = 1.0;
    private static volatile int[] minY = DEFAULT_MIN_Y.clone();

    private BlockSampler() {
    }

    public static void configure(boolean isEnabled, int chunkRadius, int floorSamples, double speed, int[] stageMinY) {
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
        for (BlockChain chain : chains) {
            if (chain.mode() == ChainMode.SURFACE) {
                surfaceColumns = Math.max(surfaceColumns, chain.columns()[stage]);
            } else if (chain.mode() == ChainMode.TOP) {
                topColumns = Math.max(topColumns, chain.columns()[stage]);
            }
            anyFloor |= chain.floor()[stage] > 0;
        }
        int columns = Math.max(surfaceColumns, topColumns);
        int floorSamples = anyFloor ? floorSamplesPerSection : 0;
        if (columns == 0 && floorSamples == 0) {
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
                        sampleSurface(level, chunk, random, chains, stage, stageMinY, surfaceColumns, topColumns, speed);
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
                                      int surfaceColumns, int topColumns, double speed) {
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
                        new BlockPos(minX + x, surfaceY, minZ + z));
            }
            if (k < topColumns) {
                int topY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                if (topY != surfaceY) {
                    sampleAt(level, chunk, random, chains, stage, stageMinY, speed, k, ChainMode.TOP,
                            new BlockPos(minX + x, topY, minZ + z));
                }
            }
        }
    }

    /** pos 의 블록이 mode 사슬에 속하면 확률로 진행. */
    private static void sampleAt(ServerLevel level, LevelChunk chunk, RandomSource random,
                                 List<BlockChain> chains, int stage, int stageMinY, double speed,
                                 int k, ChainMode mode, BlockPos pos) {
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
        int current = code & 0xFF;
        int next = ChainProgress.next(current, chain.last(), chain.step()[stage], chain.jump()[stage],
                chain.floor()[stage], speed, random.nextDouble());
        if (next != current) {
            place(level, pos, state, chain.results()[next]);
        }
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
                    place(level, new BlockPos(minX + x, baseY + y, minZ + z), state, chain.results()[floor]);
                }
            }
        }
    }
}