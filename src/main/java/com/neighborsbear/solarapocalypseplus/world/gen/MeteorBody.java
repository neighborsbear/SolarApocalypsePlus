package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * 메테오 덩어리 모양. 찌그러진 타원체: 속은 메테오 블록과 이리듐 광석, 겉은
 * 옛날 메테오면 현무암(흑요석 조금), 최근 메테오면 마그마 블록(흑요석 조금).
 * 블록마다 위치와 씨앗으로만 정해서, 여러 청크에 걸쳐 나눠 그려도 같은 모양이 된다.
 */
public final class MeteorBody {
    private static final float OBSIDIAN_CHANCE = 0.12f;
    private static final float MIDDLE_METEOR_CHANCE = 0.35f;

    private MeteorBody() {
    }

    /**
     * @param fresh  true = 최근 메테오 (겉이 마그마), false = 옛날 메테오 (겉이 현무암)
     * @param limit  이 상자 안에만 놓는다. null = 제한 없음
     * @param flags  setBlock 플래그 (월드 생성 2, 게임 중 3)
     */
    public static void place(LevelAccessor level, BlockPos center, long seed, MeteorSize size, boolean fresh,
                             BoundingBox limit, int flags) {
        RandomSource shape = RandomSource.create(seed);
        float rx = size.radius + shape.nextFloat() * size.radiusSpread;
        float ry = size.height + shape.nextFloat() * size.heightSpread;
        float rz = size.radius + shape.nextFloat() * size.radiusSpread;
        int extent = size.extent();
        BlockState meteor = ModBlocks.METEOR_BLOCK.get().defaultBlockState();
        BlockState iridium = ModBlocks.IRIDIUM_ORE.get().defaultBlockState();
        BlockState shell = fresh ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BASALT.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -extent; x <= extent; x++) {
            for (int y = -extent; y <= extent; y++) {
                for (int z = -extent; z <= extent; z++) {
                    pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    if (limit != null && !limit.isInside(pos)) {
                        continue;
                    }
                    if (level.isOutsideBuildHeight(pos)) {
                        continue;
                    }
                    float d = Mth.sqrt((x * x) / (rx * rx) + (y * y) / (ry * ry) + (z * z) / (rz * rz));
                    float bump = noise(pos, seed, 0);
                    if (d > 1.0f - 0.25f * bump) {
                        continue;
                    }
                    if (level.getBlockState(pos).is(Blocks.BEDROCK)) {
                        continue;
                    }
                    float pick = noise(pos, seed, 1);
                    BlockState state;
                    if (d < 0.45f) {
                        state = pick < size.coreIridiumChance ? iridium : meteor;
                    } else if (d < 0.7f) {
                        state = pick < MIDDLE_METEOR_CHANCE ? meteor : shell;
                    } else {
                        state = pick < OBSIDIAN_CHANCE ? Blocks.OBSIDIAN.defaultBlockState() : shell;
                    }
                    level.setBlock(pos, state, flags);
                }
            }
        }
    }

    /** 위치와 씨앗으로 정해지는 0~1 값 */
    private static float noise(BlockPos pos, long seed, int salt) {
        long h = Mth.getSeed(pos.getX(), pos.getY() * 31 + salt, pos.getZ()) ^ (seed * 0x9E3779B97F4A7C15L);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }
}
