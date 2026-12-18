package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.entity.FallingMeteor;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorBody;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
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
    /** 떨어지는 메테오에 닿은 엔티티를 부수는가, 생물이 받는 피해 */
    private static volatile boolean smashEntities = true;
    private static volatile float entityDamage = 100.0f;
    private static final ResourceKey<DamageType> METEOR_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SolarApocalypsePlus.id("meteor"));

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

    public static void configureEntities(boolean smash, double damage) {
        smashEntities = smash;
        entityDamage = (float) damage;
    }

    /** 메테오가 엔티티와 부딪히는 반지름: 뚫고 지나간 자리와 같은 크기 (1·1.5·2) */
    private static double hitRadius(MeteorSize size) {
        return 1.0 + 0.5 * size.ordinal();
    }

    /**
     * 이번 틱에 메테오가 지나가는 길(from → to, 크기만큼 굵게)에 닿은 엔티티를 부순다. 메테오는 멈추지 않는다.
     * 생물이 아닌 것(우주선·보트·광산 수레·갑옷 거치대·떨어진 아이템 등)은 남기는 것 없이 사라지고, 타고 있던 것은 내린다.
     * 생물은 방어구를 무시하는 큰 피해를 받는다. 크리에이티브·관전 플레이어, #meteor/immune, 다른 메테오는 제외.
     */
    public static void smashEntities(ServerLevel level, FallingMeteor meteor, Vec3 from, Vec3 to) {
        if (!smashEntities) {
            return;
        }
        double radius = hitRadius(meteor.getSize());
        // 빠르게 움직이는 엔티티(출발하는 우주선 등)도 찾도록 넉넉하게
        AABB sweep = new AABB(from, to).inflate(radius + MAX_ENTITY_STEP);
        List<Entity> hits = level.getEntities(meteor, sweep, entity -> entity.isAlive()
                && !(entity instanceof FallingMeteor)
                && !entity.getType().is(ModTags.METEOR_IMMUNE)
                && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()))
                && touches(entity, from, to, radius));
        for (Entity entity : hits) {
            if (!entity.isAlive()) {
                continue;
            }
            if (entity instanceof LivingEntity living) {
                if (entityDamage > 0.0f) {
                    living.hurt(meteorDamage(level), entityDamage);
                }
            } else {
                entity.ejectPassengers();
                entity.discard();
            }
        }
    }

    /** 엔티티가 한 틱에 움직이는 거리로 보는 최대값 (넓게 찾는 범위) */
    private static final double MAX_ENTITY_STEP = 16.0;

    /**
     * 엔티티 상자를 반지름만큼 키운 것이 메테오의 이번 틱 길과 만나는가.
     * 엔티티도 이번 틱에 움직였으면(출발하는 우주선 등) 서로 스쳐 지나가 놓치지 않도록, 엔티티가 틱 처음 자리에
     * 멈춰 있다고 보고 메테오가 상대 이동(메테오 이동 − 엔티티 이동)만큼 움직인 길로도 확인한다.
     * 메테오와 엔티티 중 누가 먼저 움직였는지 모르므로 지금 자리 기준도 함께 확인한다.
     */
    private static boolean touches(Entity entity, Vec3 from, Vec3 to, double radius) {
        AABB box = entity.getBoundingBox().inflate(radius);
        if (segmentHits(box, from, to)) {
            return true;
        }
        Vec3 step = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        if (step.lengthSqr() < 1.0E-6) {
            return false;
        }
        AABB start = box.move(step.reverse());
        return segmentHits(start, from, from.add(to.subtract(from)).subtract(step))
                || segmentHits(start, from.subtract(step), to.subtract(step));
    }

    private static boolean segmentHits(AABB box, Vec3 from, Vec3 to) {
        return box.contains(from) || box.contains(to) || box.clip(from, to).isPresent();
    }

    private static DamageSource meteorDamage(ServerLevel level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(METEOR_DAMAGE));
    }

    /**
     * 1초마다 서버 틱에서 부른다. 오버월드와 행성 기후 목록의 곳(39-5)에서, 그곳의 단계(최대 단계까지)의 간격을
     * 메테오 배율로 나눈 평균 간격으로 떨어진다. 배율 0 이면 없음.
     */
    public static void tick(MinecraftServer server) {
        if (!enabled || ApocalypseData.get(server).isRestored()) {
            return;
        }
        Stage stage = Apocalypse.current(server).stage();
        int viewDistance = server.getPlayerList().getViewDistance();
        for (ServerLevel level : server.getAllLevels()) {
            PlanetClimate.Planet planet = PlanetClimate.blockPlanet(level);
            if (planet == null || planet.meteorRate() <= 0 || level.players().isEmpty()) {
                continue;
            }
            double seconds = intervalSeconds[PlanetClimate.blockStage(level, stage).ordinal()];
            if (seconds > 0) {
                tick(level, seconds / planet.meteorRate(), viewDistance);
            }
        }
    }

    /** 한 차원: 플레이어 시야 안의 청크에 평균 seconds 초(기준 청크 수)마다 하나. */
    private static void tick(ServerLevel level, double seconds, int viewDistance) {
        List<ChunkPos> chunks = tickingChunks(level, viewDistance);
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

    /** 수평으로 가장 가까운 플레이어의 Y. 없으면 해수면. */
    private static int nearestPlayerY(ServerLevel level, int x, int z) {
        int y = level.getSeaLevel();
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - (x + 0.5);
            double dz = player.getZ() - (z + 0.5);
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                y = player.getBlockY();
            }
        }
        return y;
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
        if (surface <= level.getMinBuildHeight()) {
            // 땅이 없는 열 (궤도): 가장 가까운 플레이어 높이(우주 정거장)를 지나 아래 허공으로 빠지게
            surface = nearestPlayerY(level, x, z);
        }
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
        MeteorData.get(level).add(center, size, level.getGameTime());
    }
}
