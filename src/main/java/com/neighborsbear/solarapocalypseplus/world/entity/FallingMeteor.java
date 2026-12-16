package com.neighborsbear.solarapocalypseplus.world.entity;

import com.neighborsbear.solarapocalypseplus.world.MeteorFall;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 하늘에서 떨어지는 메테오. 정해진 속도로 곧게 날아가다 블록에 닿으면
 * {@link MeteorFall#impact} 로 폭발하고 덩어리를 남긴다. 물과 녹지 않는 블록은 뚫고 지나간다.
 * 지나가는 길에 닿은 엔티티는 부순다 ({@link MeteorFall#smashEntities}).
 */
public class FallingMeteor extends Entity {
    private static final EntityDataAccessor<Integer> SIZE =
            SynchedEntityData.defineId(FallingMeteor.class, EntityDataSerializers.INT);
    /** 이 시간(틱)이 지나도 닿지 않으면 사라진다 */
    private static final int MAX_AGE = 20 * 30;
    /** 클라이언트가 서버 위치에 맞추는 어긋남 (블록). 이보다 작으면 무시한다. */
    private static final double CLIENT_CORRECTION = 4.0;
    /** 한 틱에 뚫고 지나갈 수 있는 블록 수 (틱당 2.5블록이라 넉넉하다) */
    private static final int MAX_CARVES_PER_TICK = 16;

    private int age;

    public FallingMeteor(EntityType<? extends FallingMeteor> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public MeteorSize getSize() {
        MeteorSize[] sizes = MeteorSize.values();
        int ordinal = entityData.get(SIZE);
        return sizes[Math.max(0, Math.min(ordinal, sizes.length - 1))];
    }

    public void setSize(MeteorSize size) {
        entityData.set(SIZE, size.ordinal());
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SIZE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 from = position();
        Vec3 motion = getDeltaMovement();
        Vec3 to = from.add(motion);

        if (level().isClientSide) {
            setPos(to);
            spawnTrail(from, motion);
            return;
        }

        if (++age > MAX_AGE || to.y < level().getMinBuildHeight() - 16) {
            discard();
            return;
        }
        // 날아가는 굉음
        if (age % 10 == 1) {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.WEATHER,
                    6.0f, 0.5f + random.nextFloat() * 0.2f);
        }
        // 지나가는 길의 엔티티(높이 날던 우주선 포함)를 부순다
        MeteorFall.smashEntities((ServerLevel) level(), this, from, to);
        // 아직 월드 위(빌드 높이 밖)면 부딪힐 블록이 없다
        if (from.y < level().getMaxBuildHeight() || to.y < level().getMaxBuildHeight()) {
            // 녹지 않는 블록(풍화·식물·눈 등)과 불에 타는 블록은 부수며 뚫고, 녹는 블록이나 그 밖의 블록에서 멈춘다
            for (int tries = 0; tries < MAX_CARVES_PER_TICK; tries++) {
                BlockHitResult hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, this));
                if (hit.getType() != HitResult.Type.BLOCK) {
                    break;
                }
                BlockPos pos = hit.getBlockPos();
                if (!level().isLoaded(pos)) {
                    discard();
                    return;
                }
                if (MeteorFall.passesThrough((ServerLevel) level(), pos, level().getBlockState(pos))) {
                    MeteorFall.carve((ServerLevel) level(), pos, getSize());
                    continue;
                }
                setPos(hit.getLocation());
                MeteorFall.impact((ServerLevel) level(), this, pos, getSize());
                discard();
                return;
            }
        }
        if (!level().isLoaded(BlockPos.containing(to))) {
            discard();
            return;
        }
        setPos(to);
    }

    /** 지나온 길을 따라 불꽃·연기 꼬리. 멀리서도 보이게 거리 제한 없는 입자로. */
    private void spawnTrail(Vec3 from, Vec3 motion) {
        float scale = 0.6f + getSize().ordinal() * 0.4f;
        for (int i = 0; i < 6; i++) {
            double t = random.nextDouble();
            double x = from.x + motion.x * t + (random.nextDouble() - 0.5) * scale;
            double y = from.y + motion.y * t + (random.nextDouble() - 0.5) * scale;
            double z = from.z + motion.z * t + (random.nextDouble() - 0.5) * scale;
            level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, x, y, z, 0.0, 0.05, 0.0);
            level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true, x, y, z, 0.0, 0.02, 0.0);
        }
        level().addAlwaysVisibleParticle(ParticleTypes.LAVA, true, from.x, from.y, from.z, 0.0, 0.0, 0.0);
    }

    /**
     * 서버 위치 갱신. 클라이언트는 생성 때 받은 위치·속도로 직선 경로를 스스로 따라가므로(서버와 같은 경로),
     * 지연된 서버 위치로 되돌아가며 버벅이지 않게 크게 어긋날 때만 맞춘다.
     */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        if (level().isClientSide && distanceToSqr(x, y, z) < CLIENT_CORRECTION * CLIENT_CORRECTION) {
            return;
        }
        super.lerpTo(x, y, z, yRot, xRot, steps, teleport);
    }

    /** 하늘 멀리서도 보이게 */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 512.0 * 512.0;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setSize(MeteorSize.values()[Math.max(0, Math.min(tag.getInt("Size"), MeteorSize.values().length - 1))]);
        age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Size", getSize().ordinal());
        tag.putInt("Age", age);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
