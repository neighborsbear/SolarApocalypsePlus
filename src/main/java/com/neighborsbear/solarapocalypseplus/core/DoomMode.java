package com.neighborsbear.solarapocalypseplus.core;

/**
 * 종말 단계의 방식.
 * SURVIVE: 위험선이 단계 설정 그대로 (기본 Y-32). 그 아래에서 버틸 수 있다.
 * BURN: 높이 제한이 사라진다. 생물은 어디서나 타고(물속 제외), 블록 사슬과 물 증발이 월드 바닥까지.
 * END: 오버월드의 모든 생물이 물속이어도 타며 지속 피해로 결국 죽는다. 오버월드에서 죽은 플레이어는 관전 모드.
 */
public enum DoomMode {
    SURVIVE,
    BURN,
    END
}
