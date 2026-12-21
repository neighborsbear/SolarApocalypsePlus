package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModItems;
import com.neighborsbear.solarapocalypseplus.world.item.SolarCellItem;
import com.neighborsbear.solarapocalypseplus.world.menu.StellarStabilizerMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Random;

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
    /** 바탕이 어두운 우주라 글씨는 밝게. */
    private static final int LABEL_COLOR = 0xD0D0DC;
    /** 별이 놓이는 안쪽 범위 (바닐라 테두리 안). */
    private static final int STAR_MIN_X = 4;
    private static final int STAR_MAX_X = 172;
    private static final int STAR_MIN_Y = 4;
    private static final int STAR_MAX_Y = 182;
    /** 별: x, y, 반짝임 위상, 흐르는 속도(픽셀/초), 반짝임 속도(라디안/초), 십자 별이면 1. 고정 시드라 열 때마다 같은 하늘. */
    private static final float[][] STARS = makeStars(90);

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
        drawStars(graphics);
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

    private static float[][] makeStars(int count) {
        Random random = new Random(0x5A9L);
        float[][] stars = new float[count][];
        for (int i = 0; i < count; i++) {
            float near = random.nextFloat();
            stars[i] = new float[]{
                    STAR_MIN_X + random.nextFloat() * (STAR_MAX_X - STAR_MIN_X),
                    STAR_MIN_Y + random.nextInt(STAR_MAX_Y - STAR_MIN_Y),
                    random.nextFloat() * 6.2832F,
                    0.15F + near * 0.35F,
                    0.8F + random.nextFloat() * 1.6F,
                    random.nextFloat() < 0.12F ? 1.0F : 0.0F,
                    near};
        }
        return stars;
    }

    /**
     * 우주 바탕의 별. 아주 천천히 오른쪽으로 흐르고(가까운 별이 조금 빠름) 저마다 반짝인다.
     * 칸과 충전 막대 위에는 그리지 않는다. 설정 stabilizerStarAnimation 이 false 면 멈춘 그림.
     */
    private void drawStars(GuiGraphics graphics) {
        boolean animate = SapConfig.CLIENT.stabilizerStarAnimation.get();
        float seconds = animate ? (Util.getMillis() % 3_600_000L) / 1000.0F : 0.0F;
        float width = STAR_MAX_X - STAR_MIN_X;
        int count = menu.cellCount();
        for (float[] star : STARS) {
            int sx = (int) (STAR_MIN_X + ((star[0] - STAR_MIN_X + seconds * star[3]) % width));
            int sy = (int) star[1];
            float twinkle = animate ? 0.55F + 0.45F * (float) Math.sin(seconds * star[4] + star[2])
                    : 0.55F + 0.45F * (float) Math.sin(star[2]);
            boolean cross = star[5] > 0.0F;
            int r = cross ? 1 : 0;
            if (blocked(sx - r, sy - r, sx + r, sy + r, count)) {
                continue;
            }
            int bright = Math.round(255 * twinkle * (0.5F + 0.5F * star[6]));
            int center = 0xFF000000 | bright << 16 | bright << 8 | Math.min(255, bright + 25);
            int x = leftPos + sx;
            int y = topPos + sy;
            graphics.fill(x, y, x + 1, y + 1, center);
            if (cross) {
                int arm = (Math.round(170 * twinkle) << 24) | 0xAAB4DC;
                graphics.fill(x - 1, y, x, y + 1, arm);
                graphics.fill(x + 1, y, x + 2, y + 1, arm);
                graphics.fill(x, y - 1, x + 1, y, arm);
                graphics.fill(x, y + 1, x + 1, y + 2, arm);
            }
        }
    }

    /** 이 사각형(GUI 안 좌표, 양 끝 포함)이 칸·막대와 1픽셀 안쪽으로 겹치면 true. */
    private static boolean blocked(int x0, int y0, int x1, int y1, int cellCount) {
        if (hits(x0, y0, x1, y1, StellarStabilizerMenu.SUN_X - 1, StellarStabilizerMenu.COORD_Y - 1, 18, 18)
                || hits(x0, y0, x1, y1, StellarStabilizerMenu.EARTH_X - 1, StellarStabilizerMenu.COORD_Y - 1, 18, 18)
                || hits(x0, y0, x1, y1, BAR_X - 1, BAR_Y - 1, BAR_W + 2, BAR_H + 2)
                // 인벤토리 세 줄과 단축 칸 줄 (텍스처에 그려져 있음)
                || hits(x0, y0, x1, y1, 7, StellarStabilizerMenu.INVENTORY_Y - 1, 162, 54)
                || hits(x0, y0, x1, y1, 7, StellarStabilizerMenu.INVENTORY_Y + 57, 162, 18)) {
            return true;
        }
        for (int i = 0; i < cellCount; i++) {
            if (hits(x0, y0, x1, y1, StellarStabilizerMenu.cellX(i, cellCount) - 1, StellarStabilizerMenu.CELL_Y - 1, 18, 18)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hits(int x0, int y0, int x1, int y1, int rx, int ry, int rw, int rh) {
        return x1 >= rx - 1 && x0 <= rx + rw && y1 >= ry - 1 && y0 <= ry + rh;
    }

    private void drawSlot(GuiGraphics graphics, int slotX, int slotY) {
        graphics.blit(TEXTURE, leftPos + slotX - 1, topPos + slotY - 1, SLOT_U, SLOT_V, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, LABEL_COLOR, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL_COLOR, false);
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
                 StellarStabilizerMenu.STATE_NO_ENERGY -> 0xFF6A5A;
            case StellarStabilizerMenu.STATE_RESTORED -> 0x7FB4FF;
            default -> LABEL_COLOR;
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
