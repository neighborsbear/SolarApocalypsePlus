package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.world.entity.player.Player;

/** 핫바 위 가운데(하트 줄과 배고픔 줄 사이, 그 한 줄 위)에 열기 숫자를 더위 단계 색으로 그린다. 클라이언트 전용. */
public final class HeatHud {
    /** 화면 아래에서 글자 위쪽까지의 거리 (하트 줄 한 줄 위) */
    private static final int FROM_BOTTOM = 48;
    private static final int[] COLORS = {
            0xFFFFFF, // 더위 없음
            0xFFFF55, // Ⅰ
            0xFFAA00, // Ⅱ
            0xFF5555, // Ⅲ
    };
    private static final int STROKE_BRIGHT = 0xFF2020;
    private static final int STROKE_DARK = 0xAA0000;

    private static volatile int heat = -1;
    private static volatile int amplifier = -1;

    private HeatHud() {
    }

    public static void update(int newHeat, int newAmplifier) {
        heat = newHeat;
        amplifier = newAmplifier;
    }

    /** 받은 열기 (0~100). 아직 못 받았으면 -1. */
    public static int heat() {
        return heat;
    }

    /** 받은 더위 상태이상 단계 (0 = Ⅰ). 없으면 -1. */
    public static int amplifier() {
        return amplifier;
    }

    /** 체력·배고픔 같은 생존 HUD를 그리는 상태인가 (바닐라 체력 줄과 같은 조건). */
    static boolean survivalHud() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer()
                && minecraft.getCameraEntity() instanceof Player;
    }

    public static void reset() {
        heat = -1;
        amplifier = -1;
    }

    public static final LayeredDraw.Layer OVERLAY = (graphics, deltaTracker) -> {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        SapConfig.HeatHudMode mode = SapConfig.CLIENT.heatHud.get();
        int value = heat;
        Minecraft minecraft = Minecraft.getInstance();
        if (mode == SapConfig.HeatHudMode.OFF || value < 0 || minecraft.options.hideGui
                || !survivalHud()) {
            return;
        }
        if (mode == SapConfig.HeatHudMode.WHEN_HOT && value <= 0) {
            return;
        }
        int amp = amplifier;
        int color;
        if (amp >= COLORS.length - 1) {
            // Ⅳ (열사병): 0.5초마다 깜빡인다
            color = (minecraft.gui.getGuiTicks() / 10) % 2 == 0 ? STROKE_BRIGHT : STROKE_DARK;
        } else {
            color = COLORS[Math.max(0, amp + 1)];
        }
        Font font = minecraft.font;
        String text = Integer.toString(value);
        int x = width / 2 - font.width(text) / 2 + SapConfig.CLIENT.heatHudOffsetX.get();
        int y = height - FROM_BOTTOM - SapConfig.CLIENT.heatHudOffsetY.get();
        graphics.drawString(font, text, x, y, color, true);
    };
}
