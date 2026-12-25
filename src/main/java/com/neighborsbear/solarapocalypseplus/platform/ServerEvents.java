package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.MeteorFall;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import com.neighborsbear.solarapocalypseplus.world.WeatherControl;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.neighborsbear.solarapocalypseplus.world.item.MeteorCompassItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerSetSpawnEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

@Mod.EventBusSubscriber(modid = SolarApocalypsePlus.MODID)
public final class ServerEvents {
    private static int tickCounter;

    private ServerEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 1초(20틱)마다 한 번만 처리
        if (++tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        Apocalypse.trackHighest(server);
        PlanetClimate.update(server);
        Apocalypse.updateGenerationStage(server);
        WeatherControl.apply(server);
        SapNetwork.syncSky(server);
        SapNetwork.syncHeat(server);
        MeteorFall.tick(server);
        SapAdvancements.tick(server);
        // Distant Horizons 가 있을 때만 연동 클래스를 불러온다
        if (PreviewStages.isActive()) {
            com.neighborsbear.solarapocalypseplus.platform.compat.DistantHorizonsCompat.tick(server);
        }

        // 섬광은 오버월드에서만 보인다. 다른 차원에 있던 플레이어는 나중에 오버월드에 들어올 때 한 번 본다.
        if (Apocalypse.shouldFlash(server)) {
            ApocalypseData.get(server).setFlashShown(true);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.level().dimension() == Level.OVERWORLD) {
                    SapNetwork.sendFlash(player);
                }
            }
        }
    }

    /** 오버월드가 로드되면(스폰 지역 생성 전) 생성용 단계를 미리 정해 둔다. */
    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            Apocalypse.updateGenerationStage(level.getServer());
            // 먼 거리 미리보기가 첫 틱 전에 화면에 올라가도 기록을 볼 수 있게 한다
            if (PreviewStages.isActive()) {
                PreviewStages.get(level.getServer());
            }
        }
    }

    /** 월드가 저장되고 닫히기 전 */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (PreviewStages.isActive()) {
            com.neighborsbear.solarapocalypseplus.platform.compat.DistantHorizonsCompat.stop(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PreviewStages.clearPending();
        Apocalypse.clearGenerationStage();
        BeltDrink.clear();
        MeteorCompassItem.clearCooldowns();
        SapNetwork.clearSky();
        PlanetClimate.reset();
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SapNetwork.forgetHeat(player);
            BeltDrink.forget(player);
        }
    }

    /** 하늘 상태를 보내고, 섬광 이후 오버월드에서 처음 접속한 플레이어에게는 섬광을 한 번 보여 준다. */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        SapNetwork.sendSky(player);
        SapNetwork.forgetHeat(player);
        showMissedFlash(player);
    }

    /** 다른 차원에서 오버월드로 들어오면, 섬광을 아직 못 본 플레이어에게 한 번 보여 준다. */
    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            showMissedFlash(player);
            SapAdvancements.onChangedDimension(player);
        }
    }

    /** 다른 차원에서 죽어 오버월드로 되살아나면 차원 이동 이벤트가 오지 않으므로, 못 본 섬광을 여기서 보여 준다. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            showMissedFlash(player);
        }
    }

    /** 도전과제 "땅 밑의 보금자리": 깊은 곳의 침대로 리스폰 지점을 정함 */
    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewSpawn() != null) {
            ServerLevel level = player.server.getLevel(event.getSpawnLevel());
            if (level != null) {
                SapAdvancements.onSetSpawn(player, level, event.getNewSpawn());
            }
        }
    }

    /** 섬광이 이미 지났고 복원 전이며 이 플레이어가 오버월드에 있는데 아직 못 봤으면 보여 준다. */
    private static void showMissedFlash(ServerPlayer player) {
        if (player.level().dimension() != Level.OVERWORLD) {
            return;
        }
        ApocalypseData data = ApocalypseData.get(player.server);
        if (data.isFlashShown() && !data.isRestored() && !SapNetwork.hasSeenFlash(player)) {
            SapNetwork.sendFlash(player);
        }
    }
}