package com.neighborsbear.solarapocalypseplus.core;

/**
 * 한 단계의 위험선.
 * @param sunHeat     낮에 하늘에 노출되면 햇빛 열기를 받는가
 * @param ambientMinY 이 Y 이상에 있으면 주변 열기를 받는다. OFF = 없음, EVERYWHERE = 어디서나
 */
public record DangerLine(boolean sunHeat, int ambientMinY) {
    public static final int OFF = 2048;
    public static final int EVERYWHERE = -2048;
}