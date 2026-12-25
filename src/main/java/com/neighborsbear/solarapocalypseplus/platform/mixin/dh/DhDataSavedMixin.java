package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.StagedChunkData;
import com.neighborsbear.solarapocalypseplus.world.gen.PreviewStages;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdaterV2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/** Distant Horizons 가 미리보기 자료를 저장한 직후, 그 자료에 든 실제 청크의 단계를 알린다. */
@Mixin(value = FullDataUpdaterV2.class, remap = false)
public abstract class DhDataSavedMixin {
    /** 맨 끝에서만: 앞쪽의 return 은 월드가 닫혀 저장하지 않은 것이다. */
    @Inject(method = "updateDataSource", at = @At("TAIL"), require = 0)
    private void solarapocalypseplus$saved(FullDataSourceV2 data, CallbackInfo ci) {
        Map<Long, Integer> stages = ((StagedChunkData) data).solarapocalypseplus$getChunkStages();
        if (stages != null) {
            stages.forEach(PreviewStages::saved);
        }
    }
}
