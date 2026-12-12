package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** 항성 안정화 장치 GUI: 좌표 두 칸, 태양 전지 칸, 충전 막대와 상태 문구. */
public class StellarStabilizerScreen extends AbstractContainerScreen<StellarStabilizerMenu> {
    private static final ResourceLocation TEXTURE = SolarApocalypsePlus.id("textures/gui/stellar_stabilizer.png");
    private static final String KEY = "block.solarapocalypseplus.stellar_stabilizer.";
    /** 텍스처 안 그림 위치: 칸 테두리(18x18), 빈 막대, 찬 막대. */
    private static final int SLOT_U = 176;
    private static final int SLOT_V = 0;
    private static final int BAR_X = 8;
    private static final int BAR_Y = 70;
    private static final int BAR_W = 160;
    private static final int BAR_H = 6;
    private static final int BAR_FILL_V = 186;

    public StellarStabilizerScreen(StellarStabilizerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = StellarStabilizerMenu.WIDTH;
        imageHeight = StellarStabilizerMenu.HEIGHT;
        inventoryLabelY = StellarStabilizerMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, imageWidth, imageHeight);
        drawSlot(graphics, StellarStabilizerMenu.SUN_X, StellarStabilizerMenu.COORD_Y);
        drawSlot(graphics, StellarStabilizerMenu.EARTH_X, StellarStabilizerMenu.COORD_Y);
        int count = menu.cellCount();
        for (int i = 0; i < count; i++) {
            drawSlot(graphics, StellarStabilizerMenu.cellX(i, count), StellarStabilizerMenu.CELL_Y);
        }
        int filled = BAR_W * menu.progressPermille() / 1000;
        if (filled > 0) {
            graphics.blit(TEXTURE, x + BAR_X, y + BAR_Y, 0, BAR_FILL_V, filled, BAR_H);
        }
        drawGhosts(graphics);
    }

    private void drawSlot(GuiGraphics graphics, int slotX, int slotY) {
        graphics.blit(TEXTURE, leftPos + slotX - 1, topPos + slotY - 1, SLOT_U, SLOT_V, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        Component status = statusText();
        if (status != null) {
            graphics.drawString(font, status, (imageWidth - font.width(status)) / 2, BAR_Y + 10, statusColor(), false);
        }
    }

    /** 빈 칸에는 넣을 아이템을 흐리게 보여 준다. */
    private void drawGhosts(GuiGraphics graphics) {
        drawGhost(graphics, 0, StellarStabilizerMenu.SUN_X, StellarStabilizerMenu.COORD_Y,
                new ItemStack(ModItems.SUN_COORDINATES.get()));
        drawGhost(graphics, 1, StellarStabilizerMenu.EARTH_X, StellarStabilizerMenu.COORD_Y,
                new ItemStack(ModItems.EARTH_COORDINATES.get()));
        int count = menu.cellCount();
        ItemStack cell = SolarCellItem.full(ModItems.SOLAR_CELL.get());
        for (int i = 0; i < count; i++) {
            drawGhost(graphics, 2 + i, StellarStabilizerMenu.cellX(i, count), StellarStabilizerMenu.CELL_Y, cell);
        }
    }

    private void drawGhost(GuiGraphics graphics, int slot, int slotX, int slotY, ItemStack stack) {
        if (menu.getSlot(slot).hasItem()) {
            return;
        }
        int x = leftPos + slotX;
        int y = topPos + slotY;
        graphics.renderFakeItem(stack, x, y);
        graphics.fill(RenderType.guiGhostRecipeOverlay(), x, y, x + 16, y + 16, 0x9F8B8B8B);
    }

    /** 작동을 막는 문제와 복원 완료만 글로 보여 준다. 넣을 것과 진행도는 칸과 막대로 충분하다 (사용자 결정). */
    @Nullable
    private Component statusText() {
        return switch (menu.state()) {
            case StellarStabilizerMenu.STATE_RESTORED -> Component.translatable(KEY + "restored");
            case StellarStabilizerMenu.STATE_WRONG_DIMENSION -> Component.translatable(KEY + "wrong_dimension");
            case StellarStabilizerMenu.STATE_BLOCKED -> Component.translatable(KEY + "gui_blocked");
            case StellarStabilizerMenu.STATE_NO_ENERGY -> Component.translatable(KEY + "gui_no_energy");
            default -> null;
        };
    }

    private int statusColor() {
        return switch (menu.state()) {
            case StellarStabilizerMenu.STATE_WRONG_DIMENSION, StellarStabilizerMenu.STATE_BLOCKED,
                 StellarStabilizerMenu.STATE_NO_ENERGY -> 0xA02020;
            case StellarStabilizerMenu.STATE_RESTORED -> 0x2050B0;
            default -> 0x404040;
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
