package com.neighborsbear.solarapocalypseplus.platform.client.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.client.BeltDrinkClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Curios 허리띠 칸의 수통: 허리 오른쪽 옆에 작게 매단다 (지금 아이템 그림, 디자인은 나중에). */
public final class CanteenCurioRenderer implements ICurioRenderer {
    private static final float SCALE = 0.4f;
    /** 두께(아이템 앞뒤 방향) 배율 */
    private static final float THICKNESS = 1.5f;

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slotContext, PoseStack poseStack, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!SapConfig.curiosEnabled() || !(parent.getModel() instanceof HumanoidModel<?> humanoid)) {
            return;
        }
        LivingEntity entity = slotContext.entity();
        // 마시는 동안에는 손에 보이므로 허리에서 숨긴다
        if (ItemStack.isSameItemSameComponents(stack, BeltDrinkClient.drinking(entity))) {
            return;
        }
        poseStack.pushPose();
        humanoid.body.translateAndRotate(poseStack);
        // 모델 좌표: 몸통 윗면이 0, 아래로 + (1픽셀 = 1/16), 오른쪽이 -x. 허리 오른쪽 옆에서 2픽셀 더 아래
        poseStack.translate(-0.3f, 0.62f + 2.0f / 16.0f, 0.0f);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
        poseStack.scale(SCALE, SCALE, SCALE * THICKNESS);
        Minecraft.getInstance().getItemRenderer().renderStatic(entity, stack, ItemDisplayContext.FIXED, false,
                poseStack, buffers, entity.level(), light, OverlayTexture.NO_OVERLAY, entity.getId());
        poseStack.popPose();
    }
}
