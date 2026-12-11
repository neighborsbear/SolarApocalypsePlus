package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import com.neighborsbear.solarapocalypseplus.world.entity.FallingMeteor;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** 메테오 블록을 크기만큼 키워 빙글빙글 돌리며 그린다. 스스로 빛나므로 항상 가장 밝게. */
public class FallingMeteorRenderer extends EntityRenderer<FallingMeteor> {
    private final BlockRenderDispatcher blocks;

    public FallingMeteorRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(FallingMeteor meteor, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        float scale = 1.5f + meteor.getSize().ordinal();
        float spin = (meteor.tickCount + partialTick) * 12.0f;
        poseStack.pushPose();
        poseStack.translate(0.0, 0.5, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose(Axis.XP.rotationDegrees(spin * 0.7f));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-0.5, -0.5, -0.5);
        blocks.renderSingleBlock(ModBlocks.METEOR_BLOCK.get().defaultBlockState(), poseStack, buffers,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(meteor, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(FallingMeteor meteor) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
