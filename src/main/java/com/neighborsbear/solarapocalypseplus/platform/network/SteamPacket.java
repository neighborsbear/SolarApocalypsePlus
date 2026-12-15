package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.client.SteamParticles;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 한 틱 동안 한 청크에서 물이 증발한 위치들 (표본). 클라이언트가 김 입자를 띄운다 (28). */
public final class SteamPacket {
    private final long[] positions;

    public SteamPacket(long[] positions) {
        this.positions = positions;
    }

    public static void encode(SteamPacket packet, FriendlyByteBuf buffer) {
        buffer.writeLongArray(packet.positions);
    }

    public static SteamPacket decode(FriendlyByteBuf buffer) {
        // 서버의 청크당 상한(최대 256)보다 넉넉히
        return new SteamPacket(buffer.readLongArray(null, 1024));
    }

    public static void handle(SteamPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 SteamParticles 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SteamParticles.spawn(packet.positions)));
        context.setPacketHandled(true);
    }
}
