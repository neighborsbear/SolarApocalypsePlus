package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 태양 관측기의 상태와 동작.
 * <p>
 * 빈 좌표 결정과 감광판이 다 들어가면 낮(trackStart ~ trackEnd) 동안 태양을 추적해 추적 시간을 쌓는다 (사용자 결정: 누적).
 * 밤에는 멈추기만 하고 쌓인 시간은 남는다. 쌓인 시간이 낮 하루 길이(trackEnd - trackStart)가 되면 "측정됨"이 되고
 * 재료를 써서 태양 좌표 1개를 만든다. 측정된 장치는 재료를 넣는 즉시 좌표를 만든다.
 * 낮에 검사(checkInterval틱마다)했을 때 위가 하늘에 드러나 있지 않거나 비가 오면(rainObscures) 쌓인 시간이 0이 된다.
 * <p>
 * 쌓는 양은 지난 검사부터 지금까지 중 낮에 든 시간이다. 그래서 침대·명령어로 시간을 건너뛰면 해 뜬 시각부터 지금까지가
 * 쌓인다 (사용자 결정, 의도된 꼼수). 시간이 뒤로 가면 쌓지 않고 기준만 옮긴다.
 * 청크가 로드되지 않은 동안은 가려졌는지 검사하지 않고, 다시 로드되면 그동안의 낮 시간도 쌓는다.
 */
public class SunObserverBlockEntity extends BlockEntity {
    private static final long DAY = 24000L;
    private static final String KEY = "block.solarapocalypseplus.sun_observer.";

    private static volatile int trackStart = 0;
    private static volatile int trackEnd = 12000;
    private static volatile int checkInterval = 20;
    private static volatile boolean rainObscures = true;

    private ItemStack crystal = ItemStack.EMPTY;
    private ItemStack plate = ItemStack.EMPTY;
    private ItemStack result = ItemStack.EMPTY;
    /** 한 번 측정을 마쳤는지. 부수면 사라진다. */
    private boolean calibrated;
    /** 쌓인 추적 시간(틱). */
    private long tracked;
    /** 지난 검사 때의 dayTime. -1 = 없음 (다음 검사가 기준만 잡는다). */
    private long lastTime = -1;

    public SunObserverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUN_OBSERVER.get(), pos, state);
    }

    public static void configure(int start, int end, int interval, boolean rain) {
        trackStart = start;
        trackEnd = end;
        checkInterval = interval;
        rainObscures = rain;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SunObserverBlockEntity observer) {
        if (level.getGameTime() % checkInterval == 0) {
            observer.check();
        }
    }

    private boolean ready() {
        return !crystal.isEmpty() && !plate.isEmpty() && result.isEmpty();
    }

    /** 하늘이 있고 시간이 흐르는 차원에서만 태양을 볼 수 있다. */
    private boolean hasSun() {
        return level != null && level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime();
    }

    private boolean obscured() {
        return !level.canSeeSky(worldPosition.above()) || (rainObscures && level.isRaining());
    }

    private static long dayLength() {
        return trackEnd - trackStart;
    }

    private static boolean isDay(long time) {
        long tod = Math.floorMod(time, DAY);
        return tod >= trackStart && tod < trackEnd;
    }

    /** 시각 0부터 time까지 낮에 든 틱 수. 두 시각의 차가 그 사이의 낮 시간이다. */
    private static long daylightUntil(long time) {
        long tod = Math.floorMod(time, DAY);
        return Math.floorDiv(time, DAY) * dayLength() + Math.max(0, Math.min(tod, trackEnd) - trackStart);
    }

    /** 추적을 처음부터: 쌓인 시간을 지우고 다음 검사가 기준을 잡게 한다. */
    private void resetTracking() {
        tracked = 0;
        lastTime = -1;
        setChanged();
    }

    private void check() {
        if (!ready()) {
            if (tracked != 0 || lastTime >= 0) {
                resetTracking();
            }
            return;
        }
        if (calibrated) {
            produce();
            return;
        }
        if (!hasSun()) {
            return;
        }
        long time = level.getDayTime();
        if (lastTime >= 0 && time > lastTime) {
            tracked += daylightUntil(time) - daylightUntil(lastTime);
        }
        lastTime = time;
        if (isDay(time) && obscured()) {
            tracked = 0;
        }
        setChanged();
        if (tracked >= dayLength()) {
            calibrated = true;
            produce();
        }
    }

    private void produce() {
        crystal = ItemStack.EMPTY;
        plate = ItemStack.EMPTY;
        result = new ItemStack(ModItems.SUN_COORDINATES.get());
        tracked = 0;
        lastTime = -1;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.0f);
    }

    public InteractionResult use(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.BLANK_COORDINATE_CRYSTAL.get())) {
            if (crystal.isEmpty() && result.isEmpty()) {
                crystal = held.split(1);
                inserted(player);
                return InteractionResult.CONSUME;
            }
            status(player);
            return InteractionResult.CONSUME;
        }
        if (held.is(ModItems.PHOTOSENSITIVE_PLATE.get())) {
            if (plate.isEmpty() && result.isEmpty()) {
                plate = held.split(1);
                inserted(player);
                return InteractionResult.CONSUME;
            }
            status(player);
            return InteractionResult.CONSUME;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!result.isEmpty()) {
            give(player, result);
            result = ItemStack.EMPTY;
            setChanged();
            return InteractionResult.CONSUME;
        }
        if (held.isEmpty() && player.isShiftKeyDown() && (!crystal.isEmpty() || !plate.isEmpty())) {
            give(player, crystal);
            give(player, plate);
            crystal = ItemStack.EMPTY;
            plate = ItemStack.EMPTY;
            resetTracking();
            return InteractionResult.CONSUME;
        }
        status(player);
        return InteractionResult.CONSUME;
    }

    private void inserted(Player player) {
        // 넣은 순간부터 추적 (낮이면 바로 쌓이기 시작)
        tracked = 0;
        lastTime = level.getDayTime();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (ready() && calibrated) {
            produce();
        }
        status(player);
    }

    private void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    /** 액션바에 지금 상태를 보여 준다. */
    private void status(Player player) {
        player.displayClientMessage(statusText(), true);
    }

    private Component statusText() {
        if (!result.isEmpty()) {
            return Component.translatable(KEY + "done");
        }
        if (crystal.isEmpty() || plate.isEmpty()) {
            Component missing = crystal.isEmpty() && plate.isEmpty()
                    ? Component.translatable(KEY + "both")
                    : (crystal.isEmpty() ? ModItems.BLANK_COORDINATE_CRYSTAL.get() : ModItems.PHOTOSENSITIVE_PLATE.get())
                            .getDescription();
            return Component.translatable(calibrated ? KEY + "calibrated" : KEY + "needs", missing);
        }
        if (!hasSun()) {
            return Component.translatable(KEY + "no_sun");
        }
        long time = level.getDayTime();
        int percent = (int) Math.min(99, tracked * 100 / Math.max(1, dayLength()));
        if (!isDay(time)) {
            // 다음 해 뜰 때까지. 게임 시간 1200틱 = 실제 1분, 올림
            long untilSunrise = Math.floorMod(trackStart - Math.floorMod(time, DAY), DAY);
            long minutes = Math.max(1, (untilSunrise + 1199) / 1200);
            return Component.translatable(KEY + "waiting", percent, minutes);
        }
        if (obscured()) {
            return Component.translatable(KEY + "obscured");
        }
        return Component.translatable(KEY + "tracking", percent);
    }

    public void dropContents() {
        if (level == null) {
            return;
        }
        double x = worldPosition.getX();
        double y = worldPosition.getY();
        double z = worldPosition.getZ();
        for (ItemStack stack : new ItemStack[] {crystal, plate, result}) {
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, x, y, z, stack);
            }
        }
        crystal = ItemStack.EMPTY;
        plate = ItemStack.EMPTY;
        result = ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Crystal", crystal.save(new CompoundTag()));
        tag.put("Plate", plate.save(new CompoundTag()));
        tag.put("Result", result.save(new CompoundTag()));
        tag.putBoolean("Calibrated", calibrated);
        tag.putLong("Tracked", tracked);
        tag.putLong("LastTime", lastTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        crystal = ItemStack.of(tag.getCompound("Crystal"));
        plate = ItemStack.of(tag.getCompound("Plate"));
        result = ItemStack.of(tag.getCompound("Result"));
        calibrated = tag.getBoolean("Calibrated");
        tracked = tag.getLong("Tracked");
        lastTime = tag.contains("LastTime") ? tag.getLong("LastTime") : -1;
    }
}
