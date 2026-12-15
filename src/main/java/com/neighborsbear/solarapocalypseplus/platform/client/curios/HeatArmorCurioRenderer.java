package com.neighborsbear.solarapocalypseplus.platform.client.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Curios 칸의 내열 장비: 바닐라 갑옷과 같은 텍스처·모양으로, 몸에 조금 더 붙게 그린다
 * (바닐라 갑옷은 투구·흉갑·부츠 1.0, 레깅스 0.5 → 여기는 0.75, 0.35). 그래서 바닐라 칸에 다른 갑옷을 입으면 그 안에 가려진다.
 */
public final class HeatArmorCurioRenderer implements ICurioRenderer {
    private static final float OUTER = 0.75f;
    private static final float INNER = 0.35f;

    private final HumanoidModel<LivingEntity> outer = model(OUTER);
    private final HumanoidModel<LivingEntity> inner = model(INNER);

    private static HumanoidModel<LivingEntity> model(float inflate) {
        return new HumanoidModel<>(LayerDefinition.create(
                HumanoidModel.createMesh(new CubeDeformation(inflate), 0.0f), 64, 32).bakeRoot());
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends LivingEntity, M extends EntityModel<T>> void render(
            ItemStack stack, SlotContext slotContext, PoseStack poseStack, RenderLayerParent<T, M> parent,
            MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount, float partialTicks,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!SapConfig.curiosEnabled() || !(stack.getItem() instanceof ArmorItem armor)
                || !(parent.getModel() instanceof HumanoidModel parentModel)) {
            return;
        }
        EquipmentSlot slot = armor.getEquipmentSlot();
        boolean legs = slot == EquipmentSlot.LEGS;
        HumanoidModel<LivingEntity> model = legs ? inner : outer;
        parentModel.copyPropertiesTo((HumanoidModel) model);
        setVisible(model, slot);
        VertexConsumer consumer = ItemRenderer.getArmorFoilBuffer(buffers,
                RenderType.armorCutoutNoCull(texture(armor, legs)), false, stack.hasFoil());
        model.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** 바닐라 HumanoidArmorLayer 와 같은 부위만 보이게 한다. */
    private static void setVisible(HumanoidModel<LivingEntity> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> {
                model.head.visible = true;
                model.hat.visible = true;
            }
            case CHEST -> {
                model.body.visible = true;
                model.rightArm.visible = true;
                model.leftArm.visible = true;
            }
            case LEGS -> {
                model.body.visible = true;
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            case FEET -> {
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            default -> {
            }
        }
    }

    /** 갑옷 재질 이름 "modid:name" → textures/models/armor/name_layer_1·2.png (바닐라 규칙) */
    private static ResourceLocation texture(ArmorItem armor, boolean legs) {
        ResourceLocation name = new ResourceLocation(armor.getMaterial().getName());
        return new ResourceLocation(name.getNamespace(),
                "textures/models/armor/" + name.getPath() + "_layer_" + (legs ? 2 : 1) + ".png");
    }
}
