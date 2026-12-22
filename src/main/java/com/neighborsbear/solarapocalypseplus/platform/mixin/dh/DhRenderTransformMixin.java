package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.DhSections;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.AbstractDhApiRenderDefinition;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.render.ColumnRenderSource;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Distant Horizons 가 저장된 미리보기를 화면용으로 바꾸기 직전에 지금 단계를 입힌다 (44-3). */
@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
public abstract class DhRenderTransformMixin {
    @Inject(method = "transformFullDataToRenderSource", at = @At("HEAD"), require = 0)
    private static void solarapocalypseplus$applyStage(FullDataSourceV2 data, IClientLevelWrapper level,
                                                       AbstractDhApiRenderDefinition definition, EDhDirection direction,
                                                       CallbackInfoReturnable<ColumnRenderSource> cir) {
        DhSections.beforeRender(data, level);
    }
}
