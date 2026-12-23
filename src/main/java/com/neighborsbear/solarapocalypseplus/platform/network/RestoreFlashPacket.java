package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.client.FlashOverlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;


/** 서버 → 클라이언트: 항성 안정화 장치가 복원을 마쳤다. 짧은 섬광을 그려라 (22-7). 담는 데이터는 없다. */
public final class RestoreFlashPacket implements CustomPacketPayload {
    public static final Type<RestoreFlashPacket> TYPE = new Type<>(SolarApocalypsePlus.id("restore_flash"));
    public static final StreamCodec<FriendlyByteBuf, RestoreFlashPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), RestoreFlashPacket::decode);

    public static void encode(RestoreFlashPacket packet, FriendlyByteBuf buffer) {
    }

    public static RestoreFlashPacket decode(FriendlyByteBuf buffer) {
        return new RestoreFlashPacket();
    }

    @Override
    public Type<RestoreFlashPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(RestoreFlashPacket packet, IPayloadContext context) {
        FlashOverlay.startShort();
    }
}
