package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.compat.AdAstraPlanets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;

/**
 * Ad Astra 행성 선택 화면 경고 (37-2): 적색거성에 삼켜진 행성을 고르면 화면 위쪽에 빨간 경고를 보여 주고,
 * 착륙 버튼을 눌러도 착륙하지 않는다 (우주선이 그대로 남아 다른 행성을 고를 수 있다). 클라이언트 전용.
 */
public final class LandingWarning {
    private static final int COLOR = 0xFF5040;

    private LandingWarning() {
    }

    /** 이 차원이 지금 삼켜져 착륙할 수 없는가 */
    public static boolean blocked(ResourceKey<?> dimension) {
        return dimension != null && SkyEffects.engulfed(dimension.location());
    }

    /** 착륙 버튼: 막혔으면 거부음만 내고 true (착륙 취소). */
    public static boolean refuseLanding(ResourceKey<?> dimension) {
        if (!blocked(dimension)) {
            return false;
        }
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1.0F));
        return true;
    }

    /** 화면을 그린 뒤: 행성 선택 화면에서 고른 행성이 삼켜졌으면 경고. */
    public static void render(Screen screen, GuiGraphics graphics) {
        ResourceKey<?> dimension = AdAstraPlanets.selectedDimension(screen);
        if (!blocked(dimension)) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        Component title = Component.translatable("solarapocalypseplus.landing.engulfed");
        Component detail = Component.translatable("solarapocalypseplus.landing.engulfed.detail");
        int y = 6;
        graphics.drawCenteredString(font, title, screen.width / 2, y, COLOR);
        graphics.drawCenteredString(font, detail, screen.width / 2, y + font.lineHeight + 2, COLOR);
    }
}
