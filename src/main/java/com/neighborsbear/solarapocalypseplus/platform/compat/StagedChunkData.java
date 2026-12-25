package com.neighborsbear.solarapocalypseplus.platform.compat;

import java.util.Map;

/**
 * Distant Horizons 의 자료(FullDataSourceV2)에 든 실제 청크 → 읽힐 때의 단계. 없으면 null.
 * DH 의 저장 알림은 구역 단위라 아직 저장되지 않은 청크도 함께 알리므로, 저장되는 자료에 직접 실어 나른다.
 */
public interface StagedChunkData {
    Map<Long, Integer> solarapocalypseplus$getChunkStages();
}
