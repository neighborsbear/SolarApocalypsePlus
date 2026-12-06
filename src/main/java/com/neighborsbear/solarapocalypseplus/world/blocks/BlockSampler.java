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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * 플레이어 주변의 로드된 청크(렌더 거리)에서 블록 사슬을 진행시킨다.
 * 1) 지표 검사: 무작위 열의 맨 위 블록을 확률로 한두 칸 전진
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

        int columns = 0;
        boolean anyFloor = false;
        for (BlockChain chain : chains) {
            if (chain.mode() == ChainMode.SURFACE) {
                columns = Math.max(columns, chain.columns()[stage]);
            }
            anyFloor |= chain.floor()[stage] > 0;
        }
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
                        sampleSurface(level, chunk, random, chains, stage, stageMinY, columns, speed);
                    }
                    if (floorSamples > 0) {
                        enforceFloor(level, chunk, random, chains, stage, stageMinY, floorSamples);
                    }
                }
            }
        }
    }

    /** 무작위 열의 맨 위 블록(나뭇잎 무시)을 사슬에 따라 진행. 물이 맨 위면 해당 없음. */
    private static void sampleSurface(ServerLevel level, LevelChunk chunk, RandomSource random,
                                      List<BlockChain> chains, int stage, int stageMinY, int columns, double speed) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        for (int k = 0; k < columns; k++) {
            int x = random.nextInt(16);
            int z = random.nextInt(16);
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < stageMinY || y < level.getMinBuildHeight()) {
                continue;
            }
            BlockPos pos = new BlockPos(minX + x, y, minZ + z);
            int code = BlockChains.lookup(chunk.getBlockState(pos));
            if (code == BlockChains.NONE) {
                continue;
            }
            BlockChain chain = chains.get(code >> 8);
            if (chain.mode() != ChainMode.SURFACE || k >= chain.columns()[stage]) {
                continue;
            }
            int pos0 = code & 0xFF;
            int next = ChainProgress.next(pos0, chain.last(),
                    Math.min(1.0, chain.step()[stage] * speed),
                    Math.min(1.0, chain.jump()[stage] * speed),
                    Math.min(1.0, chain.finalStep()[stage] * speed),
                    chain.floor()[stage], random.nextDouble());
            if (next != pos0) {
                level.setBlock(pos, chain.results()[next], Block.UPDATE_ALL);
            }
        }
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
                int code = BlockChains.lookup(section.getBlockState(x, y, z));
                if (code == BlockChains.NONE) {
                    continue;
                }
                BlockChain chain = chains.get(code >> 8);
                int floor = Math.min(chain.floor()[stage], chain.last());
                if ((code & 0xFF) < floor) {
                    level.setBlock(new BlockPos(minX + x, baseY + y, minZ + z), chain.results()[floor], Block.UPDATE_ALL);
                }
            }
        }
    }
}