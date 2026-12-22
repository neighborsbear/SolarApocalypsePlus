package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.DhSections;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.WorldChunkUpdateManager;
import com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Distant Horizons 가 후반 단계에도 먼 곳을 만들게 한다 (44-3). */
@Mixin(value = GeneratedFullDataSourceProvider.class, remap = false)
public abstract class DhGeneratedProviderMixin {
    /** 블록이 계속 변하는 동안에도 먼 곳을 만들게 한다. 만들기 대기열 자체의 상한은 그대로다. */
    @Redirect(method = "canQueueRetrievalNow(Z)Z", at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/core/api/internal/chunkUpdating/WorldChunkUpdateManager;getTotalQueuedCount()I"), require = 0)
    private int solarapocalypseplus$ignoreChunkUpdates(WorldChunkUpdateManager manager) {
        return DhSections.ignoreChunkUpdates() ? 0 : manager.getTotalQueuedCount();
    }
}
