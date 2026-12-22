package com.neighborsbear.solarapocalypseplus.world.gen;

/** 새 청크 처리를 마지막으로 받은 단계를 기억하는 청크 (Mixin 이 ChunkAccess 에 붙인다). */
public interface StagedChunk {
    /** Stage.ordinal(), 기록이 없으면 {@link ChunkStages#UNKNOWN} */
    int solarapocalypseplus$getStage();

    void solarapocalypseplus$setStage(int stage);
}
