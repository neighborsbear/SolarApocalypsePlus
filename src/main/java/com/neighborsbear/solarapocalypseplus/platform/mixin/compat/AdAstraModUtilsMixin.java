package com.neighborsbear.solarapocalypseplus.platform.mixin.compat;

import com.neighborsbear.solarapocalypseplus.platform.compat.AdAstraPlanets;
import com.neighborsbear.solarapocalypseplus.world.DimensionLock;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ad Astra 착륙 허용 검사 (37-2, 서버): 삼켜진 행성에는 착륙(행성·우주 정거장)을 허용하지 않는다.
 * 착륙 패킷은 이 검사를 먼저 하므로 우주선에서 내리기 전에 멈춰 우주선이 남는다.
 * Planet 은 컴파일 때 없어서 Object 로 받고(@Coerce) 차원은 리플렉션으로 읽는다.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.adastra.common.utils.ModUtils", remap = false)
public abstract class AdAstraModUtilsMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "canTeleportToPlanet", at = @At("HEAD"), cancellable = true)
    private static void solarapocalypseplus$engulfed(Player player, @Coerce Object planet,
                                                     CallbackInfoReturnable<Boolean> cir) {
        MinecraftServer server = player.getServer();
        ResourceKey<?> dimension = AdAstraPlanets.dimensionOf(planet);
        if (server != null && dimension != null
                && DimensionLock.isEngulfed(server, (ResourceKey<Level>) dimension)) {
            cir.setReturnValue(false);
        }
    }
}
