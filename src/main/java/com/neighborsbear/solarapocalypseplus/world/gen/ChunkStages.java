package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import com.neighborsbear.solarapocalypseplus.world.blocks.WorkBudget;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 뒤처진 청크 따라잡기 (44-2).
 * 바닐라는 렌더 거리보다 조금 바깥까지 청크를 미리 만들어 두는데, 블록 변화는 렌더 거리 안에서만 돈다.
 * 그래서 그 청크들은 만들어질 때의 단계로 남고, 단계가 오른 뒤 더 바깥에 생긴 청크와 어긋난다.
 * 청크마다 새 청크 처리를 받은 단계를 저장해 두고, 지금보다 낮으면 로드될 때나 아무에게도 보이지 않을 때 다시 처리한다.
 * 플레이어가 머문 적 있는 청크(InhabitedTime)와 지금 보이는 청크는 건드리지 않고 틱 검사로 서서히 변하게 둔다.
 */
public final class ChunkStages {
    /** 기록 없음 (이 기능 이전에 만들어진 청크). 뒤처진 것으로 본다. */
    public static final int UNKNOWN = -1;
    private static final String KEY = "SolarApocalypsePlusStage";
    private static final String INHABITED = "InhabitedTime";

    private static volatile boolean enabled = true;
    private static volatile long maxInhabitedTicks = 0;

    /** 로드될 때 시간이 모자라 미룬 청크, 차원마다. 서버 스레드 전용. */
    private static final Map<ServerLevel, LongLinkedOpenHashSet> PENDING = new WeakHashMap<>();
    /** 렌더 거리 바깥으로 이만큼까지 살핀다: 완성된 청크는 두 칸 바깥까지 있고, 나머지는 막 멀어진 청크용 여유. */
    private static final int LOADED_BEYOND_VIEW = 4;

    private ChunkStages() {
    }

    public static void configure(boolean isEnabled, int maxStaySeconds) {
        enabled = isEnabled;
        maxInhabitedTicks = maxStaySeconds * 20L;
    }

    public static int get(ChunkAccess chunk) {
        return ((StagedChunk) unwrap(chunk)).solarapocalypseplus$getStage();
    }

    public static void set(ChunkAccess chunk, int stage) {
        ((StagedChunk) unwrap(chunk)).solarapocalypseplus$setStage(stage);
    }

    private static ChunkAccess unwrap(ChunkAccess chunk) {
        return chunk instanceof ImposterProtoChunk imposter ? imposter.getWrapped() : chunk;
    }

    public static void save(ChunkAccess chunk, CompoundTag tag) {
        int stage = get(chunk);
        if (stage != UNKNOWN) {
            tag.putInt(KEY, stage);
        }
    }

    /** 청크 파일에서 {@link #savedStage} 가 보는 값들. */
    public static FieldSelector[] savedFields() {
        return new FieldSelector[]{new FieldSelector(IntTag.TYPE, KEY), new FieldSelector(LongTag.TYPE, INHABITED)};
    }

    /** 저장된 청크가 가면 따라잡힐 청크면 그 단계, 아니면 {@link #UNKNOWN} (어느 스레드든). */
    public static int savedStage(CompoundTag tag) {
        return enabled && tag.contains(KEY, Tag.TAG_ANY_NUMERIC) && tag.getLong(INHABITED) <= maxInhabitedTicks
                ? tag.getInt(KEY) : UNKNOWN;
    }

    public static void load(ChunkAccess chunk, CompoundTag tag) {
        set(chunk, tag.contains(KEY, Tag.TAG_ANY_NUMERIC) ? tag.getInt(KEY) : UNKNOWN);
    }

    /** 이미 만들어져 있던 청크가 로드될 때 (아직 플레이어에게 보내기 전). 이번 틱 시간을 다 썼으면 다음 틱으로 미룬다. */
    public static void onLoad(ServerLevel level, LevelChunk chunk, Stage stage) {
        if (!enabled || !isBehind(chunk, stage.ordinal())) {
            trackPreview(level, chunk, get(chunk));
            return;
        }
        if (WorkBudget.canCatchUp()) {
            long start = System.nanoTime();
            catchUp(level, chunk, stage);
            WorkBudget.add(System.nanoTime() - start);
        } else {
            PENDING.computeIfAbsent(level, key -> new LongLinkedOpenHashSet()).add(chunk.getPos().toLong());
        }
    }

    /** 청크가 언로드될 때. */
    public static void onUnload(ServerLevel level, LevelChunk chunk) {
        if (level.dimension() == Level.OVERWORLD && !catchesUp(chunk)) {
            PreviewStages.lived(chunk.getPos().toLong());
        }
    }

    /**
     * 이 청크의 먼 거리 미리보기에 단계를 입힐지 정한다: 가면 따라잡힐 청크만 입힌다.
     *
     * @param before 방금 바뀌기 전의 단계, 바뀌지 않았으면 지금 단계
     */
    public static void trackPreview(ServerLevel level, LevelChunk chunk, int before) {
        if (level.dimension() == Level.OVERWORLD) {
            PreviewStages.real(chunk.getPos().toLong(), before, get(chunk), catchesUp(chunk));
        }
    }

    /** 단계가 오르면 따라잡힐 청크인가 (플레이어가 머문 적이 없다). */
    private static boolean catchesUp(LevelChunk chunk) {
        return enabled && chunk.getInhabitedTime() <= maxInhabitedTicks;
    }

    /**
     * 로드될 때 미룬 청크와, 로드돼 있지만 아무에게도 보이지 않는 청크를 따라잡힌다.
     * 플레이어에게 보이는 청크는 건드리지 않는다 (틱 검사로 서서히 변한다). 틱 검사 전에 부른다.
     */
    public static void tick(ServerLevel level, Stage stage) {
        if (!enabled) {
            PENDING.remove(level);
            return;
        }
        int now = stage.ordinal();
        LongLinkedOpenHashSet pending = PENDING.get(level);
        while (pending != null && !pending.isEmpty() && WorkBudget.canCatchUp()) {
            long key = pending.removeFirstLong();
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk != null && isBehind(chunk, now) && catchUp(level, chunk, stage)) {
                resend(level, chunk);
            }
        }
        int outer = level.getServer().getPlayerList().getViewDistance() + LOADED_BEYOND_VIEW;
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int x = center.x - outer; x <= center.x + outer; x++) {
                for (int z = center.z - outer; z <= center.z + outer; z++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk == null || !isBehind(chunk, now) || isSeen(level, chunk)) {
                        continue;
                    }
                    if (!WorkBudget.canCatchUp()) {
                        return;
                    }
                    catchUp(level, chunk, stage);
                }
            }
        }
    }

    /** 바닐라가 이 청크를 보내는 플레이어가 있는가 (렌더 거리보다 한 칸 바깥까지 보낸다). */
    private static boolean isSeen(ServerLevel level, LevelChunk chunk) {
        return !level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false).isEmpty();
    }

    private static boolean isBehind(LevelChunk chunk, int stage) {
        return get(chunk) < stage && chunk.getInhabitedTime() <= maxInhabitedTicks;
    }

    private static boolean catchUp(ServerLevel level, LevelChunk chunk, Stage stage) {
        PlanetClimate.Planet planet = PlanetClimate.blockPlanet(level);
        if (planet == null) {
            return false;
        }
        long start = System.nanoTime();
        int before = get(chunk);
        boolean changed = ApocalypseTerrainFeature.advance(level, chunk, stage, true, planet.burning() > 0, before);
        set(chunk, stage.ordinal());
        trackPreview(level, chunk, before);
        chunk.setUnsaved(true);
        WorkBudget.addCatchUp(System.nanoTime() - start);
        return changed;
    }

    /** 청크에 직접 써서 클라이언트가 모르므로, 이미 이 청크를 받은 플레이어에게 다시 보낸다. */
    private static void resend(ServerLevel level, LevelChunk chunk) {
        for (ServerPlayer player : level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false)) {
            player.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
        }
    }
}
