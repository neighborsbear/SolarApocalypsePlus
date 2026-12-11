package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 하늘에서 떨어진 메테오 기록 (오버월드). 미리 계산하지 않고 실제로 떨어진 순간에만 추가한다.
 * 나침반이 읽는다. 오버월드의 data/solarapocalypseplus_meteors.dat 에 저장된다.
 */
public class MeteorData extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_meteors";

    public record Fallen(BlockPos pos, MeteorSize size, long gameTime) {
    }

    private final List<Fallen> fallen = new ArrayList<>();

    public static MeteorData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(MeteorData::load, MeteorData::new, FILE_NAME);
    }

    private static MeteorData load(CompoundTag tag) {
        MeteorData data = new MeteorData();
        ListTag list = tag.getList("Fallen", Tag.TAG_COMPOUND);
        MeteorSize[] sizes = MeteorSize.values();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int ordinal = Math.max(0, Math.min(entry.getInt("Size"), sizes.length - 1));
            data.fallen.add(new Fallen(BlockPos.of(entry.getLong("Pos")), sizes[ordinal], entry.getLong("Time")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Fallen meteor : fallen) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", meteor.pos().asLong());
            entry.putInt("Size", meteor.size().ordinal());
            entry.putLong("Time", meteor.gameTime());
            list.add(entry);
        }
        tag.put("Fallen", list);
        return tag;
    }

    public void add(BlockPos pos, MeteorSize size, long gameTime) {
        fallen.add(new Fallen(pos.immutable(), size, gameTime));
        setDirty();
    }

    public List<Fallen> fallen() {
        return Collections.unmodifiableList(fallen);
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
