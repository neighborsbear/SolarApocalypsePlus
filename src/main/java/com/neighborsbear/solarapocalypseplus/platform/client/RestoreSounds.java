package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.core.RestoreTimeline;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * 복원 연출 소리 (오버월드와 Ad Astra 하늘 목록의 차원, 연출 시간표를 따라감): 시작음, 점점 높아지는 낮은 웅웅거림, 급격히 줄 때 붕괴음, 파란 태양이 될 때 완료음.
 * 연출 중간에 들어오면 지난 소리는 내지 않는다. 소리 이름은 CLIENT 설정. 클라이언트 전용.
 */
public final class RestoreSounds {
    /** 지난 틱의 연출 경과 비율. -1 = 연출 중이 아니었음 */
    private static float lastT = -1.0f;
    @Nullable
    private static HumSound hum;

    private RestoreSounds() {
    }

    /** 클라이언트 틱 끝에 한 번. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        float t = (SkyEffects.nebulaActive() || SkyEffects.spaceActive()) ? SkyEffects.restoreProgress() : -1.0f;
        if (player == null || t < 0.0f || !SapConfig.CLIENT.restoreSounds.get()) {
            lastT = -1.0f;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        SapConfig.Client config = SapConfig.CLIENT;
        boolean joined = lastT < 0.0f;
        // 처음 받은 틱이 연출 맨 앞(1초 안)이면 시작한 것으로 본다. 그 뒤라면 중간에 들어온 것.
        if (joined && t * config.restoreSeconds.get() < 1.0f) {
            play(config.restoreStartSound.get(), 1.0f, 0.6f);
        }
        if (!joined) {
            if (lastT < RestoreTimeline.SLOW_END && t >= RestoreTimeline.SLOW_END) {
                play(config.restoreCollapseSound.get(), 1.0f, 0.7f);
            }
            if (lastT < RestoreTimeline.FAST_END && t >= RestoreTimeline.FAST_END) {
                play(config.restoreEndSound.get(), 1.0f, 1.0f);
            }
        }
        if (t < RestoreTimeline.FAST_END && (hum == null || !minecraft.getSoundManager().isActive(hum))) {
            SoundEvent event = event(config.restoreHumSound.get());
            if (event != null) {
                hum = new HumSound(event, player.getRandom());
                minecraft.getSoundManager().play(hum);
            }
        }
        lastT = t;
    }

    /** 서버에서 나갈 때. */
    public static void reset() {
        lastT = -1.0f;
        hum = null;
    }

    private static void play(String id, float volume, float pitch) {
        SoundEvent event = event(id);
        if (event == null) {
            return;
        }
        float scaled = volume * SapConfig.CLIENT.restoreSoundVolume.get().floatValue();
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(event.getLocation(), SoundSource.AMBIENT,
                scaled, pitch, SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0, true));
    }

    @Nullable
    private static SoundEvent event(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location == null ? null : SoundEvent.createVariableRangeEvent(location);
    }

    /** 듣는 사람에게 붙은 웅웅거림. 크기와 음높이가 연출 시간표를 따라가고, 연출이 끝나면 멈춘다. */
    private static final class HumSound extends AbstractTickableSoundInstance {
        HumSound(SoundEvent event, RandomSource random) {
            super(event, SoundSource.AMBIENT, random);
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0001f;
            this.pitch = RestoreTimeline.humPitch(0.0f);
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            float t = (SkyEffects.nebulaActive() || SkyEffects.spaceActive()) ? SkyEffects.restoreProgress() : -1.0f;
            if (t < 0.0f || t >= RestoreTimeline.FAST_END || !SapConfig.CLIENT.restoreSounds.get()) {
                stop();
                if (hum == this) {
                    hum = null;
                }
                return;
            }
            volume = Math.max(0.0001f, RestoreTimeline.humVolume(t)
                    * SapConfig.CLIENT.restoreSoundVolume.get().floatValue());
            pitch = RestoreTimeline.humPitch(t);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
