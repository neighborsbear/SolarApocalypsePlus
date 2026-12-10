package com.neighborsbear.solarapocalypseplus.world.item;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * 두건: 머리 칸에 쓴다. 젖은 두건은 열기 쌓이는 속도를 줄이고(HeatSystem·HeatGear), 머리에 쓰고 있을 때만 마른다.
 * 물 원천·물 가마솥에 우클릭하거나, 물에 던지거나, 쓴 채로 물·비에 들어가면 가득 젖는다.
 * 남은 시간(Wet)과 가득 젖었을 때의 시간(Total)을 NBT에 저장한다. 내구도는 없다.
 */
public class HoodItem extends Item implements Equipable {
    private static final String WET_KEY = "Wet";
    private static final String TOTAL_KEY = "Total";
    private static final int BAR_COLOR = 0x3F76E4;

    private static volatile int wetSeconds = 300;

    private final boolean wet;
    /** 반대쪽 두건 (마른 ↔ 젖은) */
    private final Supplier<Item> other;

    public HoodItem(Properties properties, boolean wet, Supplier<Item> other) {
        super(properties);
        this.wet = wet;
        this.other = other;
    }

    public static void configure(int newWetSeconds) {
        wetSeconds = newWetSeconds;
    }

    public boolean isWet() {
        return wet;
    }

    /** 젖은 두건의 남은 초. 마른 두건은 0. */
    public static int wetLeft(ItemStack stack) {
        if (!(stack.getItem() instanceof HoodItem hood) || !hood.wet) {
            return 0;
        }
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : Math.max(0, tag.getInt(WET_KEY));
    }

    private static int totalOf(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int stored = tag == null ? 0 : tag.getInt(TOTAL_KEY);
        return stored > 0 ? stored : wetSeconds;
    }

    /** 이미 가득 젖어 있는가 */
    public static boolean isFullyWet(ItemStack stack) {
        return wetLeft(stack) >= wetSeconds;
    }

    /** 같은 두건을 가득 젖은 상태로 (이름 등 다른 NBT는 유지). */
    public static ItemStack wetted(ItemStack stack) {
        HoodItem hood = (HoodItem) stack.getItem();
        ItemStack result = hood.wet ? stack.copy() : convert(stack, hood.other.get());
        CompoundTag tag = result.getOrCreateTag();
        tag.putInt(WET_KEY, wetSeconds);
        tag.putInt(TOTAL_KEY, wetSeconds);
        return result;
    }

    /** seconds 초만큼 말린다. 다 마르면 마른 두건을 돌려준다. */
    public static ItemStack dry(ItemStack stack, int seconds) {
        HoodItem hood = (HoodItem) stack.getItem();
        int left = wetLeft(stack) - seconds;
        if (left > 0) {
            stack.getOrCreateTag().putInt(WET_KEY, left);
            return stack;
        }
        ItemStack result = convert(stack, hood.other.get());
        CompoundTag tag = result.getTag();
        if (tag != null) {
            tag.remove(WET_KEY);
            tag.remove(TOTAL_KEY);
            if (tag.isEmpty()) {
                result.setTag(null);
            }
        }
        return result;
    }

    private static ItemStack convert(ItemStack stack, Item item) {
        ItemStack result = new ItemStack(item, stack.getCount());
        if (stack.getTag() != null) {
            result.setTag(stack.getTag().copy());
        }
        return result;
    }

    /** 가득 젖은 두건 (창작 탭용). */
    public ItemStack filled() {
        ItemStack stack = new ItemStack(this);
        return wet ? wetted(stack) : stack;
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    private static void wetSound(Level level, Player player) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** 물 가마솥: 한 칸을 써서 가득 적신다. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !state.is(Blocks.WATER_CAULDRON) || isFullyWet(stack)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            player.setItemInHand(context.getHand(), wetted(stack));
            wetSound(level, player);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** 물 원천을 보고 있으면 적시고(원천은 남음), 아니면 머리에 쓴다. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isFullyWet(stack)) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                if (level.mayInteract(player, pos) && level.getFluidState(pos).is(FluidTags.WATER)) {
                    ItemStack result = stack;
                    if (!level.isClientSide()) {
                        result = wetted(stack);
                        wetSound(level, player);
                        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
                    }
                    return InteractionResultHolder.sidedSuccess(result, level.isClientSide());
                }
            }
        }
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    /** 물에 던져지거나 비를 맞으면 가득 젖는다. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide() && entity.isInWaterOrRain() && !isFullyWet(stack)) {
            entity.setItem(wetted(stack));
        }
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * wetLeft(stack) / totalOf(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (wet) {
            int left = wetLeft(stack);
            tooltip.add(Component.translatable("item.solarapocalypseplus.wet_hood.left", left / 60, left % 60));
        } else {
            tooltip.add(Component.translatable("item.solarapocalypseplus.hood.dry"));
        }
    }
}
