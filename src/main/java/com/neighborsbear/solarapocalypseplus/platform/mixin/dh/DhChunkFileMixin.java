package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.DistantHorizonsCompat;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkFileReader_neoforge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** Distant Horizons 가 만들다 만 청크를 파일에서 읽지 않고 새로 만들게 한다: 읽으면 나무·눈이 없는 띠가 보인다. */
@Mixin(value = ChunkFileReader_neoforge.class, remap = false)
public abstract class DhChunkFileMixin {
    /** 파일이 없을 때처럼 null 을 돌려주면 DH 가 처음부터 만든다. */
    @Inject(method = "getChunkNbtDataAsync", at = @At("RETURN"), cancellable = true, require = 0)
    private void solarapocalypseplus$skipUnfinished(ChunkPos pos, CallbackInfoReturnable<CompletableFuture<CompoundTag>> cir) {
        CompletableFuture<CompoundTag> read = cir.getReturnValue();
        if (read != null) {
            cir.setReturnValue(read.thenApply(chunk ->
                    chunk == null || DistantHorizonsCompat.isComplete(chunk) ? chunk : null));
        }
    }
}
