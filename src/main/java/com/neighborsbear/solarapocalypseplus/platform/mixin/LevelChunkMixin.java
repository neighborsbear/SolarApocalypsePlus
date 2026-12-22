package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.neighborsbear.solarapocalypseplus.world.gen.ChunkStages;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 생성이 끝난 청크가 완성된 청크로 바뀔 때 단계 기록을 옮긴다 (44-2). */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {

    @Inject(method = "<init>(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ProtoChunk;"
            + "Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;)V", at = @At("RETURN"))
    private void solarapocalypseplus$copyStage(ServerLevel level, ProtoChunk proto,
                                               LevelChunk.PostLoadProcessor postLoad, CallbackInfo ci) {
        ChunkStages.set((LevelChunk) (Object) this, ChunkStages.get(proto));
    }
}
