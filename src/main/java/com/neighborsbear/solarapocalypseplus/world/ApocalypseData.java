package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** 월드에 저장되는 재앙 상태. 오버월드의 data/solarapocalypseplus.dat 에 저장된다. */
public class ApocalypseData extends SavedData {
    private static final String FILE_NAME = SolarApocalypsePlus.MODID;

    private long highestTick;
    private boolean restored;
    /** 복원된 게임 틱 (gameTime). -1 = 모름 (연출 없음) */
    private long restoredAt = -1L;
    private boolean flashShown;

    public static ApocalypseData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(ApocalypseData::new, ApocalypseData::load), FILE_NAME);
    }

    private static ApocalypseData load(CompoundTag tag, HolderLookup.Provider registries) {
        ApocalypseData data = new ApocalypseData();
        data.highestTick = tag.getLong("HighestTick");
        data.restored = tag.getBoolean("Restored");
        data.restoredAt = tag.contains("RestoredAt") ? tag.getLong("RestoredAt") : -1L;
        data.flashShown = tag.getBoolean("FlashShown");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("HighestTick", highestTick);
        tag.putBoolean("Restored", restored);
        tag.putLong("RestoredAt", restoredAt);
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

    /** 복원된 게임 틱. -1 = 모름 */
    public long getRestoredAt() {
        return restoredAt;
    }

    public void setRestoredAt(long restoredAt) {
        if (this.restoredAt != restoredAt) {
            this.restoredAt = restoredAt;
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