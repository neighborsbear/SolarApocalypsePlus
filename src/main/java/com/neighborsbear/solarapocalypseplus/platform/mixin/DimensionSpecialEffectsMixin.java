package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 노을 색: 단계가 오를수록 붉게. 클라이언트 전용.
 * 반환 배열은 매 호출마다 바닐라가 다시 채우므로, 반환 직전에 색만 바꿔도 쌓이지 않는다.
 */
@Mixin(DimensionSpecialEffects.class)
public abstract class DimensionSpecialEffectsMixin {

    @Inject(method = "getSunriseColor", at = @At("RETURN"))
    private void solarapocalypseplus$tintSunset(float timeOfDay, float partialTick, CallbackInfoReturnable<float[]> cir) {
        float[] color = cir.getReturnValue();
        if (color == null) {
            return;
        }
        float amount = SkyEffects.redness();
        if (amount > 0.0f) {
            SkyEffects.tintSunset(color, amount);
        }
    }
}
