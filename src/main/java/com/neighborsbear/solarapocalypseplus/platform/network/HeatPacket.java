package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.client.HeatHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;


/** 서버 → 클라이언트: 이 플레이어의 열기(0~100)와 더위 증폭값(-1 = 없음, 0 = Ⅰ … 3 = Ⅳ). 열기 HUD용. */
public final class HeatPacket implements CustomPacketPayload {
    public static final Type<HeatPacket> TYPE = new Type<>(SolarApocalypsePlus.id("heat"));
    public static final StreamCodec<FriendlyByteBuf, HeatPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), HeatPacket::decode);

    private final int heat;
    private final int amplifier;

    public HeatPacket(int heat, int amplifier) {
        this.heat = heat;
        this.amplifier = amplifier;
    }

    /** 바뀌었는지 비교하기 위한 값 하나. */
    int key() {
        return heat * 8 + amplifier + 1;
    }

    public static void encode(HeatPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.heat);
        buffer.writeByte(packet.amplifier);
    }

    public static HeatPacket decode(FriendlyByteBuf buffer) {
        return new HeatPacket(buffer.readVarInt(), buffer.readByte());
    }

    @Override
    public Type<HeatPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(HeatPacket packet, IPayloadContext context) {
        HeatHud.update(packet.heat, packet.amplifier);
    }
}
