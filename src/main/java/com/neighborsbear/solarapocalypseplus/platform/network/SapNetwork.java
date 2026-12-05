package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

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
    }

    /** 섬광을 보여 주고, 이 플레이어가 봤다고 기록한다. */
    public static void sendFlash(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new FlashPacket());
        CompoundTag persisted = player.getPersistentData().getCompound(PERSISTED);
        persisted.putBoolean(FLASH_SEEN, true);
        player.getPersistentData().put(PERSISTED, persisted);
    }

    public static boolean hasSeenFlash(ServerPlayer player) {
        return player.getPersistentData().getCompound(PERSISTED).getBoolean(FLASH_SEEN);
    }
}