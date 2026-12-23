package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.BeltDrink;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;


/** 클라이언트 → 서버: 허리띠 수통 마시기 시작(키) 또는 취소(키를 뗌·공격·아이템 사용) (42-1). 가능한지는 서버가 정한다. */
public final class BeltDrinkKeyPacket implements CustomPacketPayload {
    public static final Type<BeltDrinkKeyPacket> TYPE = new Type<>(SolarApocalypsePlus.id("belt_drink_key"));
    public static final StreamCodec<FriendlyByteBuf, BeltDrinkKeyPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), BeltDrinkKeyPacket::decode);

    private final boolean start;

    public BeltDrinkKeyPacket(boolean start) {
        this.start = start;
    }

    public static void encode(BeltDrinkKeyPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBoolean(packet.start);
    }

    public static BeltDrinkKeyPacket decode(FriendlyByteBuf buffer) {
        return new BeltDrinkKeyPacket(buffer.readBoolean());
    }

    @Override
    public Type<BeltDrinkKeyPacket> type() {
        return TYPE;
    }

    /** 메인 스레드에서 불린다. */
    public static void handle(BeltDrinkKeyPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (packet.start) {
            BeltDrink.start(player);
        } else {
            BeltDrink.cancel(player);
        }
    }
}
