package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * 우산을 든 팔 (41-2): 걸을 때 바닐라보다 약하게 흔들린다 (CLIENT 설정 umbrellaArmSwing).
 * 팔을 든 각도는 바닐라가 아이템을 들 때와 같다. 때리기·웅크리기·숨쉬기 움직임은 이 뒤에 바닐라가 더한다. 클라이언트 전용.
 */
public final class UmbrellaArmPose implements IClientItemExtensions {
    public static final UmbrellaArmPose INSTANCE = new UmbrellaArmPose();
    /** 아이템을 든 팔을 앞으로 드는 각도 (바닐라 HumanoidModel 의 ITEM 자세와 같음) */
    private static final float ITEM_ANGLE = (float) Math.PI / 10.0f;

    /** 새 팔 자세. META-INF/enumextensions.json 이 이 값을 읽어 ArmPose 에 더한다 (NeoForge 의 enum 확장 방식). */
    public static final EnumProxy<HumanoidModel.ArmPose> POSE = new EnumProxy<>(HumanoidModel.ArmPose.class,
            false, (IArmPoseTransformer) UmbrellaArmPose::apply);

    private UmbrellaArmPose() {
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return POSE.getValue();
    }

    /** 부를 때 팔의 xRot 은 맨손으로 걷는 흔들림이다. */
    private static void apply(HumanoidModel<?> model, LivingEntity entity, HumanoidArm side) {
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        arm.xRot = arm.xRot * SapConfig.CLIENT.umbrellaArmSwing.get().floatValue() - ITEM_ANGLE;
        arm.yRot = 0.0f;
    }
}
