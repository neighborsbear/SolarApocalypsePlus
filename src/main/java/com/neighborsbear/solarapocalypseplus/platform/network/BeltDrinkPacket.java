package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.client.BeltDrinkClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 플레이어가 허리띠 수통을 ticks 틱 동안 마신다 (42-1). ticks 0 = 끝났거나 취소됨. */
public final class BeltDrinkPacket {
    private final int entityId;
    private final ItemStack stack;
    private final int ticks;

    public BeltDrinkPacket(int entityId, ItemStack stack, int ticks) {
        this.entityId = entityId;
        this.stack = stack;
        this.ticks = ticks;
    }

    public static void encode(BeltDrinkPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeItem(packet.stack);
        buffer.writeVarInt(packet.ticks);
    }

    public static BeltDrinkPacket decode(FriendlyByteBuf buffer) {
        return new BeltDrinkPacket(buffer.readVarInt(), buffer.readItem(), buffer.readVarInt());
    }

    public static void handle(BeltDrinkPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 BeltDrinkClient 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> BeltDrinkClient.receive(packet.entityId, packet.stack, packet.ticks)));
        context.setPacketHandled(true);
    }
}
