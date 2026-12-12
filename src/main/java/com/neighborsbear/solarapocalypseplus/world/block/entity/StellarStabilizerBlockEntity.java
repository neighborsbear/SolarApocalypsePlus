package com.neighborsbear.solarapocalypseplus.world.block.entity;

import com.neighborsbear.solarapocalypseplus.platform.MenuOpener;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlockEntities;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.ApocalypseData;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * 항성 안정화 장치 (22-5). 전용 GUI의 칸에 태양 좌표·지구 좌표·가득 찬 태양 전지(requiredCells개)를 넣으면 충전을 시작하고,
 * chargeTime만큼 쌓이면 재료를 다 쓰고 복원 상태를 켠다 (Apocalypse.setRestored). 충전 중에도 종말은 진행한다.
 * <p>
 * 오버월드(설정 excludedDimensions)가 아닌 모든 차원에서 작동한다 (사용자 결정: 네더·엔드 포함).
 * 시간은 오버월드의 dayTime 기준이라 침대·/time으로 건너뛴 시간도 쌓인다.
 * 위로 쏘는 레이저 경로(신호기처럼 빛을 완전히 막는 블록이 있는지, 기반암은 통과)가 막히면 그 구간은 충전하지 않을 뿐
 * 쌓인 충전량은 남는다. 칸의 내용이 바뀌거나 부수면 충전은 처음부터.
 * <p>
 * 칸: 0 태양 좌표 (태그 stabilizer/sun_coordinates, 이스터에그로 네더의 별도 됨), 1 지구 좌표, 2~ 태양 전지 (GUI에는 requiredCells칸만 보인다).
 */
public class StellarStabilizerBlockEntity extends BlockEntity implements EndingDevice, MenuProvider {
    private static final String KEY = "block.solarapocalypseplus.stellar_stabilizer.";
    private static final long TICKS_PER_MINUTE = 1200L;
    private static final int SUN = 0;
    private static final int EARTH = 1;
    private static final int FIRST_CELL = 2;
    private static final int SIZE = FIRST_CELL + StellarStabilizerMenu.MAX_CELLS;

    private static volatile Set<String> excludedDimensions = Set.of("minecraft:overworld");
    private static volatile int requiredCells = 4;
    private static volatile long chargeTime = 72000L;
    private static volatile int checkInterval = 20;
    private static volatile boolean needsOpenSky = true;

    private final Slots slots = new Slots();
    /** 쌓인 충전 시간(틱). */
    private long charged;
    /** 지난 검사 때의 오버월드 dayTime. -1 = 없음 (다음 검사가 기준만 잡는다). */
    private long lastTime = -1;
    /** 지난 검사 때 빔 경로가 막혔는지 (GUI 표시용). */
    private boolean blocked;
    /** 불러오는 중에는 칸 변경으로 충전을 지우지 않는다. */
    private boolean loading;

    /** GUI로 보내는 값: 0 충전 천분율, 1 상태, 2 남은 분. */
    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> permille();
                case 1 -> state();
                case 2 -> (int) minutesLeft();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return StellarStabilizerMenu.DATA_COUNT;
        }
    };

    public StellarStabilizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STELLAR_STABILIZER.get(), pos, state);
    }

    public static void configure(Set<String> excluded, int cellsNeeded, long time, int interval, boolean openSky) {
        excludedDimensions = Set.copyOf(excluded);
        requiredCells = Math.max(1, Math.min(StellarStabilizerMenu.MAX_CELLS, cellsNeeded));
        chargeTime = time;
        checkInterval = interval;
        needsOpenSky = openSky;
    }

    private MinecraftServer server() {
        return level.getServer();
    }

    private boolean restored() {
        return level != null && !level.isClientSide && ApocalypseData.get(server()).isRestored();
    }

    private boolean allowedDimension() {
        return !excludedDimensions.contains(level.dimension().location().toString());
    }

    private int cellsInside() {
        int count = 0;
        for (int i = 0; i < requiredCells; i++) {
            ItemStack cell = slots.getItem(FIRST_CELL + i);
            if (cell.is(ModItems.SOLAR_CELL.get()) && SolarCellItem.isFull(cell)) {
                count++;
            }
        }
        return count;
    }

    private boolean hasSun() {
        return slots.getItem(SUN).is(ModTags.STABILIZER_SUN_COORDINATES);
    }

    private boolean hasEarth() {
        return slots.getItem(EARTH).is(ModItems.EARTH_COORDINATES.get());
    }

    private boolean ready() {
        return hasSun() && hasEarth() && cellsInside() >= requiredCells;
    }

    /** 위로 쏘는 레이저 경로가 막혔는지. 신호기처럼 빛을 완전히 막는 블록이 있으면 막힘, 기반암은 통과. */
    private boolean pathBlocked() {
        if (!needsOpenSky) {
            return false;
        }
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, worldPosition.getX(), worldPosition.getZ());
        BlockPos.MutableBlockPos pos = worldPosition.mutable();
        for (int y = worldPosition.getY() + 1; y < top; y++) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (state.getLightBlock(level, pos) >= 15 && !state.is(Blocks.BEDROCK)) {
                return true;
            }
        }
        return false;
    }

    private long now() {
        return server().overworld().getDayTime();
    }

    @Override
    public void tickServer() {
        if (level.getGameTime() % checkInterval == 0) {
            check();
        }
    }

    private void check() {
        if (!ready() || restored() || !allowedDimension()) {
            lastTime = -1;
            return;
        }
        blocked = pathBlocked();
        long time = now();
        if (lastTime >= 0 && time > lastTime && !blocked) {
            charged += time - lastTime;
        }
        lastTime = time;
        setChanged();
        if (charged >= chargeTime) {
            complete();
        }
    }

    private void complete() {
        loading = true;
        slots.clearContent();
        loading = false;
        resetCharge();
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0f, 0.6f);
        Apocalypse.setRestored(server(), true);
    }

    private void resetCharge() {
        charged = 0;
        lastTime = -1;
        blocked = false;
        setChanged();
    }

    /** 오른쪽 클릭: 전용 GUI를 연다. 설정으로 전지 칸이 줄었으면 숨은 칸의 아이템은 먼저 돌려준다. */
    @Override
    public InteractionResult use(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        for (int i = FIRST_CELL + requiredCells; i < SIZE; i++) {
            ItemStack hidden = slots.removeItemNoUpdate(i);
            if (!hidden.isEmpty()) {
                setChanged();
                if (!player.getInventory().add(hidden)) {
                    player.drop(hidden, false);
                }
            }
        }
        MenuOpener.openWithCount(serverPlayer, this, requiredCells);
        return InteractionResult.CONSUME;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.solarapocalypseplus.stellar_stabilizer");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new StellarStabilizerMenu(id, inventory, slots, data, requiredCells);
    }

    private int state() {
        if (restored()) {
            return StellarStabilizerMenu.STATE_RESTORED;
        }
        if (!ready()) {
            return StellarStabilizerMenu.STATE_NEEDS;
        }
        if (!allowedDimension()) {
            return StellarStabilizerMenu.STATE_WRONG_DIMENSION;
        }
        return blocked ? StellarStabilizerMenu.STATE_BLOCKED : StellarStabilizerMenu.STATE_CHARGING;
    }

    private int permille() {
        return (int) Math.min(999, charged * 1000 / Math.max(1, chargeTime));
    }

    private int percent() {
        return permille() / 10;
    }

    private long minutesLeft() {
        long left = Math.max(0, chargeTime - charged);
        return Math.max(1, (left + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE);
    }

    @Override
    public Component statusText() {
        return switch (state()) {
            case StellarStabilizerMenu.STATE_RESTORED -> Component.translatable(KEY + "restored");
            case StellarStabilizerMenu.STATE_WRONG_DIMENSION -> Component.translatable(KEY + "wrong_dimension");
            case StellarStabilizerMenu.STATE_BLOCKED -> Component.translatable(KEY + "blocked", percent());
            case StellarStabilizerMenu.STATE_CHARGING -> Component.translatable(KEY + "charging", percent(), minutesLeft());
            default -> Component.translatable(KEY + "needs");
        };
    }

    @Override
    @Nullable
    public Component shortStatus() {
        if (restored()) {
            return Component.translatable("solarapocalypseplus.jade.restored");
        }
        if (!ready()) {
            return null;
        }
        return Component.translatable("solarapocalypseplus.jade.charge", percent());
    }

    @Override
    public void dropContents() {
        if (level == null) {
            return;
        }
        Containers.dropContents(level, worldPosition, slots);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", slots.createTag());
        tag.putLong("Charged", charged);
        tag.putLong("LastTime", lastTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loading = true;
        slots.clearContent();
        ListTag items = tag.getList("Items", 10);
        for (int i = 0; i < items.size() && i < SIZE; i++) {
            slots.setItem(i, ItemStack.of(items.getCompound(i)));
        }
        loading = false;
        charged = tag.getLong("Charged");
        lastTime = tag.contains("LastTime") ? tag.getLong("LastTime") : -1;
    }

    /** 장치의 칸. 내용이 바뀌면 충전을 처음부터 하고, 장치에서 멀어지면 GUI가 닫힌다. */
    private final class Slots extends SimpleContainer {
        Slots() {
            super(SIZE);
        }

        /** 칸 순서를 지키도록 빈 칸도 그대로 저장한다 (SimpleContainer.createTag는 빈 칸을 건너뛴다). */
        @Override
        public ListTag createTag() {
            ListTag list = new ListTag();
            for (int i = 0; i < getContainerSize(); i++) {
                list.add(getItem(i).save(new CompoundTag()));
            }
            return list;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading) {
                resetCharge();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return Container.stillValidBlockEntity(StellarStabilizerBlockEntity.this, player);
        }
    }
}
