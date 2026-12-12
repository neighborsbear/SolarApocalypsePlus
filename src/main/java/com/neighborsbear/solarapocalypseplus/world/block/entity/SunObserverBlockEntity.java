package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 태양 관측기의 상태와 동작. 재료 넣기·꺼내기·시간 쌓기·저장은 CoordinateDeviceBlockEntity.
 * <p>
 * 빈 좌표 결정과 감광판이 다 들어가면 낮(trackStart ~ trackEnd) 동안 태양을 추적해 추적 시간을 쌓는다 (사용자 결정: 누적).
 * 밤에는 멈추기만 하고 쌓인 시간은 남는다. 쌓인 시간이 낮 하루 길이(trackEnd - trackStart)가 되면 태양 좌표를 만든다.
 * 낮에 검사(checkInterval틱마다)했을 때 위가 하늘에 드러나 있지 않거나 비가 오면(rainObscures) 쌓인 시간이 0이 된다.
 * <p>
 * 쌓는 양은 지난 검사부터 지금까지 중 낮에 든 시간이다. 그래서 침대·명령어로 시간을 건너뛰면 해 뜬 시각부터 지금까지가
 * 쌓인다 (사용자 결정, 의도된 꼼수). 청크가 로드되지 않은 동안은 가려졌는지 검사하지 않는다.
 */
public class SunObserverBlockEntity extends CoordinateDeviceBlockEntity {
    private static final long DAY = 24000L;
    private static final String KEY = "block.solarapocalypseplus.sun_observer.";

    private static volatile int trackStart = 0;
    private static volatile int trackEnd = 12000;
    private static volatile int checkInterval = 20;
    private static volatile boolean rainObscures = true;

    public SunObserverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUN_OBSERVER.get(), pos, state);
    }

    public static void configure(int start, int end, int interval, boolean rain) {
        trackStart = start;
        trackEnd = end;
        checkInterval = interval;
        rainObscures = rain;
    }

    /** 해 뜨는 시각 (태양 집열기도 쓴다). */
    static int trackStart() {
        return trackStart;
    }

    /** 비가 태양을 가리는지 (태양 집열기도 쓴다). */
    static boolean rainObscures() {
        return rainObscures;
    }

    private static long dayLength() {
        return trackEnd - trackStart;
    }

    /** 낮인지 (태양 집열기도 쓴다). */
    static boolean isDay(long time) {
        long tod = Math.floorMod(time, DAY);
        return tod >= trackStart && tod < trackEnd;
    }

    /** 시각 0부터 time까지 낮에 든 틱 수. 두 시각의 차가 그 사이의 낮 시간이다 (태양 집열기도 쓴다). */
    static long daylightUntil(long time) {
        long tod = Math.floorMod(time, DAY);
        return Math.floorDiv(time, DAY) * dayLength() + Math.max(0, Math.min(tod, trackEnd) - trackStart);
    }

    private boolean obscured() {
        return !level.canSeeSky(worldPosition.above()) || (rainObscures && level.isRaining());
    }

    @Override
    protected Item materialItem() {
        return ModItems.PHOTOSENSITIVE_PLATE.get();
    }

    @Override
    protected Item resultItem() {
        return ModItems.SUN_COORDINATES.get();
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
        return dayLength();
    }

    /** 하늘이 있고 시간이 흐르는 차원에서만 태양을 볼 수 있다. */
    @Override
    @Nullable
    protected Component problem() {
        if (level == null || !level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime()) {
            return Component.translatable(KEY + "no_sun");
        }
        return null;
    }

    @Override
    protected long gained(long from, long to) {
        return daylightUntil(to) - daylightUntil(from);
    }

    @Override
    protected boolean disturbed(long time) {
        return isDay(time) && obscured();
    }

    @Override
    protected Component progressText(long time, int percent) {
        if (!isDay(time)) {
            // 다음 해 뜰 때까지, 올림
            long untilSunrise = Math.floorMod(trackStart - Math.floorMod(time, DAY), DAY);
            long minutes = Math.max(1, (untilSunrise + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE);
            return Component.translatable(KEY + "waiting", percent, minutes);
        }
        if (obscured()) {
            return Component.translatable(KEY + "obscured");
        }
        return Component.translatable(KEY + "tracking", percent);
    }
}
