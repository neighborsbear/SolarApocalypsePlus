package com.neighborsbear.solarapocalypseplus.core;

/**
 * 틱마다 블록 변화에 쓸 시간을 정하는 방식.
 * AUTO: 이 컴퓨터에서 게임의 다른 작업이 쓰고 남는 시간의 일부.
 * CUSTOM: 직접 정한 밀리초.
 */
public enum BlockWorkMode {
    AUTO,
    CUSTOM
}
