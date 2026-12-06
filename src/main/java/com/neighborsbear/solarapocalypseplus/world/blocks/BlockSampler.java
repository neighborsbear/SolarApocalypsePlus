package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.core.RuleCondition;
import com.neighborsbear.solarapocalypseplus.core.RulePhase;
import com.neighborsbear.solarapocalypseplus.core.StageSchedule;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.List;

/**
 * 플레이어 주변의 로드된 청크에서 무작위 블록을 골라 규칙을 적용한다.
 * 바닐라 랜덤 틱과 같은 원리지만 게임룰과 무관하고, 공기뿐인 구간은 건너뛴다.
 */
public final class BlockSampler {
    private static volatile boolean enabled = true;
    private static volatile int radius = 6;
    private static volatile int samplesPerSection = 1;
    private static volatile double speedMultiplier = 1.0;

    private BlockSampler() {
    }

    public static void configure(boolean isEnabled, int chunkRadius, int samples, double speed) {
        enabled = isEnabled;
        radius = chunkRadius;
        samplesPerSection = samples;
        speedMultiplier = speed;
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
        List<BlockRule> rules = BlockRules.rules();
        if (rules.isEmpty()) {
            return;
        }

        // 이번 틱의 규칙별 확률과 '조건 없음' 여부를 미리 계산
        ProgressState state = Apocalypse.current(server);
        StageSchedule schedule = Apocalypse.schedule();
        double[] chance = new double[rules.size()];
        boolean[] unconditional = new boolean[rules.size()];
        boolean any = false;
        for (BlockRule rule : rules) {
            int i = rule.index();
            RulePhase phase = rule.timing().phase(state.stage());
            if (phase == RulePhase.NONE) {
                continue;
            }
            double c = rule.timing().chanceAt(state, schedule);
            chance[i] = phase == RulePhase.INSTANT ? 1.0 : Math.min(1.0, c * speedMultiplier);
            unconditional[i] = phase == RulePhase.FREE || phase == RulePhase.INSTANT;
            any |= chance[i] > 0;
        }
        if (!any) {
            return;
        }

        RandomSource random = level.getRandom();
        LongOpenHashSet visited = new LongOpenHashSet();
        int r = radius;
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
                    if (chunk != null) {
                        sampleChunk(level, chunk, random, rules, chance, unconditional);
                    }
                }
            }
        }
    }

    private static void sampleChunk(ServerLevel level, LevelChunk chunk, RandomSource random,
                                    List<BlockRule> rules, double[] chance, boolean[] unconditional) {
        LevelChunkSection[] sections = chunk.getSections();
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int samples = samplesPerSection;

        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            if (section.hasOnlyAir()) {
                continue;
            }
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            for (int k = 0; k < samples; k++) {
                int x = random.nextInt(16);
                int y = random.nextInt(16);
                int z = random.nextInt(16);
                int[] matches = BlockRules.rulesFor(section.getBlockState(x, y, z));
                if (matches.length == 0) {
                    continue;
                }
                BlockPos pos = new BlockPos(minX + x, baseY + y, minZ + z);
                for (int index : matches) {
                    if (index >= chance.length || chance[index] <= 0) {
                        continue;
                    }
                    BlockRule rule = rules.get(index);
                    if (!unconditional[index] && !test(level, pos, rule.condition())) {
                        continue;
                    }
                    if (random.nextDouble() < chance[index]) {
                        level.setBlock(pos, rule.result(), Block.UPDATE_ALL);
                        break;
                    }
                }
            }
        }
    }

    private static boolean test(ServerLevel level, BlockPos pos, RuleCondition condition) {
        return switch (condition) {
            case SKY -> level.canSeeSky(pos.above());
            case EXPOSED -> isExposed(level, pos);
        };
    }

    /** 여섯 면 중 하나라도 공기 또는 용암에 닿아 있는가. 로드 안 된 청크는 건너뛴다. */
    private static boolean isExposed(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (!level.hasChunkAt(neighbor)) {
                continue;
            }
            BlockState state = level.getBlockState(neighbor);
            if (state.isAir() || state.getFluidState().is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }
}