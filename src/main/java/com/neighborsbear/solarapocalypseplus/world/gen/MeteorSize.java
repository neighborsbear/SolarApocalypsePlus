package com.neighborsbear.solarapocalypseplus.world.gen;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * 메테오 크기. 반지름(가로·세로)은 최소값 + 0~폭 사이에서 무작위. 크기별 구조물이 따로 있고
 * 나오는 비율은 structure_set 의 weight 로 정한다 (데이터팩).
 */
public enum MeteorSize implements StringRepresentable {
    SMALL("small", 3.0f, 1.5f, 2.5f, 1.0f, 0.3f),
    MEDIUM("medium", 5.0f, 1.5f, 4.0f, 1.0f, 0.2f),
    LARGE("large", 7.0f, 2.0f, 5.5f, 1.5f, 0.12f);

    public static final Codec<MeteorSize> CODEC = StringRepresentable.fromEnum(MeteorSize::values);

    private final String name;
    public final float radius;
    public final float radiusSpread;
    public final float height;
    public final float heightSpread;
    /** 속(중심 45%)에서 이리듐 광석이 될 확률. 클수록 속이 넓어 낮춘다. */
    public final float coreIridiumChance;

    MeteorSize(String name, float radius, float radiusSpread, float height, float heightSpread, float coreIridiumChance) {
        this.name = name;
        this.radius = radius;
        this.radiusSpread = radiusSpread;
        this.height = height;
        this.heightSpread = heightSpread;
        this.coreIridiumChance = coreIridiumChance;
    }

    /** 덩어리가 들어가는 상자의 반 크기 */
    public int extent() {
        return (int) Math.ceil(radius + radiusSpread) + 1;
    }

    public int maxHeight() {
        return (int) Math.ceil(height + heightSpread);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
