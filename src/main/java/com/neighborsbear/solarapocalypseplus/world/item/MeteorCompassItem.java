package com.neighborsbear.solarapocalypseplus.world.item;

import io.netty.buffer.ByteBuf;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModDataComponents;
import com.neighborsbear.solarapocalypseplus.world.MeteorLocator;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 메테오 나침반: 가장 가까운 메테오의 이리듐 광석을 가리킨다 (바늘은 바닐라 나침반과 같은 방식, 클라이언트 ClientEvents).
 * 손에 들고 있는 동안 1초마다 대상을 확인해, 대상이 없거나 캐졌으면 다시 찾는다. 오른손 클릭은 지금 위치에서 다시 찾는다.
 * 대상 좌표는 데이터 컴포넌트에 저장한다 (바뀔 때만 써서 손 흔들림을 줄인다).
 */
public class MeteorCompassItem extends Item {
    /**
     * 아이템에 저장하는 값.
     *
     * @param pos   대상의 차원(39-5)과 위치
     * @param exact true 면 실제 광석 블록, false 면 짐작 위치
     */
    public record Target(GlobalPos pos, boolean exact) {
        public static final Codec<Target> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Target::pos),
                Codec.BOOL.fieldOf("exact").forGetter(Target::exact)
        ).apply(instance, Target::new));
        public static final StreamCodec<ByteBuf, Target> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Target::pos, ByteBufCodecs.BOOL, Target::exact, Target::new);
    }

    private static volatile int searchRadius = 100;
    private static volatile int cooldownTicks = 100;
    private static volatile int failCooldownTicks = 600;

    /** 플레이어별 다음 검색 가능 시각 (게임 시간). 저장하지 않는다. */
    private static final Map<UUID, Long> NEXT_SEARCH = new ConcurrentHashMap<>();

    public MeteorCompassItem(Properties properties) {
        super(properties);
    }

    public static void configure(int radiusChunks, int cooldownSeconds, int failCooldownSeconds) {
        searchRadius = radiusChunks;
        cooldownTicks = cooldownSeconds * 20;
        failCooldownTicks = failCooldownSeconds * 20;
    }

    /** 서버가 멈추면 지운다: 게임 시간은 월드마다 달라, 남겨 두면 다음에 연 월드에서 검색이 막힌다. */
    public static void clearCooldowns() {
        NEXT_SEARCH.clear();
    }

    /** 바늘이 가리킬 곳. 대상이 없으면 null (바늘이 돈다). */
    public static GlobalPos target(ItemStack stack) {
        Target target = stack.get(ModDataComponents.METEOR_TARGET);
        return target == null ? null : target.pos();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof Player player)
                || PlanetClimate.blockPlanet(level) == null || level.getGameTime() % 20 != 0) {
            return;
        }
        if (!selected && player.getOffhandItem() != stack) {
            return;
        }
        if (!inThisWorld(server, stack)) {
            // 다른 차원의 대상은 버리고 여기서 다시 찾는다
            clearTarget(stack);
        } else if (stillValid(server, stack)) {
            return;
        }
        // 같은 메테오에 남은 광석이 있으면 그쪽으로 (가볍다)
        Target target = stack.get(ModDataComponents.METEOR_TARGET);
        if (target != null && target.exact()) {
            BlockPos next = nearbyOre(server, target.pos().pos(), player.blockPosition());
            if (next != null) {
                setTarget(stack, new MeteorLocator.Target(next, true), server);
                return;
            }
        }
        long now = level.getGameTime();
        if (now < NEXT_SEARCH.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        search(server, player, stack, false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            if (PlanetClimate.blockPlanet(level) == null) {
                player.displayClientMessage(Component.translatable("item.solarapocalypseplus.meteor_compass.overworld"), true);
            } else if (level.getGameTime() >= NEXT_SEARCH.getOrDefault(player.getUUID(), 0L)) {
                search(server, player, stack, true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    /**
     * 지금 대상이 그대로 쓸 만한지. 실제 광석이면 블록이 아직 대상 태그인지(로드되지 않았으면 그대로 둔다),
     * 짐작 위치면 그곳이 로드되기 전까지만.
     */
    private static boolean stillValid(ServerLevel level, ItemStack stack) {
        Target target = stack.get(ModDataComponents.METEOR_TARGET);
        if (target == null) {
            return false;
        }
        BlockPos pos = target.pos().pos();
        if (!level.isLoaded(pos)) {
            return true;
        }
        return target.exact() && level.getBlockState(pos).is(ModTags.METEOR_COMPASS_TARGETS);
    }

    /** 옛 대상 둘레(로드된 곳)에서 남은 광석 중 플레이어와 가장 가까운 것 */
    private static BlockPos nearbyOre(ServerLevel level, BlockPos old, BlockPos from) {
        int r = 12;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(old.offset(-r, -r, -r), old.offset(r, r, r))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(ModTags.METEOR_COMPASS_TARGETS)) {
                continue;
            }
            double distance = pos.distSqr(from);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    private static void search(ServerLevel level, Player player, ItemStack stack, boolean manual) {
        MeteorLocator.Target target = MeteorLocator.find(level, player.blockPosition(), searchRadius);
        long now = level.getGameTime();
        if (target == null) {
            NEXT_SEARCH.put(player.getUUID(), now + failCooldownTicks);
            clearTarget(stack);
            if (manual) {
                player.displayClientMessage(Component.translatable("item.solarapocalypseplus.meteor_compass.none"), true);
            }
            return;
        }
        NEXT_SEARCH.put(player.getUUID(), now + cooldownTicks);
        setTarget(stack, target, level);
    }

    private static void setTarget(ItemStack stack, MeteorLocator.Target target, Level level) {
        Target next = new Target(GlobalPos.of(level.dimension(), target.pos()), target.exact());
        if (!next.equals(stack.get(ModDataComponents.METEOR_TARGET))) {
            stack.set(ModDataComponents.METEOR_TARGET, next);
        }
    }

    /** 대상이 없거나 이 차원의 대상인가 */
    private static boolean inThisWorld(Level level, ItemStack stack) {
        Target target = stack.get(ModDataComponents.METEOR_TARGET);
        return target == null || target.pos().dimension() == level.dimension();
    }

    private static void clearTarget(ItemStack stack) {
        stack.remove(ModDataComponents.METEOR_TARGET);
    }
}
