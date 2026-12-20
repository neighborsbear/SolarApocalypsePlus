package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.BeltDrink;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 클라이언트 → 서버: 허리띠 수통 마시기 시작(키) 또는 취소(키를 뗌·공격·아이템 사용) (42-1). 가능한지는 서버가 정한다. */
public final class BeltDrinkKeyPacket {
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

    public static void handle(BeltDrinkKeyPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            if (packet.start) {
                BeltDrink.start(player);
            } else {
                BeltDrink.cancel(player);
            }
        });
        context.setPacketHandled(true);
    }
}
