package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * 비생물 엔티티의 열기 (14-1): 떨어진 아이템 발화, 눈덩이 증발.
 * 판정은 생물과 같은 위험선(fireSky + 하늘 노출, fireMinY)을 쓴다. 서버 스레드에서만 호출.
 * 아이템: 위험 구역에 들어오자마자 불이 보이고(피해 없음), 경고 시간이 지나면 실제로 탄다.
 */
public final class EntityHeat {
    private static final String EXPOSED_KEY = "SolarApocalypsePlusExposed";

    private static volatile boolean enabled = true;
    private static volatile Stage startStage = Stage.STAGE_3;
    private static volatile int interval = 20;
    /** 단계별 불 표시 시간(초) 기본값: 유예~2단계는 쓰이지 않음, 3단계 5, 4단계 3, 라스트 1, 종말 0 */
    public static final int[] DEFAULT_WARNING_SECONDS = {5, 5, 5, 5, 3, 1, 0};
    private static volatile int[] warningTicks = toTicks(DEFAULT_WARNING_SECONDS);

    private EntityHeat() {
    }

    public static void configure(boolean on, Stage start, int checkInterval, int[] itemWarningSeconds) {
        enabled = on;
        startStage = start;
        interval = Math.max(1, checkInterval);
        warningTicks = toTicks(itemWarningSeconds);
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
        // 순회 중에 엔티티를 지우지 않도록 먼저 모은다
        List<Entity> evaporate = new ArrayList<>();
        List<ItemEntity> items = new ArrayList<>();
        int warnEnd = warningTicks[stage.ordinal()];
        for (Entity entity : level.getAllEntities()) {
            if (entity.isRemoved()) {
                continue;
            }
            if (entity.getType().is(ModTags.HEAT_EVAPORATES)) {
                evaporate.add(entity); // 날아가는 시간이 짧아 매 틱 검사
            } else if (entity instanceof ItemEntity item && entity.getType().is(ModTags.HEAT_BURNS)
                    && !immune(item)) {
                if ((time + entity.getId()) % period == 0) {
                    items.add(item);
                }
                CompoundTag data = item.getPersistentData();
                if (!data.contains(EXPOSED_KEY)) {
                    // 처음 들어온 아이템은 검사 주기를 기다리지 않고 바로 불이 보이게 한다
                    if (item.isInWaterRainOrBubble() || !inDanger(level, line, item)) {
                        continue;
                    }
                    data.putInt(EXPOSED_KEY, 0);
                    if (warnEnd == 0) {
                        // 불 표시 시간 0: 검사 주기를 기다리지 않고 바로 탄다
                        item.setSecondsOnFire(Math.max(1, period / 20) + 2);
                    }
                }
                // 경고 중: 불만 보이게 한다. 바닐라는 엔티티 틱에서 실제 불이 없으면 표시를 끄지만,
                // 엔티티 데이터는 다음 틱의 엔티티 틱보다 먼저 전송되므로 틱 끝에 다시 켜면 계속 보인다.
                if (data.getInt(EXPOSED_KEY) < warnEnd) {
                    item.setSharedFlagOnFire(true);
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

        for (ItemEntity item : items) {
            if (item.isInWaterRainOrBubble() || !inDanger(level, line, item)) {
                item.getPersistentData().remove(EXPOSED_KEY);
                continue;
            }
            int exposed = item.getPersistentData().getInt(EXPOSED_KEY) + period;
            item.getPersistentData().putInt(EXPOSED_KEY, exposed);
            if (exposed >= warnEnd) {
                // 불이 붙으면 바닐라 불 피해로 체력이 닳아 사라진다. 그 사이에 주우면 건질 수 있다.
                item.setSecondsOnFire(Math.max(1, period / 20) + 2);
            }
        }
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
