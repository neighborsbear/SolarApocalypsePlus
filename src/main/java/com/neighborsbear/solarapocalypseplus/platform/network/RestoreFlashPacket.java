package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.client.FlashOverlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 항성 안정화 장치가 복원을 마쳤다. 짧은 섬광을 그려라 (22-7). 담는 데이터는 없다. */
public final class RestoreFlashPacket {

    public static void encode(RestoreFlashPacket packet, FriendlyByteBuf buffer) {
    }

    public static RestoreFlashPacket decode(FriendlyByteBuf buffer) {
        return new RestoreFlashPacket();
    }

    public static void handle(RestoreFlashPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 FlashOverlay 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> FlashOverlay::startShort));
        context.setPacketHandled(true);
    }
}
