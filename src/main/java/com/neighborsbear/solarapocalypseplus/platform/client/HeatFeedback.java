package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * 열기 피드백 (나 자신에게만): 열사병(더위 Ⅳ)이면 1초마다 심장 소리 (비네트 맥동과 같은 박자),
 * 더위 Ⅱ 이상이면 3인칭에서 머리 주변에 땀(떨어지는 물방울). 창작·관전·물속에서는 없음. 클라이언트 전용.
 */
public final class HeatFeedback {
    /** 더위 Ⅱ·Ⅲ·Ⅳ 의 amplifier */
    private static final int AMP_II = 1;
    private static final int AMP_IV = 3;
    /** 심장 소리 간격 (틱). HeatVignette 맥동 주기와 같다. */
    private static final int BEAT_TICKS = 20;
    /** 더위 Ⅱ·Ⅲ·Ⅳ 의 틱당 땀 입자 수 */
    private static final double[] SWEAT_PER_TICK = {0.1, 0.3, 0.6};

    private HeatFeedback() {
    }

    /** 클라이언트 틱 끝에 한 번. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.isPaused() || player.isCreative() || player.isSpectator()
                || player.isInWater() || !player.isAlive()) {
            return;
        }
        int amp = HeatHud.amplifier();
        if (amp < AMP_II) {
            return;
        }
        SapConfig.Client config = SapConfig.CLIENT;
        if (amp >= AMP_IV && config.heartbeat.get() && minecraft.gui.getGuiTicks() % BEAT_TICKS == 0) {
            level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.PLAYERS, config.heartbeatVolume.get().floatValue(), 1.0f, false);
        }
        if (!config.sweat.get() || minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        ParticleStatus status = minecraft.options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            return;
        }
        double count = SWEAT_PER_TICK[Math.min(amp, AMP_IV) - AMP_II];
        if (status == ParticleStatus.DECREASED) {
            count *= 0.5;
        }
        RandomSource random = level.random;
        if (random.nextDouble() < count) {
            double x = player.getX() + (random.nextDouble() - 0.5) * 0.6;
            double y = player.getEyeY() + (random.nextDouble() - 0.3) * 0.4;
            double z = player.getZ() + (random.nextDouble() - 0.5) * 0.6;
            level.addParticle(ParticleTypes.FALLING_WATER, x, y, z, 0.0, 0.0, 0.0);
        }
    }
}
