package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/**
 * 블록 사슬의 기본값. 실제 값은 config 에서 바뀔 수 있다.
 * 위치 i (0 ~ 마지막-1) 의 대상 블록은 태그 #solarapocalypseplus:chains/<id>/<i> 로 정한다.
 * 단계별 배열의 순서: 유예, 1, 2, 3, 4, 라스트, 종말.
 *
 * @param results      위치별 블록 id. 마지막 위치는 보통 "minecraft:air" (소멸)
 * @param floor        단계별 최소 위치. 이보다 뒤에 있는 블록은 즉시 이 위치로 (-1 = 없음)
 * @param step         [단계][위치] 검사될 때 위치 i 에서 i+1 로 갈 확률
 * @param jump         단계별, 검사될 때 두 칸 전진할 확률
 * @param chunkAdvance 단계별, 새 청크 생성 시 전진하는 칸 수
 * @param columns      단계별, 청크당 틱마다 검사하는 열 수 (SURFACE·TOP 사슬)
 * @param dropItems    마지막 위치(소멸)로 갈 때 아이템을 떨어뜨리며 부순다 (새 청크 생성 때는 제외)
 * @param waterMultiplier 0 보다 크면 TOP 사슬이 하늘빛 드는 물에 닿아도 진행하고, 그때 확률에 이 배율을 곱한다 (0 = 끔)
 */
public record ChainDef(String id, List<String> results, ChainMode mode,
                       int[] floor, double[][] step, double[] jump,
                       int[] chunkAdvance, int[] columns, boolean dropItems,
                       double waterMultiplier) {
}