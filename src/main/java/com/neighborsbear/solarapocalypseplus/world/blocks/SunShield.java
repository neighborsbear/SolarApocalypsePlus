package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.world.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 햇빛 가림 지붕 (온실 효과): 그 칸 위로 가장 높은 블록이 sun_shields 태그(차열 유리 등)면 햇빛이 들지 않는 것으로 친다.
 * 노출면 블록 변화와 햇빛 물 증발의 하늘빛 판정에 쓴다. 옆에서 드는 하늘빛은 막지 않는다.
 */
public final class SunShield {
    private SunShield() {
    }

    /** pos 의 하늘빛이 minSky 이상이고 햇빛 가림 지붕 아래가 아닌가. */
    public static boolean sunlit(Level level, BlockPos pos, int minSky) {
        return level.getBrightness(LightLayer.SKY, pos) >= minSky && !covered(level, pos);
    }

    /** pos 위로 가장 높은 블록이 sun_shields 태그인가. */
    public static boolean covered(Level level, BlockPos pos) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 1;
        if (top <= pos.getY()) {
            return false;
        }
        return level.getBlockState(new BlockPos(pos.getX(), top, pos.getZ())).is(ModTags.SUN_SHIELDS);
    }
}
