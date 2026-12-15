package com.neighborsbear.solarapocalypseplus.world.blocks;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 증발 증기 연출용: 한 틱 동안 물이 증발한 위치를 청크별로 모은다.
 * 청크마다 최대 perChunk 곳만 골고루 뽑아 남긴다 (표본 추출). 블록 틱이 끝나면 platform 쪽이 꺼내 클라이언트에 보낸다.
 * 서버 스레드에서만 쓴다.
 */
public final class SteamPuffs {
    private static volatile int perChunk = 8;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Batch>> BATCHES = new IdentityHashMap<>();

    private SteamPuffs() {
    }

    public static void configure(int newPerChunk) {
        perChunk = newPerChunk;
    }

    /** 물이 증발한 자리. */
    static void add(ServerLevel level, BlockPos pos) {
        int cap = perChunk;
        if (cap <= 0) {
            return;
        }
        Batch batch = BATCHES.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4), k -> new Batch(cap));
        batch.offer(pos.asLong());
    }

    /** 이 레벨에서 모은 위치를 청크별로 넘기고 비운다. */
    public static void drain(ServerLevel level, BiConsumer<ChunkPos, long[]> consumer) {
        Long2ObjectOpenHashMap<Batch> batches = BATCHES.remove(level);
        if (batches == null) {
            return;
        }
        for (Long2ObjectMap.Entry<Batch> entry : batches.long2ObjectEntrySet()) {
            consumer.accept(new ChunkPos(entry.getLongKey()), entry.getValue().positions());
        }
    }

    /** 서버가 멈출 때. */
    public static void clear() {
        BATCHES.clear();
    }

    private static final class Batch {
        private final long[] picked;
        private int size;
        private int seen;

        Batch(int cap) {
            picked = new long[cap];
        }

        void offer(long pos) {
            seen++;
            if (size < picked.length) {
                picked[size++] = pos;
            } else {
                int j = RANDOM.nextInt(seen);
                if (j < picked.length) {
                    picked[j] = pos;
                }
            }
        }

        long[] positions() {
            return java.util.Arrays.copyOf(picked, size);
        }
    }
}
