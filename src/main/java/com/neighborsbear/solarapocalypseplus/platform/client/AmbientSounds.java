package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

/**
 * 환경음 (오버월드와 행성, 복원 전. 행성은 그곳의 단계와 행성별 배율): 하늘이 보이는 곳의 바람(이어지는 소리, 실내로 들어가면 서서히 작아짐)과 타닥 소리,
 * 라스트부터 지하·실내의 낮은 울림. 소리 이름은 CLIENT 설정. 클라이언트 전용.
 */
public final class AmbientSounds {
    /** 바람 크기가 0에서 목표까지 바뀌는 데 걸리는 틱 */
    private static final float FADE_TICKS = 40.0f;
    /** 타닥 소리가 나는 플레이어 주변 거리 (블록) */
    private static final double CRACKLE_RANGE = 8.0;

    @Nullable
    private static WindSound wind;
    /** 이번 틱의 바람 목표 크기 (WindSound가 따라감) */
    private static float windTarget;

    private AmbientSounds() {
    }

    /** 클라이언트 틱 끝에 한 번. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        Stage stage = SkyEffects.localStage();
        boolean active = level != null && player != null && stage != null && !SkyEffects.restored();
        if (!active) {
            windTarget = 0.0f;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        SapConfig.Client config = SapConfig.CLIENT;
        boolean outdoors = level.canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()));
        RandomSource random = level.random;
        int i = stage.ordinal();

        // 바람
        float windVolume = config.wind.get()
                ? (float) Math.min(1.0, config.windVolume[i].get() * config.windRate(level.dimension())) : 0.0f;
        windTarget = outdoors ? windVolume : 0.0f;
        if (windTarget > 0.0f && (wind == null || !minecraft.getSoundManager().isActive(wind))) {
            SoundEvent event = sound(config.windSound.get());
            if (event != null) {
                wind = new WindSound(event, random);
                minecraft.getSoundManager().play(wind);
            }
        }

        // 타닥 소리
        if (outdoors && config.crackle.get()) {
            double perTick = config.cracklePerSecond[i].get() * config.crackleRate(level.dimension()) / 20.0;
            if (random.nextDouble() < perTick) {
                SoundEvent event = sound(config.crackleSound.get());
                if (event != null) {
                    double x = player.getX() + (random.nextDouble() * 2 - 1) * CRACKLE_RANGE;
                    double y = player.getY() + random.nextDouble() * 2;
                    double z = player.getZ() + (random.nextDouble() * 2 - 1) * CRACKLE_RANGE;
                    level.playLocalSound(x, y, z, event, SoundSource.AMBIENT,
                            0.6f + random.nextFloat() * 0.4f, 0.8f + random.nextFloat() * 0.4f, false);
                }
            }
        }

        // 지하 울림
        if (!outdoors && config.rumble.get() && config.rumbleIn(level.dimension()) && i >= config.rumbleStage.get().ordinal()) {
            double perTick = 1.0 / (config.rumbleInterval.get() * 20.0);
            if (random.nextDouble() < perTick) {
                SoundEvent event = sound(config.rumbleSound.get());
                if (event != null) {
                    level.playLocalSound(player.getX(), player.getY() - 8.0, player.getZ(), event, SoundSource.AMBIENT,
                            0.9f, 0.5f + random.nextFloat() * 0.2f, false);
                }
            }
        }
    }

    /** 서버에서 나갈 때. */
    public static void reset() {
        windTarget = 0.0f;
        wind = null;
    }

    @Nullable
    private static SoundEvent sound(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        return location == null ? null : SoundEvent.createVariableRangeEvent(location);
    }

    /** 듣는 사람에게 붙어 이어지는 바람 소리. 크기가 목표를 천천히 따라가고, 0이 되면 멈춘다. */
    private static final class WindSound extends AbstractTickableSoundInstance {
        WindSound(SoundEvent event, RandomSource random) {
            super(event, SoundSource.AMBIENT, random);
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0001f;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            float step = 1.0f / FADE_TICKS;
            float target = windTarget;
            if (volume < target) {
                volume = Math.min(target, volume + step);
            } else if (volume > target) {
                volume = Math.max(target, volume - step);
            }
            if (volume <= 0.0f && target <= 0.0f) {
                stop();
                if (wind == this) {
                    wind = null;
                }
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
