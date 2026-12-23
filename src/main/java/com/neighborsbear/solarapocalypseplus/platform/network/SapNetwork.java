package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.blocks.SteamPuffs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SapNetwork {
    private static final String PROTOCOL = "1";
    /** NeoForge가 죽음 뒤에도 유지해 주는 플레이어 데이터 영역 */
    private static final String PERSISTED = "PlayerPersisted";
    private static final String FLASH_SEEN = "SolarApocalypsePlusFlashSeen";

    private SapNetwork() {
    }

    /** 모드 버스 이벤트에서 패킷을 등록한다. */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToClient(FlashPacket.TYPE, FlashPacket.STREAM_CODEC, FlashPacket::handle);
        registrar.playToClient(SkyPacket.TYPE, SkyPacket.STREAM_CODEC, SkyPacket::handle);
        registrar.playToClient(HeatPacket.TYPE, HeatPacket.STREAM_CODEC, HeatPacket::handle);
        registrar.playToClient(RestoreFlashPacket.TYPE, RestoreFlashPacket.STREAM_CODEC, RestoreFlashPacket::handle);
        registrar.playToClient(SteamPacket.TYPE, SteamPacket.STREAM_CODEC, SteamPacket::handle);
        registrar.playToServer(BeltDrinkKeyPacket.TYPE, BeltDrinkKeyPacket.STREAM_CODEC, BeltDrinkKeyPacket::handle);
        registrar.playToClient(BeltDrinkPacket.TYPE, BeltDrinkPacket.STREAM_CODEC, BeltDrinkPacket::handle);
    }

    /** 증발 증기 (28): 이 레벨의 블록 틱에서 모은 증발 위치를 청크마다 그 청크를 보는 플레이어에게 보낸다. */
    public static void sendSteam(ServerLevel level) {
        SteamPuffs.drain(level, (chunkPos, positions) -> {
            if (positions.length > 0) {
                PacketDistributor.sendToPlayersTrackingChunk(level, chunkPos, new SteamPacket(positions));
            }
        });
    }

    /** 모두에게 마지막으로 보낸 하늘 상태. 서버가 멈추면 지운다. */
    private static SkyPacket lastSky;

    /** 하늘 상태가 눈에 띄게 바뀌었으면 모든 플레이어에게 보낸다. 서버 틱에서 주기적으로 호출. */
    public static void syncSky(MinecraftServer server) {
        SkyPacket packet = SkyPacket.of(server);
        if (packet.sameAs(lastSky)) {
            return;
        }
        lastSky = packet;
        PacketDistributor.sendToAllPlayers(packet);
    }

    /** 접속한 플레이어에게 지금 하늘 상태를 보낸다. */
    public static void sendSky(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, SkyPacket.of(player.server));
    }

    public static void clearSky() {
        lastSky = null;
        SteamPuffs.clear();
        LAST_HEAT.clear();
    }

    /** 플레이어별로 마지막으로 보낸 열기 (HeatPacket.key). */
    private static final Map<UUID, Integer> LAST_HEAT = new HashMap<>();

    /** 열기가 바뀐 플레이어에게만 열기를 보낸다. 서버 틱에서 1초마다 호출. */
    public static void syncHeat(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            HeatPacket packet = new HeatPacket(HeatSystem.getHeat(player), HeatSystem.heatAmplifier(player));
            Integer last = LAST_HEAT.put(player.getUUID(), packet.key());
            if (last == null || last != packet.key()) {
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    /** 나간 플레이어의 기록을 지운다 (다시 들어오면 바로 보내도록). */
    public static void forgetHeat(ServerPlayer player) {
        LAST_HEAT.remove(player.getUUID());
    }

    /** 섬광을 보여 주고, 이 플레이어가 봤다고 기록한다. */
    public static void sendFlash(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new FlashPacket());
        CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
        persisted.putBoolean(FLASH_SEEN, true);
        player.getPersistentData().put(PERSISTED, persisted);
        SapAdvancements.onFlashSeen(player);
    }

    /** 항성 안정화 장치 복원 섬광 (22-7): 장치가 있는 차원과 오버월드의 모든 플레이어에게 보낸다. */
    public static void sendRestoreFlash(ServerLevel deviceLevel) {
        for (ServerPlayer player : deviceLevel.getServer().getPlayerList().getPlayers()) {
            ResourceKey<Level> dimension = player.level().dimension();
            if (dimension == deviceLevel.dimension() || dimension == Level.OVERWORLD) {
                PacketDistributor.sendToPlayer(player, new RestoreFlashPacket());
            }
        }
    }

    public static boolean hasSeenFlash(ServerPlayer player) {
        return player.getPersistentData().getCompound(PERSISTED).getBoolean(FLASH_SEEN);
    }
}