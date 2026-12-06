package com.neighborsbear.solarapocalypseplus.core;

import java.util.List;

/**
 * 블록 사슬의 기본값. 실제 값은 config 에서 바뀔 수 있다.
 * 위치 i (0 ~ 마지막-1) 의 대상 블록은 태그 #solarapocalypseplus:chains/<id>/<i> 로 정한다.
 * 모든 배열은 단계별 값이다 (유예, 1, 2, 3, 4, 라스트, 종말).
 *
 * @param results      위치별 블록 id. 마지막 위치는 보통 "minecraft:air" (소멸)
 * @param floor        단계별 최소 위치. 이보다 뒤에 있는 블록은 즉시 이 위치로 (-1 = 없음)
 * @param step         검사될 때 한 칸 전진할 확률
 * @param jump         검사될 때 두 칸 전진할 확률
 * @param finalStep    마지막 바로 앞 위치에서 소멸로 넘어갈 확률 (-1 = step 과 같음)
 * @param chunkAdvance 새 청크 생성 시 전진하는 칸 수
 * @param columns      청크당 틱마다 검사하는 열 수 (SURFACE 사슬)
 */
public record ChainDef(String id, List<String> results, ChainMode mode,
                       int[] floor, double[] step, double[] jump, double[] finalStep,
                       int[] chunkAdvance, int[] columns) {
}