package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.RelayFlames;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 성화대 리스폰: 침대 없이 되살아난 플레이어와 처음 접속한 플레이어를 성화대 옆으로. */
@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class RespawnEvents {

    private RespawnEvents() {
    }

    /**
     * 바닐라(1.20.1)는 되살아날 때 새 플레이어를 만들고, 침대·리스폰 정박기가 실제로 쓰였을 때만
     * 리스폰 위치를 다시 넣는다. 그래서 여기서 리스폰 위치가 비어 있으면 침대가 없거나 쓸 수 없었던 것이다.
     * 엔드를 깨고 돌아오는 귀환은 건드리지 않는다.
     */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) {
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
