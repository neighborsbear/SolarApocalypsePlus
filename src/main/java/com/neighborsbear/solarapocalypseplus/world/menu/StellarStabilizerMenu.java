package com.neighborsbear.solarapocalypseplus.world.menu;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModMenus;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * 항성 안정화 장치 GUI (22-5). 칸: 0 태양 좌표, 1 지구 좌표, 2~ 가득 찬 태양 전지(cellCount칸, 최대 9).
 * 진행 값은 ContainerData로 보낸다: 0 충전 천분율, 1 상태(STATE_*), 2 남은 분.
 */
public class StellarStabilizerMenu extends AbstractContainerMenu {
    public static final int MAX_CELLS = 9;
    public static final int DATA_COUNT = 3;
    public static final int STATE_NEEDS = 0;
    public static final int STATE_WRONG_DIMENSION = 1;
    public static final int STATE_BLOCKED = 2;
    public static final int STATE_CHARGING = 3;
    public static final int STATE_RESTORED = 4;

    /** 화면 크기와 칸 위치 (Screen도 같은 값을 쓴다). */
    public static final int WIDTH = 176;
    public static final int HEIGHT = 186;
    public static final int COORD_Y = 20;
    public static final int SUN_X = 53;
    public static final int EARTH_X = 107;
    public static final int CELL_Y = 46;
    public static final int INVENTORY_Y = 104;

    private final Container container;
    private final ContainerData data;
    private final int cellCount;

    /** 클라이언트: 서버가 보낸 전지 칸 수로 빈 칸을 만든다. */
    public StellarStabilizerMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new SimpleContainer(2 + MAX_CELLS), new SimpleContainerData(DATA_COUNT),
                buffer.readVarInt());
    }

    /** 서버: 장치의 칸과 진행 값을 그대로 쓴다. */
    public StellarStabilizerMenu(int id, Inventory inventory, Container container, ContainerData data, int cellCount) {
        super(ModMenus.STELLAR_STABILIZER.get(), id);
        this.container = container;
        this.data = data;
        this.cellCount = Math.max(0, Math.min(MAX_CELLS, cellCount));
        container.startOpen(inventory.player);

        addSlot(new FilteredSlot(container, 0, SUN_X, COORD_Y, stack -> stack.is(ModTags.STABILIZER_SUN_COORDINATES)));
        addSlot(new FilteredSlot(container, 1, EARTH_X, COORD_Y, stack -> stack.is(ModItems.EARTH_COORDINATES.get())));
        for (int i = 0; i < this.cellCount; i++) {
            addSlot(new FilteredSlot(container, 2 + i, cellX(i, this.cellCount), CELL_Y,
                    stack -> stack.is(ModItems.SOLAR_CELL.get()) && SolarCellItem.isFull(stack)));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    /** 전지 칸 i의 x (가운데 정렬). */
    public static int cellX(int i, int count) {
        return 8 + (MAX_CELLS - count) * 9 + i * 18;
    }

    public int cellCount() {
        return cellCount;
    }

    public int progressPermille() {
        return data.get(0);
    }

    public int state() {
        return data.get(1);
    }

    public int minutesLeft() {
        return data.get(2);
    }

    private int machineSlots() {
        return 2 + cellCount;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int machine = machineSlots();
        if (index < machine) {
            if (!moveItemStackTo(stack, machine, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, machine, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    /** 맞는 아이템 하나만 들어가는 칸. */
    private static final class FilteredSlot extends Slot {
        private final Predicate<ItemStack> filter;

        FilteredSlot(Container container, int index, int x, int y, Predicate<ItemStack> filter) {
            super(container, index, x, y);
            this.filter = filter;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return filter.test(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
