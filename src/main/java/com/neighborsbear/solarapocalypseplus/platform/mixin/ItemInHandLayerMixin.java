package com.neighborsbear.solarapocalypseplus.platform.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.solarapocalypseplus.platform.client.BeltDrinkClient;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 허리띠 수통을 마시는 동안 3인칭에서 주로 쓰는 손에 수통을 보여 준다 (42-1). 실제로 든 아이템은 그대로다.
 * render 안에서 지역 변수 12번이 왼팔, 13번이 오른팔의 아이템이다 (1.20.1 기준). 클라이언트 전용.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V";

    @ModifyVariable(method = RENDER, at = @At("STORE"), index = 12)
    private ItemStack solarapocalypseplus$leftItem(ItemStack held, PoseStack poseStack, MultiBufferSource buffers,
                                                   int light, LivingEntity entity) {
        return solarapocalypseplus$shown(held, entity, HumanoidArm.LEFT);
    }

    @ModifyVariable(method = RENDER, at = @At("STORE"), index = 13)
    private ItemStack solarapocalypseplus$rightItem(ItemStack held, PoseStack poseStack, MultiBufferSource buffers,
                                                    int light, LivingEntity entity) {
        return solarapocalypseplus$shown(held, entity, HumanoidArm.RIGHT);
    }

    private static ItemStack solarapocalypseplus$shown(ItemStack held, LivingEntity entity, HumanoidArm arm) {
        if (entity.getMainArm() != arm) {
            return held;
        }
        ItemStack drinking = BeltDrinkClient.drinking(entity);
        return drinking.isEmpty() ? held : drinking;
    }
}
