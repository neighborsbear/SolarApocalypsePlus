package com.neighborsbear.solarapocalypseplus.platform.network;

import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 서버 → 클라이언트: 하늘 연출에 쓰는 진행 상태 (단계, 단계 안 진행률, 복원 여부와 복원된 게임 틱, 종말 END 진행 여부). */
public final class SkyPacket {
    /** 진행률이 이보다 적게 바뀌면 다시 보내지 않는다. */
    private static final float PROGRESS_STEP = 0.001f;

    private final int stage;
    private final float progress;
    private final boolean restored;
    private final boolean end;
    private final long restoredAt;

    public SkyPacket(int stage, float progress, boolean restored, boolean end, long restoredAt) {
        this.stage = stage;
        this.progress = progress;
        this.restored = restored;
        this.end = end;
        this.restoredAt = restoredAt;
    }

    public static SkyPacket of(MinecraftServer server) {
        ProgressState state = Apocalypse.current(server);
        ApocalypseData data = ApocalypseData.get(server);
        return new SkyPacket(state.stage().ordinal(), (float) state.progress(),
                data.isRestored(), HeatSystem.endActive(server), data.getRestoredAt());
    }

    /** 보이는 차이가 없을 만큼 같은가. */
    public boolean sameAs(SkyPacket other) {
        return other != null
                && stage == other.stage
                && restored == other.restored
                && end == other.end
                && restoredAt == other.restoredAt
                && Math.abs(progress - other.progress) < PROGRESS_STEP;
    }

    public static void encode(SkyPacket packet, FriendlyByteBuf buffer) {
        buffer.writeByte(packet.stage);
        buffer.writeFloat(packet.progress);
        buffer.writeBoolean(packet.restored);
        buffer.writeBoolean(packet.end);
        buffer.writeLong(packet.restoredAt);
    }

    public static SkyPacket decode(FriendlyByteBuf buffer) {
        return new SkyPacket(buffer.readByte(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean(),
                buffer.readLong());
    }

    public static void handle(SkyPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        // 클라이언트에서만 SkyEffects 클래스를 불러온다 (전용 서버 크래시 방지)
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> SkyEffects.update(packet.stage, packet.progress, packet.restored, packet.end,
                        packet.restoredAt)));
        context.setPacketHandled(true);
    }
}
