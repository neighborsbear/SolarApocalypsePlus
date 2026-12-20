package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * 우산을 든 팔 (41-2): 걸을 때 바닐라보다 약하게 흔들린다 (CLIENT 설정 umbrellaArmSwing).
 * 팔을 든 각도는 바닐라가 아이템을 들 때와 같다. 때리기·웅크리기·숨쉬기 움직임은 이 뒤에 바닐라가 더한다. 클라이언트 전용.
 */
public final class UmbrellaArmPose implements IClientItemExtensions {
    public static final UmbrellaArmPose INSTANCE = new UmbrellaArmPose();
    /** 아이템을 든 팔을 앞으로 드는 각도 (바닐라 HumanoidModel 의 ITEM 자세와 같음) */
    private static final float ITEM_ANGLE = (float) Math.PI / 10.0f;

    /** init 전에는 null = 바닐라 자세 */
    private static HumanoidModel.ArmPose pose;

    private UmbrellaArmPose() {
    }

    /**
     * 클라이언트 준비 때 한 번. 자세(enum)는 사람 모델을 처음 그리기 전에 늘려야 한다:
     * 바닐라의 switch 표가 그때의 enum 개수로 만들어져, 나중에 늘리면 배열 범위를 넘는다.
     */
    public static void init() {
        if (pose == null) {
            pose = HumanoidModel.ArmPose.create(SolarApocalypsePlus.MODID + "_UMBRELLA", false, UmbrellaArmPose::apply);
        }
    }

    @Override
    public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        return pose;
    }

    /** 부를 때 팔의 xRot 은 맨손으로 걷는 흔들림이다. */
    private static void apply(HumanoidModel<?> model, LivingEntity entity, HumanoidArm side) {
        ModelPart arm = side == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        arm.xRot = arm.xRot * SapConfig.CLIENT.umbrellaArmSwing.get().floatValue() - ITEM_ANGLE;
        arm.yRot = 0.0f;
    }
}
