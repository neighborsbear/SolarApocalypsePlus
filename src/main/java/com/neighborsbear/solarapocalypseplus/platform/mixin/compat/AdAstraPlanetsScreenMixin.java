package com.neighborsbear.solarapocalypseplus.platform.mixin.compat;

import com.neighborsbear.solarapocalypseplus.platform.client.LandingWarning;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ad Astra 행성 선택 화면 (37-2): 삼켜진 행성(지표·궤도·우주 정거장)에 착륙하려 하면 착륙 패킷을 보내지 않고
 * 화면도 닫지 않는다. 그대로 보내면 서버가 우주선에서 내리게 한 뒤 차원 이동이 막혀 우주선만 사라진다.
 * Ad Astra 자신의 메서드라 remap 하지 않는다. 클라이언트 전용.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.client.screens.PlanetsScreen", remap = false)
public abstract class AdAstraPlanetsScreenMixin {
    @Inject(method = "land(Lnet/minecraft/resources/ResourceKey;)V", at = @At("HEAD"), cancellable = true)
    private void solarapocalypseplus$land(ResourceKey<Level> dimension, CallbackInfo ci) {
        if (LandingWarning.refuseLanding(dimension)) {
            ci.cancel();
        }
    }

    @Inject(method = "landOnSpaceStation(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/ChunkPos;)V",
            at = @At("HEAD"), cancellable = true)
    private void solarapocalypseplus$landOnStation(ResourceKey<Level> dimension, ChunkPos pos, CallbackInfo ci) {
        if (LandingWarning.refuseLanding(dimension)) {
            ci.cancel();
        }
    }
}
