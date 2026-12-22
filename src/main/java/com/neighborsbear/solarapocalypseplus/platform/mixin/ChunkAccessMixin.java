package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import com.neighborsbear.solarapocalypseplus.world.gen.StagedChunk;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** 청크마다 새 청크 처리를 마지막으로 받은 단계를 붙여 둔다 (44-2). 작업 스레드에서 쓰고 서버 스레드에서 읽는다. */
@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin implements StagedChunk {

    @Unique
    private volatile int solarapocalypseplus$stage = ChunkStages.UNKNOWN;

    @Override
    public int solarapocalypseplus$getStage() {
        return solarapocalypseplus$stage;
    }

    @Override
    public void solarapocalypseplus$setStage(int stage) {
        solarapocalypseplus$stage = stage;
    }
}
