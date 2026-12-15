package com.neighborsbear.solarapocalypseplus.core;

/**
 * 플레이어 체온을 어느 시스템이 맡는가.
 * AUTO: Tough As Nails(체온 기능 켜짐)가 있으면 TaN, 없으면 내장.
 * BUILTIN: 항상 내장 (이 모드의 더위 상태이상과 열사병 피해).
 * TOUGH_AS_NAILS: TaN. 없으면 내장으로 대체하고 로그에 경고.
 */
public enum TemperatureSystem {
    AUTO,
    BUILTIN,
    TOUGH_AS_NAILS
}
