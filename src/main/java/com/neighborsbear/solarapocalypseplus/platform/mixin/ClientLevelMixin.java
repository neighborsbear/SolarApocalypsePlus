package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.neighborsbear.solarapocalypseplus.platform.client.SkyEffects;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 하늘색: 단계가 오를수록 붉게. 밝기는 바닐라 그대로라 밤과 비 오는 하늘은 어둡다. 클라이언트 전용. */
@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {

    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void solarapocalypseplus$tintSky(Vec3 position, float partialTick, CallbackInfoReturnable<Vec3> cir) {
        float amount = SkyEffects.redness();
        if (amount <= 0.0f) {
            return;
        }
        Vec3 color = cir.getReturnValue();
        float[] tinted = SkyEffects.tintKeepBrightness((float) color.x, (float) color.y, (float) color.z,
                SkyEffects.skyTint(), amount);
        cir.setReturnValue(new Vec3(tinted[0], tinted[1], tinted[2]));
    }
}
