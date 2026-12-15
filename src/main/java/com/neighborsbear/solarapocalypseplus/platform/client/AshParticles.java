package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * 공중의 재 입자: 단계별 개수만큼 플레이어 주변의 하늘이 보이는 공기 칸에 바닐라 재 입자를 띄운다.
 * 오버월드·복원 전에만. 바닐라 입자 설정(감소 = 절반, 최소 = 없음)을 따른다. 클라이언트 전용.
 */
public final class AshParticles {
    /** 플레이어 기준 아래·위 범위 (블록) */
    private static final int BELOW = 4;
    private static final int ABOVE = 12;

    private AshParticles() {
    }

    /** 클라이언트 틱 끝에 한 번. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        Stage stage = SkyEffects.stage();
        if (level == null || player == null || stage == null || SkyEffects.restored() || minecraft.isPaused()
                || level.dimension() != Level.OVERWORLD || !SapConfig.CLIENT.ashParticles.get()) {
            return;
        }
        ParticleStatus status = minecraft.options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            return;
        }
        double count = SapConfig.CLIENT.ashPerTick[stage.ordinal()].get();
        if (status == ParticleStatus.DECREASED) {
            count *= 0.5;
        }
        RandomSource random = level.random;
        int whole = (int) count;
        if (random.nextDouble() < count - whole) {
            whole++;
        }
        int radius = SapConfig.CLIENT.ashRadius.get();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < whole; i++) {
            double x = player.getX() + (random.nextDouble() * 2 - 1) * radius;
            double y = player.getY() - BELOW + random.nextDouble() * (BELOW + ABOVE);
            double z = player.getZ() + (random.nextDouble() * 2 - 1) * radius;
            pos.set(x, y, z);
            if (level.getBlockState(pos).isAir() && level.canSeeSky(pos)) {
                level.addParticle(ParticleTypes.ASH, x, y, z, 0.0, 0.0, 0.0);
            }
        }
    }
}
