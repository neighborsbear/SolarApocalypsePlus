package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.platform.client.HeatHud;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 이 플레이어의 열기(0~100)와 더위 증폭값(-1 = 없음, 0 = Ⅰ … 3 = Ⅳ). 열기 HUD용. */
public final class HeatPacket {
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

    public static void handle(HeatPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 HeatHud 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> HeatHud.update(packet.heat, packet.amplifier)));
        context.setPacketHandled(true);
    }
}
