package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.DangerLine;
import com.neighborsbear.solarapocalypseplus.core.DoomMode;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;

/**
 * 도전과제 (23단계). 바닐라 조건(제작·설치·아이템 얻기·상태이상)으로 되지 않는 것은
 * JSON에 minecraft:impossible 조건 "done"을 걸고 여기서 직접 준다. 바닐라 API만 쓴다.
 */
public final class SapAdvancements {

    public static final String SUN_IS_STRANGE = "sun_is_strange";
    public static final String STILL_ALIVE = "still_alive";
    public static final String WATER_REFUGE = "water_refuge";
    public static final String THIRST_QUENCHED = "thirst_quenched";
    public static final String WET_HOOD = "wet_hood";
    public static final String WALK_IN_FIRE = "walk_in_fire";
    public static final String BURNED_UP = "burned_up";
    public static final String NO_PARADISE = "no_paradise";
    public static final String UNDERGROUND_HOME = "underground_home";
    public static final String MORLOCK = "morlock";
    public static final String LEAVE_EARTH = "leave_earth";
    public static final String HOLD_THE_STAR = "hold_the_star";
    public static final String BLUE_SUN = "blue_sun";

    private static final String CRITERION = "done";
    private static final String PERSISTED = "PlayerPersisted";
    /** 섬광을 처음 본 오버월드 dayTime. "아직 살아 있다"는 이로부터 하루 뒤. */
    private static final String FLASH_TIME = "SolarApocalypsePlusFlashTime";
    private static final long DAY = 24000L;
    /** "별을 붙잡다"를 받는 장치와의 거리 */
    private static final double STABILIZER_RANGE = 32.0;

    private SapAdvancements() {
    }

    /** 도전과제를 준다. 이미 받았거나 데이터팩에서 빠졌으면 아무 일도 없다. */
    public static void award(ServerPlayer player, String path) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(SolarApocalypsePlus.id(path));
        if (advancement != null) {
            player.getAdvancements().award(advancement, CRITERION);
        }
    }

    private static boolean has(ServerPlayer player, String path) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(SolarApocalypsePlus.id(path));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** 섬광을 봄: "태양이 이상하다", 하루를 세기 시작한다. */
    public static void onFlashSeen(ServerPlayer player) {
        award(player, SUN_IS_STRANGE);
        CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
        if (!persisted.contains(FLASH_TIME)) {
            persisted.putLong(FLASH_TIME, player.server.overworld().getDayTime());
            player.getPersistentData().put(PERSISTED, persisted);
        }
    }

    /** 1초마다: "아직 살아 있다"(섬광 뒤 하루), "젖은 머리", "불 속을 걷는 자"(내열 장비 4부위), "몰록"(종말 단계에 위험선 아래 오버월드). 게임 모드 제한 없음. */
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getDayTime();
        boolean restored = ApocalypseData.get(server).isRestored();
        Stage stage = Apocalypse.current(server).stage();
        DangerLine doomLine = HeatSystem.danger().get(Stage.DOOM);
        boolean doomSurvive = !restored && stage == Stage.DOOM && HeatSystem.doomMode() == DoomMode.SURVIVE;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
            if (persisted.contains(FLASH_TIME)) {
                if (now - persisted.getLong(FLASH_TIME) >= DAY) {
                    award(player, STILL_ALIVE);
                }
            } else if (has(player, SUN_IS_STRANGE)) {
                // 이 단계 전에 섬광을 본 플레이어: 지금부터 센다
                persisted.putLong(FLASH_TIME, now);
                player.getPersistentData().put(PERSISTED, persisted);
            }
            if (player.getItemBySlot(EquipmentSlot.HEAD).is(ModTags.WET_HOODS)) {
                award(player, WET_HOOD);
            }
            if (HeatGear.fullHeatArmor(HeatGear.heatArmorPieces(player))) {
                award(player, WALK_IN_FIRE);
            }
            if (doomSurvive && player.isAlive() && player.level().dimension() == Level.OVERWORLD
                    && player.getY() < doomLine.fireMinY()) {
                award(player, MORLOCK);
            }
        }
    }

    /** 리스폰 지점을 정함: 오버월드 라스트 위험선(기본 Y-16) 아래의 침대면 "땅 밑의 보금자리". */
    public static void onSetSpawn(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (pos.getY() < HeatSystem.danger().get(Stage.LAST).fireMinY()
                && level.getBlockState(pos).getBlock() instanceof BedBlock) {
            award(player, UNDERGROUND_HOME);
        }
    }

    /** 위험 구역에서 불이 붙었던 떨어진 아이템이 타서 사라짐: 던진 플레이어에게 "다 탔다". */
    public static void onItemBurned(ItemEntity item) {
        if (item.getOwner() instanceof ServerPlayer player) {
            award(player, BURNED_UP);
        }
    }

    /** 오버월드 밖에 도착: 두 좌표를 지니고 있으면 "지구를 벗어나라". */
    public static void onChangedDimension(ServerPlayer player) {
        if (player.level().dimension() == Level.OVERWORLD) {
            return;
        }
        boolean sun = false;
        boolean earth = false;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            sun |= stack.is(ModTags.STABILIZER_SUN_COORDINATES);
            earth |= stack.is(ModItems.EARTH_COORDINATES.get());
        }
        if (sun && earth) {
            award(player, LEAVE_EARTH);
        }
    }

    /** 항성 안정화 장치 충전 중: 장치 가까이 있는 플레이어에게 "별을 붙잡다". */
    public static void onStabilizerCharging(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                    <= STABILIZER_RANGE * STABILIZER_RANGE) {
                award(player, HOLD_THE_STAR);
            }
        }
    }

    /** 복원 완료: 복원 섬광을 받는 플레이어(장치가 있는 차원과 오버월드)에게 "푸른 태양". */
    public static void onRestored(ServerLevel deviceLevel) {
        for (ServerPlayer player : deviceLevel.getServer().getPlayerList().getPlayers()) {
            var dimension = player.level().dimension();
            if (dimension == deviceLevel.dimension() || dimension == Level.OVERWORLD) {
                award(player, BLUE_SUN);
            }
        }
    }

    /** 닫힌 차원으로 들어가려다 차원문이 깨짐. */
    public static void onPortalBroken(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            award(player, NO_PARADISE);
        }
    }
}
