package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** 월드에 저장되는 재앙 상태. 오버월드의 data/solarapocalypseplus.dat 에 저장된다. */
public class ApocalypseData extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID;

    private long highestTick;
    private boolean restored;
    private boolean flashShown;

    public static ApocalypseData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(ApocalypseData::load, ApocalypseData::new, FILE_NAME);
    }

    private static ApocalypseData load(CompoundTag tag) {
        ApocalypseData data = new ApocalypseData();
        data.highestTick = tag.getLong("HighestTick");
        data.restored = tag.getBoolean("Restored");
        data.flashShown = tag.getBoolean("FlashShown");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("HighestTick", highestTick);
        tag.putBoolean("Restored", restored);
        tag.putBoolean("FlashShown", flashShown);
        return tag;
    }

    public long getHighestTick() {
        return highestTick;
    }

    public void setHighestTick(long highestTick) {
        if (this.highestTick != highestTick) {
            this.highestTick = highestTick;
            setDirty();
        }
    }

    public boolean isRestored() {
        return restored;
    }

    public void setRestored(boolean restored) {
        if (this.restored != restored) {
            this.restored = restored;
            setDirty();
        }
    }

    public boolean isFlashShown() {
        return flashShown;
    }

    public void setFlashShown(boolean flashShown) {
        if (this.flashShown != flashShown) {
            this.flashShown = flashShown;
            setDirty();
        }
    }
}