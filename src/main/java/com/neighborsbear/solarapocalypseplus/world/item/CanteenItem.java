package com.neighborsbear.solarapocalypseplus.world.item;

import io.netty.buffer.ByteBuf;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * 수통: 물을 여러 번 담아 마신다. 열기 회복은 drinks 태그(기본 drinks/medium)로 HeatSystem이 처리한다.
 * 물 원천(원천은 남음)이나 물 가마솥(한 칸 씀)에서 가득 채운다.
 * 남은 물과 채울 때의 용량을 데이터 컴포넌트에 저장한다 (클라이언트 표시가 서버 설정과 어긋나지 않도록).
 */
public class CanteenItem extends Item {
    private static final int BAR_COLOR = 0x3F76E4;

    private static volatile int capacity = 5;

    /** 아이템에 저장하는 값: 남은 물과 채울 때의 용량 */
    public record Water(int amount, int capacity) {
        public static final Codec<Water> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("amount").forGetter(Water::amount),
                Codec.INT.fieldOf("capacity").forGetter(Water::capacity)
        ).apply(instance, Water::new));
        public static final StreamCodec<ByteBuf, Water> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Water::amount, ByteBufCodecs.VAR_INT, Water::capacity, Water::new);
    }

    public CanteenItem(Properties properties) {
        super(properties);
    }

    public static void configure(int newCapacity) {
        capacity = newCapacity;
    }

    public static int water(ItemStack stack) {
        Water water = stack.get(ModDataComponents.CANTEEN_WATER);
        return water == null ? 0 : Math.max(0, water.amount());
    }

    private static int capacityOf(ItemStack stack) {
        Water water = stack.get(ModDataComponents.CANTEEN_WATER);
        int stored = water == null ? 0 : water.capacity();
        return stored > 0 ? stored : capacity;
    }

    private static void setWater(ItemStack stack, int water, int cap) {
        stack.set(ModDataComponents.CANTEEN_WATER, new Water(Mth.clamp(water, 0, cap), cap));
    }

    /** 가득 찬 수통 (창작 탭용). */
    public static ItemStack filled(Item item) {
        ItemStack stack = new ItemStack(item);
        setWater(stack, capacity, capacity);
        return stack;
    }

    private static boolean isFull(ItemStack stack) {
        return water(stack) >= capacity;
    }

    private static void fill(ItemStack stack, Player player, Level level, BlockPos pos) {
        setWater(stack, capacity, capacity);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
    }

    /** 물 가마솥: 한 칸을 써서 가득 채운다. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !state.is(Blocks.WATER_CAULDRON) || isFull(stack)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            fill(stack, player, level, pos);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** 물 원천을 보고 있으면 채우고, 아니면 물이 있을 때 마신다. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isFull(stack)) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                if (level.mayInteract(player, pos) && level.getFluidState(pos).is(FluidTags.WATER)) {
                    if (!level.isClientSide()) {
                        fill(stack, player, level, pos);
                    }
                    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
                }
            }
        }
        if (water(stack) > 0) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player) {
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                setWater(stack, water(stack) - 1, capacityOf(stack));
            }
        }
        entity.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * water(stack) / capacityOf(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.solarapocalypseplus.canteen.water", water(stack), capacityOf(stack)));
    }
}
