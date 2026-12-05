package com.neighborsbear.solarapocalypseplus.core;

/**
 * 특정 시점의 진행 상태.
 * @param tick     계산에 쓴 월드 시간
 * @param day      일차 (1부터)
 * @param stage    현재 단계
 * @param progress 단계 안의 진행률 0.0 ~ 1.0
 * @param hasNext  다음 단계가 있는가 (종말이 꺼진 라스트, 종말 단계에서는 false)
 */
public record ProgressState(long tick, long day, Stage stage, double progress, boolean hasNext) {
}