package com.neighborsbear.solarapocalypseplus.core;

/** 사슬을 어디서 검사하는가. */
public enum ChainMode {
    /** 각 열의 맨 위 블록 (나뭇잎 무시, 물 아래 제외). 지표 풍화. */
    SURFACE,
    /** 각 열의 맨 위 블록 (나뭇잎·풀·꽃 포함). 잎과 식물. */
    TOP,
    /** 공기 또는 용암에 닿은 블록 (구간마다 무작위 위치 검사). 암석 용융. */
    EXPOSED
}
