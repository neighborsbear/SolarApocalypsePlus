package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/**
 * 설치된 성화대 목록 (차원 + 아래 칸 위치), 설치한 순서대로. 마지막 것이 적용된다.
 * 오버월드의 data/solarapocalypseplus_relay_flames.dat 에 저장된다.
 */
public class RelayFlameData extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID + "_relay_flames";

    private final List<GlobalPos> flames = new ArrayList<>();

    public static RelayFlameData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(RelayFlameData::new, RelayFlameData::load), FILE_NAME);
    }

    private static RelayFlameData load(CompoundTag tag, HolderLookup.Provider registries) {
        RelayFlameData data = new RelayFlameData();
        ListTag list = tag.getList("Flames", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation dimension = ResourceLocation.tryParse(entry.getString("Dimension"));
            if (dimension != null) {
                data.flames.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dimension),
                        BlockPos.of(entry.getLong("Pos"))));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (GlobalPos flame : flames) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Dimension", flame.dimension().location().toString());
            entry.putLong("Pos", flame.pos().asLong());
            list.add(entry);
        }
        tag.put("Flames", list);
        return tag;
    }

    /** 목록 끝에 붙인다 (이미 있으면 끝으로 옮긴다). */
    public void add(GlobalPos flame) {
        flames.remove(flame);
        flames.add(flame);
        setDirty();
    }

    public void remove(GlobalPos flame) {
        if (flames.remove(flame)) {
            setDirty();
        }
    }

    /** 최근에 설치한 것부터. 복사본이다. */
    public List<GlobalPos> newestFirst() {
        List<GlobalPos> copy = new ArrayList<>(flames);
        java.util.Collections.reverse(copy);
        return copy;
    }
}
