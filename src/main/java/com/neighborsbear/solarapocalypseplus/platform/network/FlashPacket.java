package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.client.FlashOverlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;


/** 서버 → 클라이언트: 섬광을 그려라. 담는 데이터는 없다. */
public final class FlashPacket implements CustomPacketPayload {
    public static final Type<FlashPacket> TYPE = new Type<>(SolarApocalypsePlus.id("flash"));
    public static final StreamCodec<FriendlyByteBuf, FlashPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), FlashPacket::decode);

    public static void encode(FlashPacket packet, FriendlyByteBuf buffer) {
    }

    public static FlashPacket decode(FriendlyByteBuf buffer) {
        return new FlashPacket();
    }

    @Override
    public Type<FlashPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(FlashPacket packet, IPayloadContext context) {
        FlashOverlay.start();
    }
}
