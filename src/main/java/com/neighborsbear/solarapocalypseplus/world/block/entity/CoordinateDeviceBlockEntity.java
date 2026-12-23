package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 좌표 장치(태양 관측기·중력 측정기)의 공통 부분.
 * <p>
 * 빈 좌표 결정과 장치별 재료를 손에 들고 오른쪽 클릭으로 하나씩 넣는다 (GUI 없음).
 * 빈손 오른쪽 클릭은 상태를 액션바에 보여 주고, 웅크리고 빈손 오른쪽 클릭은 결과물을, 없으면 넣은 재료를 꺼낸다.
 * <p>
 * 재료가 다 들어가면 검사(interval()틱마다)마다 지난 검사부터 지금까지(dayTime 기준) 장치가 정한 만큼 시간을 쌓고,
 * required()만큼 쌓이면 "측정됨"이 되어 재료를 써서 좌표 1개를 만든다. 측정된 장치는 재료를 넣는 즉시 좌표를 만든다.
 * 측정 기록은 블록 엔티티에만 있어 부수면 사라진다. dayTime 기준이라 침대·/time으로 건너뛴 시간도 쌓인다 (사용자 결정).
 * 시간이 뒤로 가면 쌓지 않고 기준만 옮긴다. 청크가 로드되지 않은 동안의 시간도 다시 로드되면 쌓인다.
 */
public abstract class CoordinateDeviceBlockEntity extends BlockEntity implements EndingDevice {
    /** 게임 시간 1200틱 = 실제 1분 */
    protected static final long TICKS_PER_MINUTE = 1200L;

    private ItemStack crystal = ItemStack.EMPTY;
    private ItemStack material = ItemStack.EMPTY;
    private ItemStack result = ItemStack.EMPTY;
    /** 한 번 측정을 마쳤는지. 부수면 사라진다. */
    private boolean calibrated;
    /** 쌓인 측정 시간(틱). */
    protected long tracked;
    /** 지난 검사 때의 dayTime. -1 = 없음 (다음 검사가 기준만 잡는다). */
    private long lastTime = -1;

    protected CoordinateDeviceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** 장치별 재료 (태양 관측기: 감광판, 중력 측정기: 기준 추). */
    protected abstract Item materialItem();

    /** 만드는 좌표 아이템. */
    protected abstract Item resultItem();

    /** 번역 키 앞부분, 예: "block.solarapocalypseplus.sun_observer." */
    protected abstract String key();

    /** 검사 간격(틱). */
    protected abstract int interval();

    /** 측정에 필요한 시간(틱). */
    protected abstract long required();

    /** 지금 측정할 수 없는 이유. 측정할 수 있으면 null. */
    @Nullable
    protected abstract Component problem();

    /** from부터 to까지(from < to) 쌓을 시간. */
    protected abstract long gained(long from, long to);

    /** 지금 측정이 방해받고 있으면 true: 쌓인 시간이 0이 된다. */
    protected abstract boolean disturbed(long time);

    /** 재료가 다 들어가 측정 중일 때의 상태 문구. */
    protected abstract Component progressText(long time, int percent);

    @Override
    public void tickServer() {
        if (level.getGameTime() % interval() == 0) {
            check();
        }
    }

    private boolean ready() {
        return !crystal.isEmpty() && !material.isEmpty() && result.isEmpty();
    }

    /** 측정을 처음부터: 쌓인 시간을 지우고 다음 검사가 기준을 잡게 한다. */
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
        if (problem() != null) {
            return;
        }
        long time = level.getDayTime();
        if (lastTime >= 0 && time > lastTime) {
            tracked += gained(lastTime, time);
        }
        lastTime = time;
        if (disturbed(time)) {
            tracked = 0;
        }
        setChanged();
        if (tracked >= required()) {
            calibrated = true;
            produce();
        }
    }

    private void produce() {
        crystal = ItemStack.EMPTY;
        material = ItemStack.EMPTY;
        result = new ItemStack(resultItem());
        tracked = 0;
        lastTime = -1;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.0f);
    }

    @Override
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
        if (held.is(materialItem())) {
            if (material.isEmpty() && result.isEmpty()) {
                material = held.split(1);
                inserted(player);
                return InteractionResult.CONSUME;
            }
            status(player);
            return InteractionResult.CONSUME;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (held.isEmpty() && player.isShiftKeyDown() && !result.isEmpty()) {
            give(player, result);
            result = ItemStack.EMPTY;
            setChanged();
            return InteractionResult.CONSUME;
        }
        if (held.isEmpty() && player.isShiftKeyDown() && (!crystal.isEmpty() || !material.isEmpty())) {
            give(player, crystal);
            give(player, material);
            crystal = ItemStack.EMPTY;
            material = ItemStack.EMPTY;
            resetTracking();
            return InteractionResult.CONSUME;
        }
        status(player);
        return InteractionResult.CONSUME;
    }

    private void inserted(Player player) {
        // 넣은 순간부터 측정
        tracked = 0;
        lastTime = level.getDayTime();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (ready() && calibrated) {
            produce();
        }
        status(player);
    }

    private static void give(Player player, ItemStack stack) {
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

    @Override
    @Nullable
    public Component shortStatus() {
        if (!result.isEmpty()) {
            return Component.translatable("solarapocalypseplus.jade.coordinates_ready");
        }
        if (calibrated) {
            return Component.translatable("solarapocalypseplus.jade.calibrated");
        }
        if (crystal.isEmpty() || material.isEmpty()) {
            return null;
        }
        int percent = (int) Math.min(99, tracked * 100 / Math.max(1, required()));
        return Component.translatable("solarapocalypseplus.jade.progress", percent);
    }

    @Override
    public Component statusText() {
        if (!result.isEmpty()) {
            return Component.translatable(key() + "done");
        }
        if (crystal.isEmpty() || material.isEmpty()) {
            Component missing = crystal.isEmpty() && material.isEmpty()
                    ? Component.translatable(key() + "both")
                    : (crystal.isEmpty() ? ModItems.BLANK_COORDINATE_CRYSTAL.get() : materialItem()).getDescription();
            return Component.translatable(calibrated ? key() + "calibrated" : key() + "needs", missing);
        }
        Component problem = problem();
        if (problem != null) {
            return problem;
        }
        int percent = (int) Math.min(99, tracked * 100 / Math.max(1, required()));
        return progressText(level.getDayTime(), percent);
    }

    @Override
    public void dropContents() {
        if (level == null) {
            return;
        }
        double x = worldPosition.getX();
        double y = worldPosition.getY();
        double z = worldPosition.getZ();
        for (ItemStack stack : new ItemStack[] {crystal, material, result}) {
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, x, y, z, stack);
            }
        }
        crystal = ItemStack.EMPTY;
        material = ItemStack.EMPTY;
        result = ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Crystal", crystal.saveOptional(registries));
        tag.put("Material", material.saveOptional(registries));
        tag.put("Result", result.saveOptional(registries));
        tag.putBoolean("Calibrated", calibrated);
        tag.putLong("Tracked", tracked);
        tag.putLong("LastTime", lastTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crystal = ItemStack.parseOptional(registries, tag.getCompound("Crystal"));
        // 22-2 때 저장된 태양 관측기는 감광판이 "Plate"에 있다
        material = ItemStack.parseOptional(registries, tag.getCompound(tag.contains("Material") ? "Material" : "Plate"));
        result = ItemStack.parseOptional(registries, tag.getCompound("Result"));
        calibrated = tag.getBoolean("Calibrated");
        tracked = tag.getLong("Tracked");
        lastTime = tag.contains("LastTime") ? tag.getLong("LastTime") : -1;
    }
}
