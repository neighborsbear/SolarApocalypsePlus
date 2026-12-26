package com.neighborsbear.solarapocalypseplus.platform.compat;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.seibel.distanthorizons.api.enums.config.EDhApiWorldCompressionMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IBiomeWrapper;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * 단계를 입힌 미리보기를 기억해 둔다 (46-13). DH 는 먼 곳이 만들어지는 동안 같은 구역을 수십 번 다시 읽어 올리는데,
 * 그때마다 다시 계산하면 DH 스레드가 모두 여기에 묶여 먼 곳이 아주 느리게 나타난다.
 * 구역 하나는 조금씩 채워지므로, 구역 전체와 16x16 열 묶음을 따로 기억해 새로 채워진 묶음만 계산한다.
 * 원래 자료·단계·블록 사슬 설정이 모두 같을 때만 다시 쓴다. 오래 안 쓴 것부터 버린다. 여러 DH 스레드가 같이 쓴다.
 */
final class DhStageCache {
    /** 구역 전체의 결과를 뜻하는 묶음 번호. */
    private static final int WHOLE = -1;

    private record Key(long section, int tile, long content) {
    }

    /**
     * 바뀐 열들. 자료가 번호로 가리키는 블록·바이옴의 번호는 이 결과 안의 번호다 (구역마다 번호표가 다르다).
     *
     * @param indices 구역 안의 열 번호
     * @param sizes   열마다의 자료 수
     * @param packed  열들의 자료를 이어 붙여 압축한 것. 후반 단계의 열은 층이 많아 그대로 두면 금방 가득 찬다
     */
    private record Result(List<IBiomeWrapper> biomes, List<IBlockStateWrapper> blocks, short[] indices, byte[] steps,
                          short[] sizes, byte[] packed) {
        /** 차지하는 메모리 (어림). */
        long bytes() {
            return 400 + blocks.size() * 8L + indices.length * 5L + packed.length;
        }
    }

    // 접근 순서: 맨 앞이 가장 오래 안 쓴 것
    private static final LinkedHashMap<Key, Result> RESULTS = new LinkedHashMap<>(256, 0.75F, true);
    private static long usedBytes;

    private final FullDataSourceV2 data;
    private final int stage;
    private final long limit;
    // 계산하는 동안 설정이 바뀌면 옛 번호로 저장되어 다시 쓰이지 않는다
    private final int version = BlockChains.version();
    /** 원래 번호표의 번호마다 블록과 바이옴의 해시. */
    private final long[] ids;

    /** @param data 아직 바꾸지 않은 구역 */
    DhStageCache(FullDataSourceV2 data, int stage) {
        this.data = data;
        this.stage = stage;
        limit = SapConfig.dhCacheMegabytes() * 1024L * 1024L;
        ids = new long[limit > 0 ? data.mapping.size() : 0];
        for (int id = 0; id < ids.length; id++) {
            ids[id] = mix(data.mapping.getBiomeWrapper(id).getSerialString().hashCode(),
                    data.mapping.getBlockStateWrapper(id).getSerialString().hashCode());
        }
    }

    /** 월드를 닫을 때. */
    static void clear() {
        synchronized (RESULTS) {
            RESULTS.clear();
            usedBytes = 0;
        }
    }

    /**
     * 구역 전체에 단계를 입힌다: 같은 자료를 이미 계산했으면 그 결과를 쓰고, 아니면 compute 로 계산해 기억한다.
     *
     * @param done    16x16 열 묶음마다의 저장된 단계 (바꿀 열이 없으면 null)
     * @param compute data 를 바꾸는 계산
     */
    void section(int[][] done, Runnable compute) {
        int width = data.getWidthInDataColumns();
        long content = start();
        for (int[] tile : done) {
            content = mixAll(content, tile);
        }
        apply(WHOLE, 0, 0, width, limit > 0 ? columns(content, 0, 0, width) : 0, compute);
    }

    /**
     * 16x16 열 묶음 하나에 단계를 입힌다.
     *
     * @param done       이 묶음의 저장된 단계
     * @param soilDepths 이 묶음의 겉흙 두께 (둘레 묶음에도 달려 있다)
     */
    void tile(int tile, int baseX, int baseZ, int[] done, int[] soilDepths, Runnable compute) {
        long content = mixAll(mixAll(start(), done), soilDepths);
        apply(tile, baseX, baseZ, 16, limit > 0 ? columns(content, baseX, baseZ, 16) : 0, compute);
    }

    private void apply(int tile, int baseX, int baseZ, int size, long content, Runnable compute) {
        if (limit <= 0) {
            compute.run();
            return;
        }
        Key key = new Key(data.getPos(), tile, content);
        Result known;
        synchronized (RESULTS) {
            known = RESULTS.get(key);
        }
        if (known != null) {
            write(known);
            return;
        }
        LongArrayList[] before = data.dataPoints.clone();
        compute.run();
        remember(key, read(before, baseX, baseZ, size));
    }

    private void remember(Key key, Result result) {
        synchronized (RESULTS) {
            Result old = RESULTS.put(key, result);
            usedBytes += result.bytes() - (old == null ? 0 : old.bytes());
            var oldest = RESULTS.entrySet().iterator();
            while (usedBytes > limit && oldest.hasNext()) {
                Map.Entry<Key, Result> entry = oldest.next();
                usedBytes -= entry.getValue().bytes();
                oldest.remove();
            }
        }
    }

    /** 이 범위에서 계산 전과 달라진 열들. */
    private Result read(LongArrayList[] before, int baseX, int baseZ, int size) {
        FullDataPointIdMap mapping = data.mapping;
        Int2IntOpenHashMap local = new Int2IntOpenHashMap();
        local.defaultReturnValue(-1);
        List<IBiomeWrapper> biomes = new ArrayList<>();
        List<IBlockStateWrapper> blocks = new ArrayList<>();
        short[] indices = new short[size * size];
        int count = 0;
        for (int i = 0; i < size * size; i++) {
            int index = FullDataSourceV2.relativePosToIndex(baseX + i / size, baseZ + i % size);
            if (data.dataPoints[index] != before[index]) {
                indices[count++] = (short) index;
            }
        }
        byte[] steps = new byte[count];
        short[] sizes = new short[count];
        LongArrayList points = new LongArrayList();
        for (int i = 0; i < count; i++) {
            LongArrayList column = data.dataPoints[indices[i]];
            steps[i] = data.columnGenerationSteps.getByte(indices[i]);
            sizes[i] = (short) column.size();
            for (int k = 0; k < column.size(); k++) {
                long point = column.getLong(k);
                int id = FullDataPointUtil.getId(point);
                int mapped = local.get(id);
                if (mapped < 0) {
                    mapped = blocks.size();
                    local.put(id, mapped);
                    biomes.add(mapping.getBiomeWrapper(id));
                    blocks.add(mapping.getBlockStateWrapper(id));
                }
                points.add(FullDataPointUtil.setId(point, mapped));
            }
        }
        return new Result(biomes, blocks, Arrays.copyOf(indices, count), steps, sizes, pack(points));
    }

    private void write(Result result) {
        int width = data.getWidthInDataColumns();
        int[] mapped = new int[result.blocks().size()];
        for (int i = 0; i < mapped.length; i++) {
            mapped[i] = data.mapping.addIfNotPresentAndGetId(result.biomes().get(i), result.blocks().get(i));
        }
        int total = 0;
        for (short size : result.sizes()) {
            total += size;
        }
        long[] points = unpack(result.packed(), total);
        int next = 0;
        for (int i = 0; i < result.indices().length; i++) {
            long[] column = Arrays.copyOfRange(points, next, next + result.sizes()[i]);
            next += column.length;
            for (int k = 0; k < column.length; k++) {
                column[k] = FullDataPointUtil.setId(column[k], mapped[FullDataPointUtil.getId(column[k])]);
            }
            int index = result.indices()[i];
            data.setSingleColumn(LongArrayList.wrap(column), index / width, index % width,
                    EDhApiWorldGenerationStep.fromValue(result.steps()[i]), EDhApiWorldCompressionMode.MERGE_SAME_BLOCKS);
        }
    }

    /** 같은 자리의 바이트끼리 모아 압축한다: 번호와 빛은 거의 같은 값이라 잘 줄어든다. */
    private static byte[] pack(LongArrayList points) {
        int count = points.size();
        byte[] raw = new byte[count * 8];
        for (int i = 0; i < count; i++) {
            long point = points.getLong(i);
            for (int part = 0; part < 8; part++) {
                raw[part * count + i] = (byte) (point >>> part * 8);
            }
        }
        Deflater deflater = new Deflater(Deflater.BEST_SPEED, true);
        try {
            deflater.setInput(raw);
            deflater.finish();
            byte[] buffer = new byte[raw.length / 4 + 64];
            int size = 0;
            while (!deflater.finished()) {
                if (size == buffer.length) {
                    buffer = Arrays.copyOf(buffer, buffer.length * 2);
                }
                size += deflater.deflate(buffer, size, buffer.length - size);
            }
            return Arrays.copyOf(buffer, size);
        } finally {
            deflater.end();
        }
    }

    private static long[] unpack(byte[] packed, int count) {
        // nowrap 형식은 끝에 빈 바이트 하나가 더 필요할 수 있다
        byte[] input = Arrays.copyOf(packed, packed.length + 1);
        byte[] raw = new byte[count * 8];
        Inflater inflater = new Inflater(true);
        try {
            inflater.setInput(input);
            int size = 0;
            while (size < raw.length) {
                int read = inflater.inflate(raw, size, raw.length - size);
                if (read == 0) {
                    throw new IllegalStateException("Remembered distant preview is broken");
                }
                size += read;
            }
        } catch (DataFormatException e) {
            throw new IllegalStateException("Remembered distant preview is broken", e);
        } finally {
            inflater.end();
        }
        long[] points = new long[count];
        for (int part = 0; part < 8; part++) {
            for (int i = 0; i < count; i++) {
                points[i] |= (raw[part * count + i] & 0xFFL) << part * 8;
            }
        }
        return points;
    }

    // ---- 결과를 정하는 것 모두의 해시 ----

    private long start() {
        return mix(mix(1, stage), version);
    }

    private long columns(long hash, int baseX, int baseZ, int size) {
        for (int i = 0; i < size * size; i++) {
            int index = FullDataSourceV2.relativePosToIndex(baseX + i / size, baseZ + i % size);
            LongArrayList column = data.dataPoints[index];
            int points = column == null ? -1 : column.size();
            hash = mix(mix(hash, points), data.columnGenerationSteps.getByte(index));
            for (int k = 0; k < points; k++) {
                long point = column.getLong(k);
                int id = FullDataPointUtil.getId(point);
                // 빈 열은 0 하나뿐이고, 그 번호는 번호표에 없을 수 있다
                hash = mix(mix(hash, FullDataPointUtil.setId(point, 0)), point == 0 || id >= ids.length ? 0 : ids[id]);
            }
        }
        return hash;
    }

    private static long mixAll(long hash, int[] values) {
        hash = mix(hash, values == null ? 0 : 1);
        for (int i = 0; values != null && i < values.length; i++) {
            hash = mix(hash, values[i]);
        }
        return hash;
    }

    private static long mix(long hash, long value) {
        long next = (hash ^ value) * 0x9E3779B97F4A7C15L;
        return next ^ next >>> 32;
    }
}
