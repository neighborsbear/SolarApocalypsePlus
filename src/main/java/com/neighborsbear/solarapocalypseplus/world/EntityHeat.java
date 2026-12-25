package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * 비생물 엔티티의 열기 (14-1, 14-2).
 * 떨어진 아이템 발화, 눈덩이 증발, 액자·그림·갑옷 거치대·보트·광산 카트 파괴, 투사체 발화.
 * 판정은 생물과 같은 위험선(fireSky + 하늘 노출, fireMinY)을 쓴다. 서버 스레드에서만 호출.
 * 타는 것(heat/burns): 위험 구역에 들어오자마자 불이 보이고(피해 없음), 경고 시간이 지나면 실제로 탄다(부서진다).
 * heat/immune 태그의 엔티티는 다른 태그에 들어 있어도 건너뛴다.
 */
public final class EntityHeat {
    private static final String EXPOSED_KEY = "SolarApocalypsePlusExposed";
    /** 위험 구역에서 불이 붙은 투사체 표시. 이 표시가 있는 것만 블록에 불을 놓는다. */
    private static final String IGNITED_KEY = "SolarApocalypsePlusIgnited";
    /** 투사체에 붙이는 불 시간(초). 바닐라 화염 마법 화살과 같다. */
    private static final int PROJECTILE_FIRE_SECONDS = 100;
    /** 파괴할 때 한 번에 주는 불 피해. 보트·광산 카트는 한 번(피해×10 > 40)에 부서진다. */
    private static final float DESTROY_DAMAGE = 5.0F;
    /** 액자(아이템 → 액자)와 갑옷 거치대(4씩 닳음)를 부수는 데 충분한 횟수 */
    private static final int DESTROY_HITS = 8;

    private static volatile boolean enabled = true;
    private static volatile Stage startStage = Stage.STAGE_3;
    private static volatile int interval = 20;
    /** 단계별 불 표시 시간(초) 기본값: 유예~2단계는 쓰이지 않음, 3단계 5, 4단계 3, 라스트 1, 종말 0 */
    public static final int[] DEFAULT_WARNING_SECONDS = {5, 5, 5, 5, 3, 1, 0};
    private static volatile int[] itemWarningTicks = toTicks(DEFAULT_WARNING_SECONDS);
    private static volatile int[] objectWarningTicks = toTicks(DEFAULT_WARNING_SECONDS);
    private static volatile boolean spreadFire = true;

    private EntityHeat() {
    }

    public static void configure(boolean on, Stage start, int checkInterval, int[] itemWarningSeconds,
                                 int[] objectWarningSeconds, boolean projectilesSpreadFire) {
        enabled = on;
        startStage = start;
        interval = Math.max(1, checkInterval);
        itemWarningTicks = toTicks(itemWarningSeconds);
        objectWarningTicks = toTicks(objectWarningSeconds);
        spreadFire = projectilesSpreadFire;
    }

    private static int[] toTicks(int[] seconds) {
        int[] ticks = new int[seconds.length];
        for (int i = 0; i < ticks.length; i++) {
            ticks[i] = Math.max(0, seconds[i]) * 20;
        }
        return ticks;
    }

    public static void tick(ServerLevel level) {
        if (!enabled || level.dimension() != Level.OVERWORLD) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (ApocalypseData.get(server).isRestored()) {
            return;
        }
        Stage stage = Apocalypse.current(server).stage();
        if (stage.ordinal() < startStage.ordinal()) {
            return;
        }
        DangerLine line = HeatSystem.danger().get(stage);
        if (!line.fireSky() && line.fireMinY() >= DangerLine.OFF) {
            return;
        }

        int period = interval;
        long time = level.getGameTime();
        int itemWarn = itemWarningTicks[stage.ordinal()];
        int objectWarn = objectWarningTicks[stage.ordinal()];
        // 순회 중에 엔티티를 지우거나 만들지 않도록 먼저 모은다
        List<Entity> evaporate = new ArrayList<>();
        List<Entity> projectiles = new ArrayList<>();
        List<Entity> checks = new ArrayList<>();
        List<Entity> burnNow = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.isRemoved() || entity.getType().is(ModTags.HEAT_UNAFFECTED)) {
                continue;
            }
            // 엔티티가 움직이지 않는 청크(시야 바깥)의 것은 건너뛴다: 물·하늘을 검사하면 그 청크가 계속 로드된 채 남는다
            if (!level.isPositionEntityTicking(entity.blockPosition())) {
                continue;
            }
            if (entity.getType().is(ModTags.HEAT_EVAPORATES)) {
                evaporate.add(entity); // 날아가는 시간이 짧아 매 틱 검사
            } else if (entity.getType().is(ModTags.HEAT_IGNITES)) {
                projectiles.add(entity); // 위와 같은 이유로 매 틱 검사
            } else if (entity.getType().is(ModTags.HEAT_BURNS)) {
                int warnEnd;
                if (entity instanceof ItemEntity item) {
                    if (immune(item)) {
                        continue;
                    }
                    warnEnd = itemWarn;
                } else {
                    warnEnd = objectWarn;
                }
                if ((time + entity.getId()) % period == 0) {
                    checks.add(entity);
                }
                CompoundTag data = entity.getPersistentData();
                if (!data.contains(EXPOSED_KEY)) {
                    // 처음 들어온 것은 검사 주기를 기다리지 않고 바로 불이 보이게 한다
                    if (entity.isInWaterRainOrBubble() || !inDanger(level, line, entity)) {
                        continue;
                    }
                    data.putInt(EXPOSED_KEY, 0);
                    if (warnEnd == 0) {
                        burnNow.add(entity); // 불 표시 시간 0: 바로 탄다
                    }
                }
                // 경고 중: 불만 보이게 한다. 바닐라는 엔티티 틱에서 실제 불이 없으면 표시를 끄지만,
                // 엔티티 데이터는 다음 틱의 엔티티 틱보다 먼저 전송되므로 틱 끝에 다시 켜면 계속 보인다.
                if (data.getInt(EXPOSED_KEY) < warnEnd) {
                    entity.setSharedFlagOnFire(true);
                }
            }
        }

        for (Entity entity : evaporate) {
            if (!entity.isInWaterRainOrBubble() && inDanger(level, line, entity)) {
                level.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY(), entity.getZ(),
                        4, 0.1, 0.1, 0.1, 0.01);
                entity.discard();
            }
        }

        for (Entity entity : projectiles) {
            // 박혀서 멈춘 화살에는 붙이지 않는다
            if (entity.getDeltaMovement().lengthSqr() < 0.01 || entity.isInWaterRainOrBubble()
                    || !inDanger(level, line, entity)) {
                continue;
            }
            if (!entity.isOnFire()) {
                entity.igniteForSeconds(PROJECTILE_FIRE_SECONDS);
            }
            entity.getPersistentData().putBoolean(IGNITED_KEY, true);
        }

        for (Entity entity : burnNow) {
            burn(level, entity, period);
        }

        for (Entity entity : checks) {
            if (entity.isRemoved()) {
                continue;
            }
            CompoundTag data = entity.getPersistentData();
            if (entity.isInWaterRainOrBubble() || !inDanger(level, line, entity)) {
                if (data.contains(EXPOSED_KEY)) {
                    data.remove(EXPOSED_KEY);
                    // 광산 카트·액자·그림은 엔티티 틱에서 불 표시를 끄지 않으므로 직접 끈다
                    if (!(entity instanceof ItemEntity)) {
                        entity.setSharedFlagOnFire(false);
                    }
                }
                continue;
            }
            int exposed = data.getInt(EXPOSED_KEY) + period;
            data.putInt(EXPOSED_KEY, exposed);
            int warnEnd = entity instanceof ItemEntity ? itemWarn : objectWarn;
            if (exposed >= warnEnd) {
                burn(level, entity, period);
            }
        }
    }

    /**
     * 아이템: 불을 붙인다. 바닐라 불 피해로 체력이 닳아 사라진다. 그 사이에 주우면 건질 수 있다.
     * 그 밖: 불 피해로 부순다. 바닐라 파괴 처리대로 자신과 내용물(액자 속 아이템, 상자 보트·카트의 상자 내용물,
     * 거치대 장비)이 떨어진다. TNT 광산 카트는 바닐라대로 불이 붙어 터진다.
     */
    private static void burn(ServerLevel level, Entity entity, int period) {
        if (entity instanceof ItemEntity) {
            entity.igniteForSeconds(Math.max(1, period / 20) + 2);
            return;
        }
        DamageSource source = level.damageSources().onFire();
        boolean armorStand = entity instanceof ArmorStand;
        // 보이지 않거나 고정된 것(투명 거치대, 고정 액자)은 바닐라가 피해를 막으므로 남는다
        for (int i = 0; i < DESTROY_HITS && !entity.isRemoved(); i++) {
            entity.hurt(source, DESTROY_DAMAGE);
        }
        if (armorStand && entity.isRemoved()
                && level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            // 바닐라 불 파괴는 거치대 자신을 떨어뜨리지 않는다 (장비만). 구상대로 거치대도 떨어뜨린다.
            ItemStack stand = new ItemStack(Items.ARMOR_STAND);
            if (entity.hasCustomName()) {
                stand.set(DataComponents.CUSTOM_NAME, entity.getCustomName());
            }
            entity.spawnAtLocation(stand);
        }
    }

    /**
     * 위험 구역에서 불이 붙은 투사체가 불에 타는 블록에 박히면 맞은 면 앞에 불을 놓는다.
     * 바닐라 화염 화살은 블록에 불을 놓지 않으므로(TNT·모닥불 제외) 직접 놓는다.
     */
    public static void onProjectileHit(Projectile projectile, HitResult hit) {
        if (!enabled || !spreadFire || !(projectile.level() instanceof ServerLevel level)
                || hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult blockHit)) {
            return;
        }
        if (!projectile.isOnFire() || !projectile.getPersistentData().getBoolean(IGNITED_KEY)) {
            return;
        }
        BlockPos pos = blockHit.getBlockPos();
        Direction face = blockHit.getDirection();
        if (!level.getBlockState(pos).isFlammable(level, pos, face)) {
            return;
        }
        BlockPos firePos = pos.relative(face);
        if (BaseFireBlock.canBePlacedAt(level, firePos, face)) {
            level.setBlock(firePos, BaseFireBlock.getState(level, firePos), 11);
        }
    }

    /**
     * 위험 구역에서 불이 붙었던 아이템이 불에 타 사라졌는가 (도전과제용). 주워지거나 합쳐지면 아이템이 비어 있고,
     * 청크가 내려가면 DISCARDED가 아니므로 걸리지 않는다.
     */
    public static boolean burnedAway(ItemEntity item) {
        return !item.level().isClientSide && item.getRemovalReason() == Entity.RemovalReason.DISCARDED
                && !item.getItem().isEmpty() && item.isOnFire()
                && item.getPersistentData().contains(EXPOSED_KEY);
    }

    /** 내화성 아이템(네더라이트 등)과 immune_items 태그는 타지 않는다. */
    private static boolean immune(ItemEntity item) {
        return item.fireImmune() || item.getItem().is(ModTags.HEAT_IMMUNE_ITEMS);
    }

    /** 생물과 같은 발화 조건: 낮의 하늘 노출(fireSky 단계) 또는 발화선 이상. */
    private static boolean inDanger(ServerLevel level, DangerLine line, Entity entity) {
        if (entity.getY() >= line.fireMinY()) {
            return true;
        }
        if (!line.fireSky() || !level.isDay()) {
            return false;
        }
        BlockPos pos = entity.blockPosition();
        return level.canSeeSky(pos) && !level.isRainingAt(pos);
    }
}
