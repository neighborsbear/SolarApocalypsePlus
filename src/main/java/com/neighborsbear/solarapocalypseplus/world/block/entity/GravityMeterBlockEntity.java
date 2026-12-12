package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 중력 측정기의 상태와 동작 (22-3). 재료 넣기·꺼내기·시간 쌓기·저장은 CoordinateDeviceBlockEntity.
 * <p>
 * 오버월드 최심층(maxY 이하)에서 빈 좌표 결정과 기준 추가 다 들어가면 낮밤 없이 시간을 쌓고,
 * measureTime만큼 쌓이면 지구의 질량·중심을 잰 것으로 보고 지구 좌표를 만든다.
 * 방해 조건은 없다 (사용자 결정: 깊은 곳까지 내려가는 것이 어려움).
 */
public class GravityMeterBlockEntity extends CoordinateDeviceBlockEntity {
    private static final String KEY = "block.solarapocalypseplus.gravity_meter.";

    private static volatile int maxY = -50;
    private static volatile long measureTime = 24000L;
    private static volatile int checkInterval = 20;

    public GravityMeterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GRAVITY_METER.get(), pos, state);
    }

    public static void configure(int maxHeight, long time, int interval) {
        maxY = maxHeight;
        measureTime = time;
        checkInterval = interval;
    }

    @Override
    protected Item materialItem() {
        return ModItems.REFERENCE_WEIGHT.get();
    }

    @Override
    protected Item resultItem() {
        return ModItems.EARTH_COORDINATES.get();
    }

    @Override
    protected String key() {
        return KEY;
    }

    @Override
    protected int interval() {
        return checkInterval;
    }

    @Override
    protected long required() {
        return measureTime;
    }

    /** 지구(오버월드)의 maxY 이하에서만 잰다. */
    @Override
    @Nullable
    protected Component problem() {
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return Component.translatable(KEY + "no_earth");
        }
        if (worldPosition.getY() > maxY) {
            return Component.translatable(KEY + "too_shallow", maxY);
        }
        return null;
    }

    @Override
    protected long gained(long from, long to) {
        return to - from;
    }

    @Override
    protected boolean disturbed(long time) {
        return false;
    }

    @Override
    protected Component progressText(long time, int percent) {
        long left = Math.max(0, measureTime - tracked);
        long minutes = Math.max(1, (left + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE);
        return Component.translatable(KEY + "measuring", percent, minutes);
    }
}
