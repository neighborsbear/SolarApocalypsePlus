package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.entity.FallingMeteor;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorBody;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

import java.util.ArrayList;
import java.util.List;

/**
 * 하늘에서 떨어지는 메테오. 서버 스레드에서만.
 * 1초마다 로드된(엔티티가 움직이는) 오버월드 청크마다 단계별 확률로 떨어뜨린다.
 * 확률은 기준 청크 수(렌더 거리 12인 플레이어 한 명)에서 평균 간격이 설정값이 되게 정한다.
 */
public final class MeteorFall {
    /** 메테오가 나타나는 높이 (목표 지표 위) */
    private static final double START_HEIGHT = 100.0;
    /** 틱당 이동 거리 (블록) */
    private static final double SPEED = 2.5;

    private static volatile boolean enabled = true;
    /** 확률 기준 청크 수: 렌더 거리 12인 플레이어 한 명 (25 × 25) */
    public static final int REFERENCE_CHUNKS = 625;

    /** 단계별 평균 간격 (초, 기준 청크 수에서). 0 이하 = 떨어지지 않음 */
    private static volatile double[] intervalSeconds = new double[Stage.values().length];
    private static volatile int[] sizeWeights = {6, 3, 1};
    private static volatile float[] explosionPower = {3.0f, 5.0f, 7.0f};
    private static volatile int minDistance = 0;

    private MeteorFall() {
    }

    public static void configure(boolean newEnabled, double[] newIntervals, int[] newWeights, double[] newPower,
                                 int newMin) {
        enabled = newEnabled;
        intervalSeconds = newIntervals.clone();
        sizeWeights = newWeights.clone();
        float[] power = new float[newPower.length];
        for (int i = 0; i < power.length; i++) {
            power[i] = (float) newPower[i];
        }
        explosionPower = power;
        minDistance = newMin;
    }

    /** 1초마다 서버 틱에서 부른다. */
    public static void tick(MinecraftServer server) {
        if (!enabled || ApocalypseData.get(server).isRestored()) {
            return;
        }
        Stage stage = Apocalypse.current(server).stage();
        double seconds = intervalSeconds[stage.ordinal()];
        if (seconds <= 0) {
            return;
        }
        ServerLevel level = server.overworld();
        List<ChunkPos> chunks = tickingChunks(level, server.getPlayerList().getViewDistance());
        if (chunks.isEmpty()) {
            return;
        }
        // 기준 청크 수에서 평균 seconds 초마다 하나 → 청크당 초당 1 / (seconds × 기준)
        double expected = chunks.size() / (seconds * REFERENCE_CHUNKS);
        int count = poisson(level.random, expected);
        for (int i = 0; i < count; i++) {
            ChunkPos chunk = chunks.get(level.random.nextInt(chunks.size()));
            int x = chunk.getMinBlockX() + level.random.nextInt(16);
            int z = chunk.getMinBlockZ() + level.random.nextInt(16);
            if (nearPlayer(level, x, z)) {
                continue;
            }
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            Vec3 direction = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
            // 출발 지점이 로드된 곳 밖이면 반대쪽에서 날아오게
            if (!launch(level, x, z, direction, randomSize(level.random))) {
                launch(level, x, z, direction.reverse(), randomSize(level.random));
            }
        }
    }

    /** 오버월드 플레이어들의 시야 거리 안에서 엔티티가 움직이는 청크 (겹치지 않게). */
    private static List<ChunkPos> tickingChunks(ServerLevel level, int viewDistance) {
        LongSet seen = new LongOpenHashSet();
        List<ChunkPos> chunks = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int dx = -viewDistance; dx <= viewDistance; dx++) {
                for (int dz = -viewDistance; dz <= viewDistance; dz++) {
                    ChunkPos pos = new ChunkPos(center.x + dx, center.z + dz);
                    if (!seen.add(pos.toLong())) {
                        continue;
                    }
                    if (level.isPositionEntityTicking(pos.getWorldPosition())) {
                        chunks.add(pos);
                    }
                }
            }
        }
        return chunks;
    }

    private static boolean nearPlayer(ServerLevel level, int x, int z) {
        double limit = (double) minDistance * minDistance;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - (x + 0.5);
            double dz = player.getZ() - (z + 0.5);
            if (dx * dx + dz * dz < limit) {
                return true;
            }
        }
        return false;
    }

    /** 평균 mean 인 포아송 분포에서 뽑기 (mean 이 작을 때용, 넉넉히 상한) */
    private static int poisson(RandomSource random, double mean) {
        if (mean <= 0) {
            return 0;
        }
        double limit = Math.exp(-Math.min(mean, 50.0));
        double product = random.nextDouble();
        int count = 0;
        while (product > limit && count < 100) {
            count++;
            product *= random.nextDouble();
        }
        return count;
    }

    public static MeteorSize randomSize(RandomSource random) {
        int[] weights = sizeWeights;
        MeteorSize[] sizes = MeteorSize.values();
        int total = 0;
        for (int i = 0; i < sizes.length; i++) {
            total += Math.max(0, weights[i]);
        }
        if (total <= 0) {
            return MeteorSize.SMALL;
        }
        int pick = random.nextInt(total);
        for (int i = 0; i < sizes.length; i++) {
            pick -= Math.max(0, weights[i]);
            if (pick < 0) {
                return sizes[i];
            }
        }
        return MeteorSize.SMALL;
    }

    /**
     * 지표 (x, z)를 향해 떨어뜨린다. direction 은 날아가는 수평 방향.
     * 목표와 출발 지점이 엔티티가 움직이는 청크가 아니면 떨어뜨리지 않는다 (청크를 새로 불러오지 않게).
     */
    public static boolean launch(ServerLevel level, int x, int z, Vec3 direction, MeteorSize size) {
        BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
        if (!level.isPositionEntityTicking(column)) {
            return false;
        }
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        Vec3 target = new Vec3(x + 0.5, surface, z + 0.5);

        Vec3 horizontal = new Vec3(direction.x, 0.0, direction.z);
        horizontal = horizontal.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : horizontal.normalize();
        // 수평:수직 = 0.3 ~ 0.6 으로 비스듬히
        double slope = 0.3 + level.random.nextDouble() * 0.3;
        Vec3 start = target.add(horizontal.scale(-START_HEIGHT * slope)).add(0.0, START_HEIGHT, 0.0);
        if (!level.isPositionEntityTicking(BlockPos.containing(start.x, level.getMinBuildHeight(), start.z))) {
            return false;
        }

        FallingMeteor meteor = ModEntities.FALLING_METEOR.get().create(level);
        if (meteor == null) {
            return false;
        }
        meteor.setSize(size);
        meteor.setPos(start);
        meteor.setDeltaMovement(target.subtract(start).normalize().scale(SPEED));
        level.addFreshEntity(meteor);
        return true;
    }

    /**
     * 메테오가 멈추지 않고 뚫고 지나가는 블록인가.
     * 녹지 않는 사슬(풍화·사암·잎·식물·눈·얼음·이끼·탄산염·점토·진흙 등)의 블록, 불에 타는 블록(원목·판자 등),
     * #meteor/passes_through. #meteor/stops 가 우선. 녹는 사슬(돌·흑요석·내화 암석)과 그 밖의 블록에서는 멈춘다.
     */
    public static boolean passesThrough(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(ModTags.METEOR_STOPS) || state.is(Blocks.BEDROCK)) {
            return false;
        }
        return state.is(ModTags.METEOR_PASSES_THROUGH) || BlockChains.inNonMeltingChain(state)
                || state.ignitedByLava() || state.isFlammable(level, pos, Direction.UP);
    }

    /**
     * 뚫고 지나간 자리: 크기만큼(반지름 1·1.5·2) 뚫고 지나갈 수 있는 블록을 공기로 만들고,
     * 가장자리 몇 곳에 불을 붙인다.
     */
    public static void carve(ServerLevel level, BlockPos hit, MeteorSize size) {
        double radius = 1.0 + 0.5 * size.ordinal();
        int r = (int) Math.ceil(radius);
        List<BlockPos> carved = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(hit.offset(-r, -r, -r), hit.offset(r, r, r))) {
            if (pos.distSqr(hit) > radius * radius && !pos.equals(hit)) {
                continue;
            }
            if (!level.isLoaded(pos) || !passesThrough(level, pos, level.getBlockState(pos))) {
                continue;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            carved.add(pos.immutable());
        }
        for (BlockPos pos : carved) {
            if (level.random.nextFloat() < 0.3f && level.getBlockState(pos).isAir()) {
                BlockState fire = BaseFireBlock.getState(level, pos);
                if (fire.canSurvive(level, pos)) {
                    level.setBlock(pos, fire, 3);
                }
            }
        }
    }

    /** 메테오가 블록에 닿았을 때: 불붙는 폭발, 구덩이 바닥에 최근 메테오 덩어리, 위치 기록. */
    public static void impact(ServerLevel level, FallingMeteor meteor, BlockPos hit, MeteorSize size) {
        double x = meteor.getX();
        double y = meteor.getY();
        double z = meteor.getZ();
        float power = explosionPower[size.ordinal()];
        if (power > 0) {
            level.explode(meteor, x, y, z, power, true, Level.ExplosionInteraction.TNT);
        }
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER,
                10.0f, 0.5f + level.random.nextFloat() * 0.2f);

        // 덩어리 절반쯤이 땅에 묻히게
        BlockPos center = hit.below(Math.max(1, Math.round(size.height * 0.5f)));
        MeteorBody.place(level, center, level.random.nextLong(), size, true, null, 3);
        MeteorData.get(level.getServer()).add(center, size, level.getGameTime());
    }
}
