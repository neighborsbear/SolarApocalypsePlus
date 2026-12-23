package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 하늘에서 떨어진 메테오 기록 (오버월드). 미리 계산하지 않고 실제로 떨어진 순간에만 추가한다.
 * 나침반이 읽는다. 이리듐을 다 캔 메테오(떨어진 것, 구조물)도 기록해 나침반이 다시 훑지 않게 한다.
 * 차원마다 그 차원의 data/solarapocalypseplus_meteors.dat 에 저장된다 (39-5: 행성에도 떨어짐, 오버월드 파일은 그대로).
 */
public class MeteorData extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_meteors";

    public record Fallen(BlockPos pos, MeteorSize size, long gameTime) {
    }

    private final List<Fallen> fallen = new ArrayList<>();
    /** 이리듐을 다 캔 떨어진 메테오 (중심 BlockPos.asLong) */
    private final LongSet exhaustedFallen = new LongOpenHashSet();
    /** 이리듐을 다 캔 메테오 구조물 (시작 청크 ChunkPos.toLong) */
    private final LongSet exhaustedStructures = new LongOpenHashSet();

    public static MeteorData get(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(MeteorData::new, MeteorData::load), FILE_NAME);
    }

    private static MeteorData load(CompoundTag tag, HolderLookup.Provider registries) {
        MeteorData data = new MeteorData();
        ListTag list = tag.getList("Fallen", Tag.TAG_COMPOUND);
        MeteorSize[] sizes = MeteorSize.values();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int ordinal = Math.max(0, Math.min(entry.getInt("Size"), sizes.length - 1));
            data.fallen.add(new Fallen(BlockPos.of(entry.getLong("Pos")), sizes[ordinal], entry.getLong("Time")));
        }
        for (long key : tag.getLongArray("ExhaustedFallen")) {
            data.exhaustedFallen.add(key);
        }
        for (long key : tag.getLongArray("ExhaustedStructures")) {
            data.exhaustedStructures.add(key);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Fallen meteor : fallen) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", meteor.pos().asLong());
            entry.putInt("Size", meteor.size().ordinal());
            entry.putLong("Time", meteor.gameTime());
            list.add(entry);
        }
        tag.put("Fallen", list);
        tag.putLongArray("ExhaustedFallen", exhaustedFallen.toLongArray());
        tag.putLongArray("ExhaustedStructures", exhaustedStructures.toLongArray());
        return tag;
    }

    public void add(BlockPos pos, MeteorSize size, long gameTime) {
        fallen.add(new Fallen(pos.immutable(), size, gameTime));
        setDirty();
    }

    public List<Fallen> fallen() {
        return Collections.unmodifiableList(fallen);
    }

    public boolean isExhausted(Fallen meteor) {
        return exhaustedFallen.contains(meteor.pos().asLong());
    }

    public void markExhausted(Fallen meteor) {
        if (exhaustedFallen.add(meteor.pos().asLong())) {
            setDirty();
        }
    }

    public boolean isStructureExhausted(long startChunk) {
        return exhaustedStructures.contains(startChunk);
    }

    public void markStructureExhausted(long startChunk) {
        if (exhaustedStructures.add(startChunk)) {
            setDirty();
        }
    }

    /** 가장 가까운 기록. 없으면 null. */
    public Fallen nearest(BlockPos from) {
        Fallen best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Fallen meteor : fallen) {
            double distance = meteor.pos().distSqr(from);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = meteor;
            }
        }
        return best;
    }
}
