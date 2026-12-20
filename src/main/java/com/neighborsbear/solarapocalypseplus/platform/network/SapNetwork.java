package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.blocks.SteamPuffs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import com.neighborsbear.solarapocalypseplus.world.SapAdvancements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SapNetwork {
    private static final String PROTOCOL = "1";
    /** Forge가 죽음 뒤에도 유지해 주는 플레이어 데이터 영역 */
    private static final String PERSISTED = "PlayerPersisted";
    private static final String FLASH_SEEN = "SolarApocalypsePlusFlashSeen";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            SolarApocalypsePlus.id("main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private SapNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, FlashPacket.class,
                FlashPacket::encode, FlashPacket::decode, FlashPacket::handle);
        CHANNEL.registerMessage(id++, SkyPacket.class,
                SkyPacket::encode, SkyPacket::decode, SkyPacket::handle);
        CHANNEL.registerMessage(id++, HeatPacket.class,
                HeatPacket::encode, HeatPacket::decode, HeatPacket::handle);
        CHANNEL.registerMessage(id++, RestoreFlashPacket.class,
                RestoreFlashPacket::encode, RestoreFlashPacket::decode, RestoreFlashPacket::handle);
        CHANNEL.registerMessage(id++, SteamPacket.class,
                SteamPacket::encode, SteamPacket::decode, SteamPacket::handle);
        CHANNEL.registerMessage(id++, BeltDrinkKeyPacket.class,
                BeltDrinkKeyPacket::encode, BeltDrinkKeyPacket::decode, BeltDrinkKeyPacket::handle);
        CHANNEL.registerMessage(id++, BeltDrinkPacket.class,
                BeltDrinkPacket::encode, BeltDrinkPacket::decode, BeltDrinkPacket::handle);
    }

    /** 증발 증기 (28): 이 레벨의 블록 틱에서 모은 증발 위치를 청크마다 그 청크를 보는 플레이어에게 보낸다. */
    public static void sendSteam(ServerLevel level) {
        SteamPuffs.drain(level, (chunkPos, positions) -> {
            if (positions.length > 0) {
                CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> level.getChunk(chunkPos.x, chunkPos.z)),
                        new SteamPacket(positions));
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
        CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
    }

    /** 접속한 플레이어에게 지금 하늘 상태를 보낸다. */
    public static void sendSky(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), SkyPacket.of(player.server));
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
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }

    /** 나간 플레이어의 기록을 지운다 (다시 들어오면 바로 보내도록). */
    public static void forgetHeat(ServerPlayer player) {
        LAST_HEAT.remove(player.getUUID());
    }

    /** 섬광을 보여 주고, 이 플레이어가 봤다고 기록한다. */
    public static void sendFlash(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlashPacket());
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
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RestoreFlashPacket());
            }
        }
    }

    public static boolean hasSeenFlash(ServerPlayer player) {
        return player.getPersistentData().getCompound(PERSISTED).getBoolean(FLASH_SEEN);
    }
}