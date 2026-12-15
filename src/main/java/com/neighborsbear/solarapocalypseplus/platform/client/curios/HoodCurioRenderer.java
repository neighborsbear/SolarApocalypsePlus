package com.neighborsbear.solarapocalypseplus.platform.client.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Curios 머리 칸의 두건: 바닐라 머리 칸에 쓸 때(CustomHeadLayer)처럼 머리에 그리되 90% 크기로 (투구를 쓰면 가려진다).
 */
public final class HoodCurioRenderer implements ICurioRenderer {
    private static final float SCALE = 0.625f * 0.9f;

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slotContext, PoseStack poseStack, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!SapConfig.curiosEnabled() || !(parent.getModel() instanceof HeadedModel headed)) {
            return;
        }
        LivingEntity entity = slotContext.entity();
        poseStack.pushPose();
        headed.getHead().translateAndRotate(poseStack);
        poseStack.translate(0.0f, -0.25f, 0.0f);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        poseStack.scale(SCALE, -SCALE, -SCALE);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.HEAD, false,
                poseStack, buffers, entity.level(), light, OverlayTexture.NO_OVERLAY, entity.getId());
        poseStack.popPose();
    }
}
