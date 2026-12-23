package com.neighborsbear.solarapocalypseplus.platform.network;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.core.ProgressState;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.DimensionLock;
import com.neighborsbear.solarapocalypseplus.world.HeatSystem;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.Map;

/**
 * 서버 → 클라이언트: 하늘 연출에 쓰는 진행 상태 (단계, 단계 안 진행률, 복원 여부와 복원된 게임 틱, 종말 END 진행 여부,
 * 지금 단계의 별똥별 분당 개수와 최대 길이 — 모두가 같은 별똥별을 보도록 서버 설정 값,
 * 지금 삼켜진 행성 차원 — Ad Astra 행성 선택 화면 경고용, Ad Astra 행성별 태양 크기 — 모두가 같은 태양을 보도록,
 * 행성별 별똥별 배율 — 39-5, 차원 id → 메테오 배율, 행성별 최대 단계 — 40-1, 화면 효과가 그곳의 단계를 따르도록).
 */
public final class SkyPacket implements CustomPacketPayload {
    public static final Type<SkyPacket> TYPE = new Type<>(SolarApocalypsePlus.id("sky"));
    public static final StreamCodec<FriendlyByteBuf, SkyPacket> STREAM_CODEC =
            StreamCodec.of((buffer, packet) -> encode(packet, buffer), SkyPacket::decode);

    /** 진행률이 이보다 적게 바뀌면 다시 보내지 않는다. */
    private static final float PROGRESS_STEP = 0.001f;

    private final int stage;
    private final float progress;
    private final boolean restored;
    private final boolean end;
    private final long restoredAt;
    private final float starsPerMinute;
    private final float starMaxLength;
    private final List<ResourceLocation> engulfed;
    private final Map<String, Float> sunScales;
    private final Map<String, Float> starRates;
    /** 대기가 없는 행성 (별똥별이 낮에도 보임) */
    private final List<String> airless;
    /** 행성별 최대 단계 (차원 id → Stage 순번) */
    private final Map<String, Integer> maxStages;

    public SkyPacket(int stage, float progress, boolean restored, boolean end, long restoredAt,
                     float starsPerMinute, float starMaxLength, List<ResourceLocation> engulfed,
                     Map<String, Float> sunScales, Map<String, Float> starRates,
                     List<String> airless, Map<String, Integer> maxStages) {
        this.stage = stage;
        this.progress = progress;
        this.restored = restored;
        this.end = end;
        this.restoredAt = restoredAt;
        this.starsPerMinute = starsPerMinute;
        this.starMaxLength = starMaxLength;
        this.engulfed = List.copyOf(engulfed);
        this.sunScales = Map.copyOf(sunScales);
        this.starRates = Map.copyOf(starRates);
        this.airless = List.copyOf(airless);
        this.maxStages = Map.copyOf(maxStages);
    }

    /** 행성별 별똥별 배율 (메테오 배율). 오버월드는 넣지 않는다 (늘 1). */
    private static Map<String, Float> starRates() {
        Map<String, Float> table = new java.util.TreeMap<>();
        PlanetClimate.planets().forEach((id, planet) -> table.put(id.toString(), (float) planet.shootingStarRate()));
        return table;
    }

    /** 대기가 없는 행성 id (정렬). */
    private static List<String> airless() {
        return PlanetClimate.planets().entrySet().stream().filter(entry -> entry.getValue().airless())
                .map(entry -> entry.getKey().toString()).sorted().toList();
    }

    /** 행성별 최대 단계. 오버월드는 넣지 않는다 (상한 없음). */
    private static Map<String, Integer> maxStages() {
        Map<String, Integer> table = new java.util.TreeMap<>();
        PlanetClimate.planets().forEach((id, planet) -> table.put(id.toString(), planet.maxStage().ordinal()));
        return table;
    }

    public static SkyPacket of(MinecraftServer server) {
        ProgressState state = Apocalypse.current(server);
        ApocalypseData data = ApocalypseData.get(server);
        return new SkyPacket(state.stage().ordinal(), (float) state.progress(),
                data.isRestored(), HeatSystem.endActive(server), data.getRestoredAt(),
                SapConfig.SERVER.shootingStarsPerMinute[state.stage().ordinal()].get().floatValue(),
                SapConfig.SERVER.shootingStarMaxLength.get().floatValue(), DimensionLock.engulfedNow(server),
                SapConfig.adAstraSunScales(), starRates(), airless(), maxStages());
    }

    /** 보이는 차이가 없을 만큼 같은가. */
    public boolean sameAs(SkyPacket other) {
        return other != null
                && stage == other.stage
                && restored == other.restored
                && end == other.end
                && restoredAt == other.restoredAt
                && starsPerMinute == other.starsPerMinute
                && starMaxLength == other.starMaxLength
                && engulfed.equals(other.engulfed)
                && sunScales.equals(other.sunScales)
                && starRates.equals(other.starRates)
                && airless.equals(other.airless)
                && maxStages.equals(other.maxStages)
                && Math.abs(progress - other.progress) < PROGRESS_STEP;
    }

    public static void encode(SkyPacket packet, FriendlyByteBuf buffer) {
        buffer.writeByte(packet.stage);
        buffer.writeFloat(packet.progress);
        buffer.writeBoolean(packet.restored);
        buffer.writeBoolean(packet.end);
        buffer.writeLong(packet.restoredAt);
        buffer.writeFloat(packet.starsPerMinute);
        buffer.writeFloat(packet.starMaxLength);
        buffer.writeCollection(packet.engulfed, FriendlyByteBuf::writeResourceLocation);
        buffer.writeMap(packet.sunScales, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeFloat);
        buffer.writeMap(packet.starRates, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeFloat);
        buffer.writeCollection(packet.airless, FriendlyByteBuf::writeUtf);
        buffer.writeMap(packet.maxStages, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarInt);
    }

    public static SkyPacket decode(FriendlyByteBuf buffer) {
        return new SkyPacket(buffer.readByte(), buffer.readFloat(), buffer.readBoolean(), buffer.readBoolean(),
                buffer.readLong(), buffer.readFloat(), buffer.readFloat(),
                buffer.readList(FriendlyByteBuf::readResourceLocation),
                buffer.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readFloat),
                buffer.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readFloat),
                buffer.readList(FriendlyByteBuf::readUtf),
                buffer.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readVarInt));
    }

    @Override
    public Type<SkyPacket> type() {
        return TYPE;
    }

    /** 클라이언트 메인 스레드에서 불린다. 전용 서버는 실행하지 않아 화면 클래스를 불러오지 않는다. */
    public static void handle(SkyPacket packet, IPayloadContext context) {
        SkyEffects.update(packet.stage, packet.progress, packet.restored, packet.end, packet.restoredAt,
                packet.starsPerMinute, packet.starMaxLength, packet.engulfed, packet.sunScales, packet.starRates,
                packet.airless, packet.maxStages);
    }
}
