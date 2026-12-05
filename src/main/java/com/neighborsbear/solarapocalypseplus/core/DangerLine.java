package com.neighborsbear.solarapocalypseplus.core;

/**
 * 한 단계의 위험선.
 * @param sunRate     낮에 하늘에 노출되었을 때 초당 열기 (0 = 없음)
 * @param ambientMinY 이 Y 이상에 있으면 주변 열기를 받는다. OFF = 없음, EVERYWHERE = 어디서나
 * @param ambientRate 주변 열기의 초당 열기
 * @param fireSky     낮에 하늘에 노출되면 불이 붙는가
 * @param fireMinY    이 Y 이상에 있으면 낮밤 없이 불이 붙는다. OFF = 없음
 * @param rainAllowed 이 단계에서 오버월드에 비가 올 수 있는가
 * @param heatStroke  이 단계에서 열사병(더위 Ⅳ와 피해)이 일어나는가. false 면 더위는 Ⅲ 까지만
 */
public record DangerLine(double sunRate, int ambientMinY, double ambientRate,
                         boolean fireSky, int fireMinY, boolean rainAllowed, boolean heatStroke) {
    public static final int OFF = 2048;
    public static final int EVERYWHERE = -2048;
}