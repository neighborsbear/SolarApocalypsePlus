package com.neighborsbear.solarapocalypseplus.world.item;

import io.netty.buffer.ByteBuf;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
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

import java.util.List;
import java.util.function.Supplier;

/**
 * 두건: 머리 칸에 쓴다. 젖은 두건은 열기 쌓이는 속도를 줄이고(HeatSystem·HeatGear), 머리에 쓰고 있을 때만 마른다.
 * 물 원천·물 가마솥에 우클릭하거나, 물에 던지거나, 쓴 채로 물·비에 들어가면 가득 젖는다.
 * 남은 시간과 가득 젖었을 때의 시간(Wetness)을 데이터 컴포넌트에 저장한다. 내구도는 없다.
 * 색(양털 색)은 만들 때 쓴 양털에서 정해지고(HoodRecipe), 젖고 마를 때도 유지된다. 없으면 흰색.
 */
public class HoodItem extends Item implements Equipable {
    private static final int BAR_COLOR = 0x3F76E4;
    /** 바닐라 양털 그림의 평균색 (DyeColor 번호 순). 회색조 두건 그림에 곱한다. */
    private static final int[] WOOL_COLORS = {
            0xEAECED, 0xF17614, 0xBE45B4, 0x3AAFD9, 0xF9C628, 0x70B91A, 0xEE8DAC, 0x3F4448,
            0x8E8E87, 0x158A91, 0x7A2AAD, 0x35399D, 0x724829, 0x556E1C, 0xA12723, 0x15151A};

    private static volatile int wetSeconds = 300;

    /** 아이템에 저장하는 값: 남은 초와 가득 젖었을 때의 초 */
    public record Wetness(int left, int total) {
        public static final Codec<Wetness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("left").forGetter(Wetness::left),
                Codec.INT.fieldOf("total").forGetter(Wetness::total)
        ).apply(instance, Wetness::new));
        public static final StreamCodec<ByteBuf, Wetness> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Wetness::left, ByteBufCodecs.VAR_INT, Wetness::total, Wetness::new);
    }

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
        Wetness wetness = stack.get(ModDataComponents.HOOD_WETNESS);
        return wetness == null ? 0 : Math.max(0, wetness.left());
    }

    private static int totalOf(ItemStack stack) {
        Wetness wetness = stack.get(ModDataComponents.HOOD_WETNESS);
        int stored = wetness == null ? 0 : wetness.total();
        return stored > 0 ? stored : wetSeconds;
    }

    /** 이미 가득 젖어 있는가 */
    public static boolean isFullyWet(ItemStack stack) {
        return wetLeft(stack) >= wetSeconds;
    }

    /** 같은 두건을 가득 젖은 상태로 (이름 등 다른 데이터는 유지). */
    public static ItemStack wetted(ItemStack stack) {
        HoodItem hood = (HoodItem) stack.getItem();
        ItemStack result = hood.wet ? stack.copy() : convert(stack, hood.other.get());
        result.set(ModDataComponents.HOOD_WETNESS, new Wetness(wetSeconds, wetSeconds));
        return result;
    }

    /** seconds 초만큼 말린다. 다 마르면 마른 두건을 돌려준다. */
    public static ItemStack dry(ItemStack stack, int seconds) {
        HoodItem hood = (HoodItem) stack.getItem();
        int left = wetLeft(stack) - seconds;
        if (left > 0) {
            // 저장된 총 시간은 그대로 둔다 (없으면 0 = 설정 값을 쓴다)
            Wetness old = stack.get(ModDataComponents.HOOD_WETNESS);
            stack.set(ModDataComponents.HOOD_WETNESS, new Wetness(left, old == null ? 0 : old.total()));
            return stack;
        }
        ItemStack result = convert(stack, hood.other.get());
        result.remove(ModDataComponents.HOOD_WETNESS);
        return result;
    }

    private static ItemStack convert(ItemStack stack, Item item) {
        return stack.transmuteCopy(item, stack.getCount());
    }

    /** 두건 색. 저장된 색이 없으면 흰색. */
    public static DyeColor colorOf(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.HOOD_COLOR, DyeColor.WHITE);
    }

    /** 같은 두건에 색을 정해 돌려준다. */
    public static ItemStack withColor(ItemStack stack, DyeColor color) {
        stack.set(ModDataComponents.HOOD_COLOR, color);
        return stack;
    }

    /** 그림에 곱할 색 (RGB). 젖은 두건은 조금 어둡고 푸르게. */
    public static int tintOf(ItemStack stack) {
        int rgb = WOOL_COLORS[colorOf(stack).getId()];
        if (!(stack.getItem() instanceof HoodItem hood) || !hood.wet) {
            return rgb;
        }
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * 0.86f) + 4);
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * 0.86f) + 9);
        int b = Math.min(255, Math.round((rgb & 0xFF) * 0.86f) + 18);
        return (r << 16) | (g << 8) | b;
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
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (wet) {
            int left = wetLeft(stack);
            tooltip.add(Component.translatable("item.solarapocalypseplus.wet_hood.left", left / 60, left % 60));
        } else {
            tooltip.add(Component.translatable("item.solarapocalypseplus.hood.dry"));
        }
        tooltip.add(Component.translatable("color.minecraft." + colorOf(stack).getName()).withStyle(ChatFormatting.GRAY));
    }
}
