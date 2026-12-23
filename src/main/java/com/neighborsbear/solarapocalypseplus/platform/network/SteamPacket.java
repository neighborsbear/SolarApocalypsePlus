package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.client.SteamParticles;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;


/** 서버 → 클라이언트: 한 틱 동안 한 청크에서 물이 증발한 위치들 (표본). 클라이언트가 김 입자를 띄운다 (28). */
public final class SteamPacket implements CustomPacketPayload {
    public static final Type<SteamPacket> TYPE = new Type<>(SolarApocalypsePlus.id("steam"));
    public static final StreamCodec<FriendlyByteBuf, SteamPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), SteamPacket::decode);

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

    @Override
    public Type<SteamPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(SteamPacket packet, IPayloadContext context) {
        SteamParticles.spawn(packet.positions);
    }
}
