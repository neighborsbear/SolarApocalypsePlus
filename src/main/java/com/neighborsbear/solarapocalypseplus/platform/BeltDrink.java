package com.neighborsbear.solarapocalypseplus.platform;

import com.neighborsbear.solarapocalypseplus.platform.network.BeltDrinkPacket;
import com.neighborsbear.solarapocalypseplus.platform.network.SapNetwork;
import com.neighborsbear.solarapocalypseplus.world.ExtraSlots;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import com.neighborsbear.solarapocalypseplus.world.item.CanteenItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

/**
 * 허리띠 칸(Curios)의 수통 마시기 (42-1). 서버 쪽 진행: 시작, 취소, 다 마셨을 때 실제 소비.
 * 손에 든 아이템은 바꾸지 않고, 모션은 BeltDrinkPacket 을 받은 클라이언트가 그린다.
 * 마실 수 있는 아이템은 태그 belt_drinks. 서버 스레드에서만 쓴다.
 */
public final class BeltDrink {
    /** 바닐라처럼 시작하고 7틱 뒤부터 4틱마다 마시는 소리 */
    private static final int SOUND_DELAY = 7;
    private static final int SOUND_INTERVAL = 4;

    /** 허리띠 칸 찾기 (Curios 가 있으면 CuriosCompat 이 넣어 준다) */
    private static volatile ExtraSlots beltSlots = ExtraSlots.NONE;
    /** 지금 마셔도 되는 아이템인가 (TaN 이 있으면 목마름 확인을 TanCompat 이 넣어 준다) */
    private static volatile BiPredicate<Player, ItemStack> allowed = (player, stack) -> true;

    private static final Map<UUID, State> DRINKING = new HashMap<>();

    private static final class State {
        private final ItemStack stack;
        private final int selectedSlot;
        private final int duration;
        private int remaining;

        private State(ItemStack stack, int selectedSlot, int duration) {
            this.stack = stack;
            this.selectedSlot = selectedSlot;
            this.duration = duration;
            this.remaining = duration;
        }
    }

    private BeltDrink() {
    }

    public static void setBeltSlots(ExtraSlots slots) {
        beltSlots = slots;
    }

    public static void setAllowed(BiPredicate<Player, ItemStack> test) {
        allowed = test;
    }

    /** 키를 누르고 있다: 허리띠 칸에서 마실 수 있는 첫 수통으로 시작한다. 없으면 아무 일도 없다. */
    public static void start(ServerPlayer player) {
        if (!SapConfig.beltDrink() || DRINKING.containsKey(player.getUUID()) || !canDrinkNow(player)) {
            return;
        }
        List<ExtraSlots.Slot> slots = beltSlots.find(player, stack -> drinkable(player, stack));
        if (slots.isEmpty()) {
            return;
        }
        ItemStack stack = slots.get(0).stack();
        int duration = Math.max(1, stack.getUseDuration());
        DRINKING.put(player.getUUID(), new State(stack, player.getInventory().selected, duration));
        send(player, stack.copy(), duration);
    }

    /** 마시기를 그만둔다. 물은 줄지 않는다. */
    public static void cancel(ServerPlayer player) {
        if (DRINKING.remove(player.getUUID()) != null) {
            send(player, ItemStack.EMPTY, 0);
        }
    }

    /** 나간 플레이어의 기록을 지운다. */
    public static void forget(ServerPlayer player) {
        DRINKING.remove(player.getUUID());
    }

    /** 서버가 멈추면 모두 지운다. */
    public static void clear() {
        DRINKING.clear();
    }

    /** 플레이어 틱마다 (서버). */
    public static void tick(ServerPlayer player) {
        State state = DRINKING.get(player.getUUID());
        if (state == null) {
            return;
        }
        ExtraSlots.Slot slot = findSlot(player, state.stack);
        if (slot == null || !canDrinkNow(player) || player.getInventory().selected != state.selectedSlot) {
            cancel(player);
            return;
        }
        state.remaining--;
        if (state.remaining <= 0) {
            finish(player, slot);
        } else if (state.remaining <= state.duration - SOUND_DELAY && state.remaining % SOUND_INTERVAL == 0) {
            playSound(player, state.stack);
        }
    }

    /** 손에 들고 다 마셨을 때(LivingEntity.completeUsingItem)와 같은 순서로 소비하고, 결과를 허리띠 칸에 넣는다. */
    private static void finish(ServerPlayer player, ExtraSlots.Slot slot) {
        ItemStack stack = slot.stack();
        playSound(player, stack);
        ItemStack before = stack.copy();
        ItemStack result = ForgeEventFactory.onItemUseFinish(player, before, 0,
                stack.finishUsingItem(player.level(), player));
        slot.set(result);
        DRINKING.remove(player.getUUID());
        send(player, ItemStack.EMPTY, 0);
    }

    private static void playSound(ServerPlayer player, ItemStack stack) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), stack.getDrinkingSound(),
                SoundSource.PLAYERS, 0.5f, player.level().random.nextFloat() * 0.1f + 0.9f);
    }

    private static boolean canDrinkNow(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isUsingItem();
    }

    private static boolean drinkable(Player player, ItemStack stack) {
        return stack.is(ModTags.BELT_DRINKS) && stack.getUseAnimation() == UseAnim.DRINK
                && !(stack.getItem() instanceof CanteenItem && CanteenItem.water(stack) <= 0)
                && allowed.test(player, stack);
    }

    /** 마시던 바로 그 수통이 아직 있는 칸. 뺐거나 바꿨으면 null. */
    @Nullable
    private static ExtraSlots.Slot findSlot(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        List<ExtraSlots.Slot> slots = beltSlots.find(player, other -> other == stack);
        return slots.isEmpty() ? null : slots.get(0);
    }

    private static void send(ServerPlayer player, ItemStack stack, int ticks) {
        SapNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new BeltDrinkPacket(player.getId(), stack, ticks));
    }
}
