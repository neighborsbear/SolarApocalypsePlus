package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.RelayFlames;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 성화대 리스폰: 침대 없이 되살아난 플레이어와 처음 접속한 플레이어를 성화대 옆으로.
 * 종말 END: 오버월드에서 죽은 플레이어는 관전 모드로 되살아난다.
 */
@EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class RespawnEvents {

    /** NeoForge가 죽음 뒤에도 유지해 주는 플레이어 데이터 영역 */
    private static final String PERSISTED = "PlayerPersisted";
    private static final String ENDED = "SolarApocalypsePlusEnded";

    private RespawnEvents() {
    }

    /** 종말 END 중 오버월드에서 죽으면 표시해 둔다 (게임룰은 건드리지 않는다). */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD
                || !HeatSystem.endActive(player.server)) {
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
        persisted.putBoolean(ENDED, true);
        player.getPersistentData().put(PERSISTED, persisted);
    }

    /**
     * 바닐라(1.21.1)는 되살아날 때 새 플레이어를 만들고, 침대·리스폰 정박기가 실제로 쓰였을 때만
     * 리스폰 위치를 다시 넣는다. 그래서 여기서 리스폰 위치가 비어 있으면 침대가 없거나 쓸 수 없었던 것이다.
     * 엔드를 깨고 돌아오는 귀환은 건드리지 않는다.
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
        if (persisted.getBoolean(ENDED)) {
            persisted.remove(ENDED);
            player.getPersistentData().put(PERSISTED, persisted);
            player.setGameMode(GameType.SPECTATOR);
            return;
        }
        if (player.getRespawnPosition() == null) {
            RelayFlames.moveToFlame(player);
        }
    }

    /** 처음 접속한 플레이어 ("게임 나가기" 통계가 0)도 성화대 앞에서 시작한다. */
    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean firstJoin = player.getStats().getValue(Stats.CUSTOM.get(Stats.LEAVE_GAME)) == 0;
        if (firstJoin && player.getRespawnPosition() == null) {
            RelayFlames.moveToFlame(player);
        }
    }
}
