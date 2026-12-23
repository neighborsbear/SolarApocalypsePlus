package com.neighborsbear.solarapocalypseplus.platform.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.platform.SapConfig;
import com.neighborsbear.solarapocalypseplus.platform.network.BeltDrinkKeyPacket;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * 허리띠 수통 마시기의 클라이언트 쪽 (42-1): 키 입력과 모션. 실제 소비는 서버(BeltDrink)가 한다.
 * 1인칭은 바닐라 마시기 모션(ItemInHandRenderer.applyEatTransform)과 같은 계산, 3인칭은 팔을 입 쪽으로 올린다.
 */
public final class BeltDrinkClient {
    public static final KeyMapping KEY = new KeyMapping("key." + SolarApocalypsePlus.MODID + ".belt_drink",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            "key.categories." + SolarApocalypsePlus.MODID);

    /** 3인칭: 팔을 올리고 내리는 시간 (틱) */
    private static final float RAISE_TICKS = 5.0f;
    /** 3인칭: 입 높이까지 올린 팔 각도 (라디안) */
    private static final float ARM_UP = -1.9f;
    /** 3인칭: 팔을 얼굴 가운데로 모으는 각도 (라디안) */
    private static final float ARM_IN = 0.55f;

    /** 엔티티 번호별 마시는 중인 상태. 렌더 스레드에서만 쓴다. */
    private static final Map<Integer, State> DRINKING = new HashMap<>();

    /** 시작이 안 됐을 때(빈 수통, 목마르지 않음) 다시 물어보는 간격 (틱, 바닐라 우클릭과 같음) */
    private static final int RETRY_TICKS = 4;
    /** 이번에 키를 누르는 동안 서버에 마시기를 부탁했는가 */
    private static boolean asked;
    /** 마시기를 부탁할 때의 손 칸 */
    private static int askedSlot;
    /** 취소된 뒤라 키를 뗐다가 다시 눌러야 하는가 */
    private static boolean needRelease;
    private static int retryDelay;

    private static final class State {
        private final ItemStack stack;
        private final int duration;
        private int remaining;

        private State(ItemStack stack, int duration) {
            this.stack = stack;
            this.duration = duration;
            this.remaining = duration;
        }

        /** 바닐라 마시기 계산과 같은 남은 틱 (부드럽게) */
        private float left(float partialTick) {
            return remaining - partialTick + 1.0f;
        }
    }

    private BeltDrinkClient() {
    }

    public static void receive(int entityId, ItemStack stack, int ticks) {
        if (ticks <= 0 || stack.isEmpty()) {
            DRINKING.remove(entityId);
        } else {
            DRINKING.put(entityId, new State(stack, ticks));
        }
    }

    public static void reset() {
        DRINKING.clear();
        asked = false;
        needRelease = false;
        retryDelay = 0;
    }

    /** 우클릭처럼 키를 누르고 있는 동안만 마신다. 다 마셔도 계속 누르고 있으면 이어서 마신다. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) {
            return;
        }
        DRINKING.values().removeIf(state -> --state.remaining <= 0);
        if (!KEY.isDown()) {
            stop(player);
            needRelease = false;
            retryDelay = 0;
            return;
        }
        // 손 칸을 바꾸면 그만두고, 키를 뗐다가 다시 눌러야 한다
        if (asked && player.getInventory().selected != askedSlot) {
            stop(player);
            needRelease = true;
        }
        if (needRelease || DRINKING.containsKey(player.getId()) || player.isUsingItem()) {
            return;
        }
        if (retryDelay > 0) {
            retryDelay--;
            return;
        }
        asked = true;
        askedSlot = player.getInventory().selected;
        retryDelay = RETRY_TICKS;
        PacketDistributor.sendToServer(new BeltDrinkKeyPacket(true));
    }

    /** 공격하거나 아이템을 쓰면 그만 마신다. 키를 뗐다가 다시 눌러야 또 마신다. */
    public static void onInteraction() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && asked) {
            stop(player);
            needRelease = true;
        }
    }

    /** 서버의 답이 아직 오지 않았어도 취소를 보낸다 (서버는 보낸 순서대로 처리한다). */
    private static void stop(LocalPlayer player) {
        if (asked) {
            asked = false;
            DRINKING.remove(player.getId());
            PacketDistributor.sendToServer(new BeltDrinkKeyPacket(false));
        }
    }

    /** 이 엔티티가 마시고 있는 수통. 마시지 않으면 EMPTY. */
    public static ItemStack drinking(LivingEntity entity) {
        State state = DRINKING.get(entity.getId());
        return state == null ? ItemStack.EMPTY : state.stack;
    }

    /** 1인칭: 주로 쓰는 손 자리에 손에 든 아이템 대신 마시는 수통을 그린다. */
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        State state = DRINKING.get(player.getId());
        if (state == null) {
            return;
        }
        event.setCanceled(true);
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        float side = right ? 1.0f : -1.0f;
        float left = state.left(event.getPartialTick());
        float ratio = left / state.duration;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (ratio < 0.8f) {
            pose.translate(0.0f, Mth.abs(Mth.cos(left / 4.0f * Mth.PI) * 0.1f), 0.0f);
        }
        float amount = 1.0f - (float) Math.pow(ratio, 27.0);
        pose.translate(amount * 0.6f * side, amount * -0.5f, 0.0f);
        pose.mulPose(Axis.YP.rotationDegrees(side * amount * 90.0f));
        pose.mulPose(Axis.XP.rotationDegrees(amount * 10.0f));
        pose.mulPose(Axis.ZP.rotationDegrees(side * amount * 30.0f));
        pose.translate(side * 0.56f, -0.52f, -0.72f);
        minecraft.getEntityRenderDispatcher().getItemInHandRenderer().renderItem(player, state.stack,
                right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                !right, pose, event.getMultiBufferSource(), event.getPackedLight());
        pose.popPose();
    }

    /**
     * 3인칭: 바닐라가 자세를 다 정한 뒤, 마시는 팔을 입 쪽으로 올린다 (처음과 끝은 부드럽게).
     * 팔은 보는 방향과 상관없이 몸 기준으로 고정이다.
     * 허리띠 수통은 주로 쓰는 팔, 손에 들고 마시는 수통(태그 belt_drinks)은 그 손의 팔. 바닐라에는 3인칭 마시기 자세가 없다.
     */
    public static void poseArm(HumanoidModel<?> model, LivingEntity entity) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        State state = DRINKING.get(entity.getId());
        float left;
        int duration;
        boolean right = entity.getMainArm() == HumanoidArm.RIGHT;
        if (state != null) {
            left = state.left(partialTick);
            duration = state.duration;
        } else if (entity.isUsingItem() && entity.getUseItem().is(ModTags.BELT_DRINKS)
                && entity.getUseItem().getUseAnimation() == UseAnim.DRINK && SapConfig.CLIENT.canteenDrinkPose.get()) {
            left = entity.getUseItemRemainingTicks() - partialTick + 1.0f;
            duration = entity.getUseItem().getUseDuration(entity);
            if (entity.getUsedItemHand() == InteractionHand.OFF_HAND) {
                right = !right;
            }
        } else {
            return;
        }
        float amount = Mth.clamp(Math.min(left, duration + 1.0f - left) / RAISE_TICKS, 0.0f, 1.0f);
        ModelPart arm = right ? model.rightArm : model.leftArm;
        float sip = Mth.cos(left / 4.0f * Mth.PI) * 0.06f;
        float xRot = ARM_UP + sip;
        float yRot = right ? -ARM_IN : ARM_IN;
        arm.xRot = Mth.lerp(amount, arm.xRot, xRot);
        arm.yRot = Mth.lerp(amount, arm.yRot, yRot);
        arm.zRot = Mth.lerp(amount, arm.zRot, 0.0f);
    }
}
