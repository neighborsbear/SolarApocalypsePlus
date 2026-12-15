package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/** 증발 증기: 서버가 보낸 증발 위치마다 흰 김(바닐라 구름 입자)을 위로 띄운다. 바닐라 입자 설정을 따른다. 클라이언트 전용. */
public final class SteamParticles {
    private SteamParticles() {
    }

    public static void spawn(long[] positions) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !SapConfig.CLIENT.steamParticles.get()) {
            return;
        }
        ParticleStatus status = minecraft.options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            return;
        }
        double count = SapConfig.CLIENT.steamPerPuff.get();
        if (status == ParticleStatus.DECREASED) {
            count *= 0.5;
        }
        RandomSource random = level.random;
        for (long packed : positions) {
            int x = BlockPos.getX(packed);
            int y = BlockPos.getY(packed);
            int z = BlockPos.getZ(packed);
            int whole = (int) count;
            if (random.nextDouble() < count - whole) {
                whole++;
            }
            for (int i = 0; i < whole; i++) {
                level.addParticle(ParticleTypes.CLOUD,
                        x + random.nextDouble(), y + 0.5 + random.nextDouble() * 0.5, z + random.nextDouble(),
                        (random.nextDouble() - 0.5) * 0.02, 0.05 + random.nextDouble() * 0.05, (random.nextDouble() - 0.5) * 0.02);
            }
        }
    }
}
