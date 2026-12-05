package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.client.FlashOverlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 섬광을 그려라. 담는 데이터는 없다. */
public final class FlashPacket {

    public static void encode(FlashPacket packet, FriendlyByteBuf buffer) {
    }

    public static FlashPacket decode(FriendlyByteBuf buffer) {
        return new FlashPacket();
    }

    public static void handle(FlashPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 FlashOverlay 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> FlashOverlay::start));
        context.setPacketHandled(true);
    }
}