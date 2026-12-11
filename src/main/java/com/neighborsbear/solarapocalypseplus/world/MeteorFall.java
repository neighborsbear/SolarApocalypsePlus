package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModEntities;
import com.neighborsbear.solarapocalypseplus.world.entity.FallingMeteor;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorBody;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 하늘에서 떨어지는 메테오. 서버 스레드에서만.
 * 1초마다 오버월드 플레이어마다 단계별 확률로 주변에 하나를 떨어뜨린다.
 */
public final class MeteorFall {
    /** 메테오가 나타나는 높이 (목표 지표 위) */
    private static final double START_HEIGHT = 100.0;
    /** 틱당 이동 거리 (블록) */
    private static final double SPEED = 2.5;

    private static volatile boolean enabled = true;
    /** 단계별 플레이어당 평균 간격 (분). 0 이하 = 떨어지지 않음 */
    private static volatile double[] intervalMinutes = new double[Stage.values().length];
    private static volatile int[] sizeWeights = {6, 3, 1};
    private static volatile float[] explosionPower = {3.0f, 5.0f, 7.0f};
    private static volatile int minDistance = 24;
    private static volatile int maxDistance = 128;

    private MeteorFall() {
    }

    public static void configure(boolean newEnabled, double[] newIntervals, int[] newWeights, double[] newPower,
                                 int newMin, int newMax) {
        enabled = newEnabled;
        intervalMinutes = newIntervals.clone();
        sizeWeights = newWeights.clone();
        float[] power = new float[newPower.length];
        for (int i = 0; i < power.length; i++) {
            power[i] = (float) newPower[i];
        }
        explosionPower = power;
        minDistance = Math.min(newMin, newMax);
        maxDistance = Math.max(newMin, newMax);
    }

    /** 1초마다 서버 틱에서 부른다. */
    public static void tick(MinecraftServer server) {
        if (!enabled || ApocalypseData.get(server).isRestored()) {
            return;
        }
        Stage stage = Apocalypse.current(server).stage();
        double minutes = intervalMinutes[stage.ordinal()];
        if (minutes <= 0) {
            return;
        }
        double chancePerSecond = 1.0 / (minutes * 60.0);
        ServerLevel level = server.overworld();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || level.random.nextDouble() >= chancePerSecond) {
                continue;
            }
            spawnNear(level, player, randomSize(level.random));
        }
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

    /** 플레이어 주변 무작위 지표에 떨어뜨린다. 플레이어 쪽에서 바깥으로 날아간다. 실패하면 false. */
    public static boolean spawnNear(ServerLevel level, ServerPlayer player, MeteorSize size) {
        RandomSource random = level.random;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
        double dx = Math.cos(angle);
        double dz = Math.sin(angle);
        int x = Mth.floor(player.getX() + dx * distance);
        int z = Mth.floor(player.getZ() + dz * distance);
        return launch(level, x, z, new Vec3(dx, 0.0, dz), size);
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
