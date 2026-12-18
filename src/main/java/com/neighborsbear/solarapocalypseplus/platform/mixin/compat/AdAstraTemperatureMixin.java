package com.neighborsbear.solarapocalypseplus.platform.mixin.compat;

import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ad Astra 온도 (39-2): 태양이 커지면 달·화성 등이 단계에 따라 더는 춥지 않다 (PlanetClimate).
 * 행성 온도와 위치 온도(온도 조절기 포함) 둘 다 고친다. 원래 더 따뜻하면 그대로.
 * Ad Astra 자신의 메서드라 remap 하지 않는다. Ad Astra 가 있을 때만 적용 (AdAstraMixinPlugin).
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.systems.TemperatureApiImpl", remap = false)
public abstract class AdAstraTemperatureMixin {
    @Inject(method = "getTemperature(Lnet/minecraft/resources/ResourceKey;)S", at = @At("RETURN"), cancellable = true)
    private void solarapocalypseplus$planet(ResourceKey<Level> dimension, CallbackInfoReturnable<Short> cir) {
        short warmed = PlanetClimate.temperature(dimension.location(), cir.getReturnValueS());
        if (warmed != cir.getReturnValueS()) {
            cir.setReturnValue(warmed);
        }
    }

    @Inject(method = "getTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)S",
            at = @At("RETURN"), cancellable = true)
    private void solarapocalypseplus$position(Level level, BlockPos pos, CallbackInfoReturnable<Short> cir) {
        short warmed = PlanetClimate.temperature(level.dimension().location(), cir.getReturnValueS());
        if (warmed != cir.getReturnValueS()) {
            cir.setReturnValue(warmed);
        }
    }
}
