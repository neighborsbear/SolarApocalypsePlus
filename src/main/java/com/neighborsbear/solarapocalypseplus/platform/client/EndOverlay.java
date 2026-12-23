package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.util.Mth;

/**
 * 종말 END 의 죽음 연출: 화면 전체 크기의 큰 불 하나가 잃은 체력만큼 아래에서 차오르고(체력이 가득이면 없음),
 * 죽으면 화면이 하얗게 바뀌었다가 잠시 뒤 걷힌다(리스폰 버튼을 누를 수 있게). 모든 UI 앞에 그린다. 오버월드에서 END 가 진행 중일 때만. 클라이언트 전용.
 */
public final class EndOverlay {
    /** 불 높이가 체력을 따라가는 비율 (틱마다) */
    private static final float FOLLOW = 0.15f;
    /** 잃은 체력에 이 거듭제곱을 해서 불 높이로 쓴다 (1 보다 작으면 체력이 조금만 줄어도 일찍 올라온다) */
    private static final float RISE_CURVE = 0.5f;
    /** 죽은 뒤: 하얗게 바뀌는 틱, 하얗게 유지하는 틱, 다시 걷히는 틱 (걷히면 죽음 화면의 리스폰 버튼이 보인다) */
    private static final int WHITE_IN_TICKS = 30;
    private static final int WHITE_HOLD_TICKS = 40;
    private static final int WHITE_OUT_TICKS = 30;
    /** UI 앞에 그리기 위한 깊이 (툴팁 400 보다 앞) */
    private static final float FRONT_Z = 1000.0f;
    /** 불 그림 높이 = 화면 높이 × 이 값 */
    private static final float FIRE_SCALE = 1.6f;
    /** 다 올라왔을 때 불 그림 위쪽이 화면 위로 나가 있는 비율 (그림 위쪽은 불꽃이 듬성듬성하다) */
    private static final float FIRE_TOP_OUTSIDE = 0.35f;
    /** 불 그림의 이 비율 아래부터 바탕색을 깐다 */
    private static final float BASE_FROM = 0.55f;
    private static final float BASE_ALPHA = 0.95f;
    private static final int BASE_COLOR = 0xC83C0A;
    private static final float REDUCED = 0.2f; // '번개 번쩍임 숨기기' 사용 시

    private static float fire = 0.0f;
    private static float lastFire = 0.0f;
    private static float white = 0.0f;
    private static float lastWhite = 0.0f;
    /** 죽은 뒤 지난 틱. 살아 있으면 -1 */
    private static int deadTicks = -1;

    private EndOverlay() {
    }

    public static void tick() {
        lastFire = fire;
        lastWhite = white;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !SkyEffects.endActive() || !SapConfig.CLIENT.endEffectEnabled.get()
                || player.isCreative() || player.isSpectator()) {
            reset();
            return;
        }
        if (player.isDeadOrDying()) {
            deadTicks++;
            if (deadTicks < WHITE_IN_TICKS) {
                fire += (1.0f - fire) * FOLLOW;
                white = (float) deadTicks / WHITE_IN_TICKS;
            } else if (deadTicks < WHITE_IN_TICKS + WHITE_HOLD_TICKS) {
                // 하얀 동안 불은 치운다: 하얀 빛이 걷히면 죽음 화면만 남는다
                fire = lastFire = 0.0f;
                white = 1.0f;
            } else {
                white = Math.max(0.0f, 1.0f - (float) (deadTicks - WHITE_IN_TICKS - WHITE_HOLD_TICKS) / WHITE_OUT_TICKS);
            }
            return;
        }
        deadTicks = -1;
        white = 0.0f;
        float max = player.getMaxHealth();
        float lost = max <= 0 ? 0.0f : Mth.clamp(1.0f - player.getHealth() / max, 0.0f, 1.0f);
        float target = (float) Math.pow(lost, RISE_CURVE);
        fire += (target - fire) * FOLLOW;
    }

    public static void reset() {
        fire = lastFire = 0.0f;
        white = lastWhite = 0.0f;
        deadTicks = -1;
    }

    /** HUD: 화면(Screen)이 열려 있지 않을 때. 열려 있으면 ScreenEvent.Render.Post 에서 화면 위에 그린다. */
    public static final LayeredDraw.Layer OVERLAY = (graphics, deltaTracker) -> {
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(true);
        if (Minecraft.getInstance().screen == null) {
            render(graphics, partialTick, graphics.guiWidth(), graphics.guiHeight());
        }
    };

    /** 모든 UI(HUD·죽음 화면·인벤토리 등) 앞에 그린다. */
    public static void render(GuiGraphics graphics, float partialTick, int width, int height) {
        float f = Mth.lerp(partialTick, lastFire, fire);
        float w = Mth.lerp(partialTick, lastWhite, white);
        if (f < 0.005f && w <= 0.0f) {
            return;
        }
        float scale = Minecraft.getInstance().options.hideLightningFlash().get() ? REDUCED : 1.0f;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0f, 0.0f, FRONT_Z);

        // 큰 불 하나: 화면보다 크게 늘린 불 그림을 아래(화면 밖)에서 f 만큼 올린다.
        // 불 그림은 아래쪽이 빽빽하므로 다 올라와도 그림 위쪽 일부는 화면 밖에 남는다.
        int fireHeight = Math.round(height * FIRE_SCALE);
        // f = 0: 그림 위끝이 화면 아래끝, f = 1: 그림 위쪽 FIRE_TOP_OUTSIDE 만큼이 화면 위로 나가 있음
        int top = Math.round(height - f * (height + fireHeight * FIRE_TOP_OUTSIDE));
        if (f > 0.005f) {
            // 불 아래쪽 바탕: 불 그림 틈을 메워 화면을 가린다
            int baseTop = top + Math.round(fireHeight * BASE_FROM);
            if (baseTop < height) {
                int a = (int) (BASE_ALPHA * scale * 255.0f);
                graphics.fillGradient(0, baseTop, width, height, (a / 4 << 24) | BASE_COLOR, (a << 24) | BASE_COLOR);
            }
            TextureAtlasSprite sprite = ModelBakery.FIRE_0.sprite();
            RenderSystem.enableBlend();
            graphics.setColor(1.0f, 1.0f, 1.0f, scale);
            graphics.blit(0, top, 0, width, fireHeight, sprite);
            graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.disableBlend();
        }

        // 죽으면 하얗게
        int a = (int) (Mth.clamp(w * SapConfig.CLIENT.endWhiteOpacity.get().floatValue() * scale, 0.0f, 1.0f) * 255.0f);
        if (a > 0) {
            graphics.fill(0, 0, width, height, (a << 24) | 0xFFFFFF);
        }
        graphics.pose().popPose();
    }
}
