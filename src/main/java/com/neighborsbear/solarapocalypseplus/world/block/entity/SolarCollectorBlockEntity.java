package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * 태양 집열기 (22-4). 태양 전지를 하나 넣으면 낮 동안 충전한다.
 * 빈손 오른쪽 클릭은 상태를 보여 주고, 웅크리고 빈손 오른쪽 클릭은 전지를 꺼낸다 (가득 찼든 아니든).
 * <p>
 * 검사(checkInterval틱마다)마다 지난 검사부터 지금까지 중 낮에 든 시간(태양 관측기와 같은 낮 범위)에
 * 지금 단계의 배율(chargeRate)을 곱해 쌓고, chargeTime만큼이면 가득 찬다. 기본 배율은 4단계가 1이라
 * 4단계에서 낮 하루(12000틱)면 가득 찬다 (사용자 결정). 침대·/time으로 건너뛴 낮 시간도 쌓인다.
 * 검사 때 위가 하늘에 드러나 있지 않거나 비가 오면(태양 관측기의 rainObscures) 그 구간은 충전하지 않을 뿐,
 * 쌓인 충전량은 지우지 않는다 (사용자 결정). 충전량은 전지 아이템에 저장되므로 꺼내도 남는다.
 */
public class SolarCollectorBlockEntity extends BlockEntity implements EndingDevice {
    private static final String KEY = "block.solarapocalypseplus.solar_collector.";
    private static final long DAY = 24000L;
    private static final long TICKS_PER_MINUTE = 1200L;

    private static volatile long chargeTime = 12000L;
    private static volatile double[] chargeRates = {1 / 3.0, 1 / 3.0, 0.5, 2 / 3.0, 1.0, 4 / 3.0, 5 / 3.0};
    private static volatile int checkInterval = 20;

    private ItemStack cell = ItemStack.EMPTY;
    /** 지난 검사 때의 dayTime. -1 = 없음 (다음 검사가 기준만 잡는다). */
    private long lastTime = -1;

    public SolarCollectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_COLLECTOR.get(), pos, state);
    }

    public static void configure(long time, double[] rates, int interval) {
        chargeTime = time;
        chargeRates = rates.clone();
        checkInterval = interval;
    }

    private boolean hasSun() {
        return level != null && level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime();
    }

    private boolean obscured() {
        return !level.canSeeSky(worldPosition.above()) || (SunObserverBlockEntity.rainObscures() && level.isRaining());
    }

    private double rate() {
        Stage stage = Apocalypse.current(level.getServer()).stage();
        return chargeRates[stage.ordinal()];
    }

    @Override
    public void tickServer() {
        if (level.getGameTime() % checkInterval == 0) {
            check();
        }
    }

    private void check() {
        if (cell.isEmpty() || SolarCellItem.isFull(cell)) {
            lastTime = -1;
            return;
        }
        if (!hasSun()) {
            return;
        }
        long time = level.getDayTime();
        if (lastTime >= 0 && time > lastTime && !obscured()) {
            long daylight = SunObserverBlockEntity.daylightUntil(time) - SunObserverBlockEntity.daylightUntil(lastTime);
            if (daylight > 0) {
                SolarCellItem.setCharge(cell, SolarCellItem.charge(cell) + daylight * rate() / Math.max(1, chargeTime));
                if (SolarCellItem.isFull(cell)) {
                    level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0f, 1.2f);
                }
            }
        }
        lastTime = time;
        setChanged();
    }

    @Override
    public InteractionResult use(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.SOLAR_CELL.get()) && cell.isEmpty()) {
            cell = held.split(1);
            lastTime = level.getDayTime();
            setChanged();
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0f, 1.0f);
            status(player);
            return InteractionResult.CONSUME;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        // 웅크리고 빈손이면 꺼내고, 그냥 빈손이면 상태만
        if (held.isEmpty() && !cell.isEmpty() && player.isShiftKeyDown()) {
            if (!player.getInventory().add(cell)) {
                player.drop(cell, false);
            }
            cell = ItemStack.EMPTY;
            lastTime = -1;
            setChanged();
            return InteractionResult.CONSUME;
        }
        status(player);
        return InteractionResult.CONSUME;
    }

    private void status(Player player) {
        player.displayClientMessage(statusText(), true);
    }

    @Override
    @Nullable
    public Component shortStatus() {
        if (cell.isEmpty()) {
            return null;
        }
        if (SolarCellItem.isFull(cell)) {
            return Component.translatable("solarapocalypseplus.jade.full");
        }
        return Component.translatable("solarapocalypseplus.jade.charge", (int) Math.floor(SolarCellItem.charge(cell) * 100));
    }

    @Override
    public Component statusText() {
        if (cell.isEmpty()) {
            return Component.translatable(KEY + "empty");
        }
        int percent = (int) Math.floor(SolarCellItem.charge(cell) * 100);
        if (SolarCellItem.isFull(cell)) {
            return Component.translatable(KEY + "full");
        }
        if (!hasSun()) {
            return Component.translatable(KEY + "no_sun");
        }
        long time = level.getDayTime();
        if (!SunObserverBlockEntity.isDay(time)) {
            long untilSunrise = Math.floorMod(SunObserverBlockEntity.trackStart() - Math.floorMod(time, DAY), DAY);
            long minutes = Math.max(1, (untilSunrise + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE);
            return Component.translatable(KEY + "night", percent, minutes);
        }
        if (obscured()) {
            return Component.translatable(KEY + "obscured", percent);
        }
        return Component.translatable(KEY + "charging", percent, String.format("%.2f", rate()));
    }

    @Override
    public void dropContents() {
        if (level != null && !cell.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), cell);
        }
        cell = ItemStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Cell", cell.saveOptional(registries));
        tag.putLong("LastTime", lastTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cell = ItemStack.parseOptional(registries, tag.getCompound("Cell"));
        lastTime = tag.contains("LastTime") ? tag.getLong("LastTime") : -1;
    }
}
