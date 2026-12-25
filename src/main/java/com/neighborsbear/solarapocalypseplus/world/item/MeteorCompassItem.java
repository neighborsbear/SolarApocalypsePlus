package com.neighborsbear.solarapocalypseplus.world.item;

import com.neighborsbear.solarapocalypseplus.world.MeteorLocator;
import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import com.neighborsbear.solarapocalypseplus.world.PlanetClimate;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 메테오 나침반: 가장 가까운 메테오의 이리듐 광석을 가리킨다 (바늘은 바닐라 나침반과 같은 방식, 클라이언트 ClientEvents).
 * 손에 들고 있는 동안 1초마다 대상을 확인해, 대상이 없거나 캐졌으면 다시 찾는다. 오른손 클릭은 지금 위치에서 다시 찾는다.
 * 대상 좌표는 아이템 NBT "Target" 에 저장한다 (바뀔 때만 써서 손 흔들림을 줄인다).
 */
public class MeteorCompassItem extends Item {
    private static final String TARGET = "Target";
    private static final String EXACT = "Exact";
    /** 대상이 있는 차원 (39-5). 없으면 오버월드 (이전에 저장된 나침반). */
    private static final String DIMENSION = "Dimension";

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

    /** 바늘이 가리킬 곳. 대상이 없으면 null (바늘이 돈다). 대상은 늘 오버월드. */
    public static GlobalPos target(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TARGET)) {
            return null;
        }
        ResourceLocation id = tag.contains(DIMENSION) ? ResourceLocation.tryParse(tag.getString(DIMENSION)) : null;
        ResourceKey<Level> dimension = id == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, id);
        return GlobalPos.of(dimension, BlockPos.of(tag.getLong(TARGET)));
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
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TARGET) && tag.getBoolean(EXACT)) {
            BlockPos old = BlockPos.of(tag.getLong(TARGET));
            BlockPos next = nearbyOre(server, old, player.blockPosition());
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
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TARGET)) {
            return false;
        }
        BlockPos pos = BlockPos.of(tag.getLong(TARGET));
        if (!level.isLoaded(pos)) {
            return true;
        }
        return tag.getBoolean(EXACT) && level.getBlockState(pos).is(ModTags.METEOR_COMPASS_TARGETS);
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
        CompoundTag tag = stack.getOrCreateTag();
        long packed = target.pos().asLong();
        String dimension = level.dimension().location().toString();
        if (tag.contains(TARGET) && tag.getLong(TARGET) == packed && tag.getBoolean(EXACT) == target.exact()
                && dimension.equals(tag.getString(DIMENSION))) {
            return;
        }
        tag.putLong(TARGET, packed);
        tag.putBoolean(EXACT, target.exact());
        tag.putString(DIMENSION, dimension);
    }

    /** 대상이 없거나 이 차원의 대상인가 (이전에 저장된 나침반은 오버월드) */
    private static boolean inThisWorld(Level level, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(TARGET)) {
            return true;
        }
        String dimension = tag.contains(DIMENSION) ? tag.getString(DIMENSION) : Level.OVERWORLD.location().toString();
        return dimension.equals(level.dimension().location().toString());
    }

    private static void clearTarget(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TARGET)) {
            tag.remove(TARGET);
            tag.remove(EXACT);
        }
    }
}
