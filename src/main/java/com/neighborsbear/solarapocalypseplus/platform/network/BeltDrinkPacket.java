package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.client.BeltDrinkClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;


/** 서버 → 클라이언트: 플레이어가 허리띠 수통을 ticks 틱 동안 마신다 (42-1). ticks 0 = 끝났거나 취소됨. */
public final class BeltDrinkPacket implements CustomPacketPayload {
    public static final Type<BeltDrinkPacket> TYPE = new Type<>(SolarApocalypsePlus.id("belt_drink"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BeltDrinkPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), BeltDrinkPacket::decode);

    private final int entityId;
    private final ItemStack stack;
    private final int ticks;

    public BeltDrinkPacket(int entityId, ItemStack stack, int ticks) {
        this.entityId = entityId;
        this.stack = stack;
        this.ticks = ticks;
    }

    public static void encode(BeltDrinkPacket packet, RegistryFriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, packet.stack);
        buffer.writeVarInt(packet.ticks);
    }

    public static BeltDrinkPacket decode(RegistryFriendlyByteBuf buffer) {
        return new BeltDrinkPacket(buffer.readVarInt(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer), buffer.readVarInt());
    }

    @Override
    public Type<BeltDrinkPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(BeltDrinkPacket packet, IPayloadContext context) {
        BeltDrinkClient.receive(packet.entityId, packet.stack, packet.ticks);
    }
}
