package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.world.block.RelayFlameBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 성화대(공용 리스폰 블록). 리스폰 순서: 침대(리스폰 정박기) → 가장 최근 성화대 → 원래 월드 스폰.
 * 설정값은 platform 쪽에서 configure()로 넣어 준다.
 */
public final class RelayFlames {
    /** 플레이어를 놓을 자리를 찾는 거리 (성화대에서 가로 칸 수) */
    private static final int SEARCH_RADIUS = 2;

    private static volatile boolean enabled = true;

    private RelayFlames() {
    }

    public static void configure(boolean newEnabled) {
        enabled = newEnabled;
    }

    public static void added(ServerLevel level, BlockPos pos) {
        RelayFlameData.get(level.getServer()).add(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public static void removed(ServerLevel level, BlockPos pos) {
        RelayFlameData.get(level.getServer()).remove(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    /**
     * 가장 최근에 설치한, 아직 남아 있는 성화대 옆으로 플레이어를 옮긴다.
     * 블록이 사라진 기록은 지우고 그 전 것을 본다. 닫힌 차원의 것은 이동이 막히므로 기록은 두고 건너뛴다.
     * @return 옮겼으면 true (성화대가 없거나 꺼져 있으면 false)
     */
    public static boolean moveToFlame(ServerPlayer player) {
        if (!enabled) {
            return false;
        }
        MinecraftServer server = player.server;
        RelayFlameData data = RelayFlameData.get(server);
        for (GlobalPos flame : data.newestFirst()) {
            ServerLevel level = server.getLevel(flame.dimension());
            if (level == null
                    || (level != player.level() && DimensionLock.isClosed(server, flame.dimension()))) {
                continue;
            }
            BlockPos pos = flame.pos();
            if (!RelayFlameBlock.isLower(level.getBlockState(pos))) {
                data.remove(flame);
                continue;
            }
            Vec3 spot = findSpot(level, pos);
            double dx = pos.getX() + 0.5 - spot.x;
            double dz = pos.getZ() + 0.5 - spot.z;
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            player.teleportTo(level, spot.x, spot.y, spot.z, yaw, 0.0f);
            return true;
        }
        return false;
    }

    /** 성화대 둘레에서 가까운 칸부터, 발밑이 단단하고 두 칸이 빈 자리. 없으면 성화대 위. */
    private static Vec3 findSpot(ServerLevel level, BlockPos flame) {
        int[] heights = {0, -1, 1};
        for (int r = 1; r <= SEARCH_RADIUS; r++) {
            for (int dy : heights) {
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        BlockPos feet = flame.offset(dx, dy, dz);
                        if (canStand(level, feet)) {
                            return Vec3.atBottomCenterOf(feet);
                        }
                    }
                }
            }
        }
        return Vec3.atBottomCenterOf(flame.above(2));
    }

    private static boolean canStand(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && isFree(level, feet)
                && isFree(level, feet.above());
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty()
                && state.getFluidState().isEmpty()
                && !state.is(BlockTags.FIRE);
    }
}
