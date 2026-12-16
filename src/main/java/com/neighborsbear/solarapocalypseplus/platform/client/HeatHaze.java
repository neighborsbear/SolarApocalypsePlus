package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.mixin.PostChainAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * 아지랑이: 더위가 시작 단계 이상이면 화면(월드)이 아래쪽일수록 세게 가로로 일렁인다. 깜빡임은 없다.
 * 이 모드 전용 PostChain 을 RenderLevelStageEvent AFTER_LEVEL 에서 돌린다 (손·GUI 는 일렁이지 않음).
 * 바닐라 GameRenderer.postEffect(관전 시점 효과)와는 따로다. 클라이언트 전용.
 */
public final class HeatHaze {
    private static final ResourceLocation CHAIN = SolarApocalypsePlus.id("shaders/post/heat_haze.json");
    /** 더위 Ⅳ 의 amplifier (HeatModel.STROKE_AMPLIFIER와 같은 값) */
    private static final int STROKE_AMPLIFIER = 3;
    /** 틱당 세기가 목표 쪽으로 다가가는 비율 (약 2초에 걸쳐 바뀜) */
    private static final float EASE = 0.05f;
    /** 셰이더 시간이 되돌아가는 주기 (초). 셰이더의 물결 주기가 모두 이 값을 나눠 떨어지게 해 끊김이 없다. */
    private static final float TIME_PERIOD = 60.0f;

    private static PostChain chain;
    /** 불러오기에 실패하면 자원을 다시 불러올 때까지 시도하지 않는다 */
    private static boolean failed;
    private static int chainWidth = -1;
    private static int chainHeight = -1;
    private static float strength;
    private static float lastStrength;
    private static int ticks;

    private HeatHaze() {
    }

    /** 클라이언트 틱 끝: 세기를 목표 쪽으로 천천히 옮긴다. */
    public static void tick() {
        ticks = (ticks + 1) % (int) (TIME_PERIOD * 20);
        lastStrength = strength;
        strength += (target() - strength) * EASE;
        if (strength < 0.001f) {
            strength = 0.0f;
        }
    }

    /** 지금 더위에 맞는 목표 세기 (0~최대 세기). */
    private static float target() {
        SapConfig.Client config = SapConfig.CLIENT;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!config.heatHaze.get() || !config.heatHazeMotion.get() || player == null
                || player.isCreative() || player.isSpectator()
                || player.level().dimension() != Level.OVERWORLD || SkyEffects.restored()) {
            return 0.0f;
        }
        int amplifier = HeatHud.amplifier();
        int start = config.heatHazeStartLevel.get() - 1;
        if (amplifier < start) {
            return 0.0f;
        }
        float steps = STROKE_AMPLIFIER - start + 1;
        float level = Math.min(amplifier, STROKE_AMPLIFIER) - start + 1;
        return Mth.clamp(level / steps, 0.0f, 1.0f) * config.heatHazeMaxStrength.get().floatValue();
    }

    /** 월드를 다 그린 뒤(AFTER_LEVEL): 세기가 있으면 화면 전체에 아지랑이 셰이더를 돌린다. */
    public static void render(float partialTick) {
        float amount = Mth.lerp(partialTick, lastStrength, strength);
        if (amount <= 0.0f || failed) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        PostChain effect = chain(minecraft, main);
        if (effect == null) {
            return;
        }
        float time = (ticks + partialTick) / 20.0f;
        for (PostPass pass : ((PostChainAccessor) effect).solarapocalypseplus$passes()) {
            pass.getEffect().safeGetUniform("Strength").set(amount);
            pass.getEffect().safeGetUniform("HazeTime").set(time);
        }
        // 바닐라가 후처리 효과를 돌릴 때와 같은 상태로 맞추고, 끝나면 메인 화면으로 되돌린다
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        effect.process(partialTick);
        main.bindWrite(true);
        RenderSystem.enableDepthTest();
    }

    /** 체인을 처음 쓸 때 불러오고, 창 크기가 바뀌면 맞춘다. 실패하면 null. */
    private static PostChain chain(Minecraft minecraft, RenderTarget main) {
        if (chain == null) {
            try {
                chain = new PostChain(minecraft.getTextureManager(), minecraft.getResourceManager(), main, CHAIN);
                chainWidth = -1;
            } catch (Exception e) {
                SolarApocalypsePlus.LOGGER.warn("Failed to load heat haze shader {}", CHAIN, e);
                failed = true;
                return null;
            }
        }
        if (chainWidth != main.width || chainHeight != main.height) {
            chain.resize(main.width, main.height);
            chainWidth = main.width;
            chainHeight = main.height;
        }
        return chain;
    }

    /** 자원을 다시 불러올 때(F3+T, 리소스팩 변경): 체인을 닫고 다음에 다시 만든다. */
    public static void reload() {
        if (chain != null) {
            chain.close();
            chain = null;
        }
        failed = false;
    }

    /** 서버에서 나갈 때 */
    public static void reset() {
        strength = 0.0f;
        lastStrength = 0.0f;
    }
}
