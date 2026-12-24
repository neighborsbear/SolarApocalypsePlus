package com.neighborsbear.solarapocalypseplus.platform.mixin.dh;

import com.neighborsbear.solarapocalypseplus.platform.compat.DhSections;
import com.seibel.distanthorizons.common.wrappers.minecraft.AbstractMinecraftSharedWrapper_neoforge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Distant Horizons 가 서버가 바쁘다고 보고 먼 곳 만들기를 멈추는 기준을 늦춘다 (44-3). */
@Mixin(value = AbstractMinecraftSharedWrapper_neoforge.class, remap = false)
public abstract class DhServerHealthMixin {
    @Inject(method = "isServerThreadHealthy()Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void solarapocalypseplus$allowBusyServer(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && DhSections.serverCanKeepUp()) {
            cir.setReturnValue(true);
        }
    }
}
