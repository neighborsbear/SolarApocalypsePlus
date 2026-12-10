package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModBlocks;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * 옛날 메테오 덩어리 하나. 찌그러진 타원체: 겉은 현무암(흑요석 조금), 속은 메테오 블록과 이리듐 광석.
 * 블록마다 위치와 씨앗으로만 정해서, 여러 청크에 걸쳐 나눠 그려도 같은 모양이 된다.
 */
public class OldMeteorPiece extends StructurePiece {
    private static final float OBSIDIAN_CHANCE = 0.12f;
    private static final float MIDDLE_METEOR_CHANCE = 0.35f;

    private final BlockPos center;
    private final long seed;
    private final MeteorSize size;

    public OldMeteorPiece(BlockPos center, long seed, MeteorSize size) {
        super(ModStructures.OLD_METEOR_PIECE.get(), 0, new BoundingBox(center).inflatedBy(size.extent()));
        this.center = center;
        this.seed = seed;
        this.size = size;
    }

    public OldMeteorPiece(CompoundTag tag) {
        super(ModStructures.OLD_METEOR_PIECE.get(), tag);
        this.center = new BlockPos(tag.getInt("CX"), tag.getInt("CY"), tag.getInt("CZ"));
        this.seed = tag.getLong("Seed");
        int ordinal = tag.getInt("Size");
        this.size = MeteorSize.values()[Math.max(0, Math.min(ordinal, MeteorSize.values().length - 1))];
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CX", center.getX());
        tag.putInt("CY", center.getY());
        tag.putInt("CZ", center.getZ());
        tag.putLong("Seed", seed);
        tag.putInt("Size", size.ordinal());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource unused, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        RandomSource shape = RandomSource.create(seed);
        float rx = size.radius + shape.nextFloat() * size.radiusSpread;
        float ry = size.height + shape.nextFloat() * size.heightSpread;
        float rz = size.radius + shape.nextFloat() * size.radiusSpread;
        int extent = size.extent();
        BlockState meteor = ModBlocks.METEOR_BLOCK.get().defaultBlockState();
        BlockState iridium = ModBlocks.IRIDIUM_ORE.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -extent; x <= extent; x++) {
            for (int y = -extent; y <= extent; y++) {
                for (int z = -extent; z <= extent; z++) {
                    pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                    if (!chunkBox.isInside(pos)) {
                        continue;
                    }
                    float d = Mth.sqrt((x * x) / (rx * rx) + (y * y) / (ry * ry) + (z * z) / (rz * rz));
                    float bump = noise(pos, 0);
                    if (d > 1.0f - 0.25f * bump) {
                        continue;
                    }
                    if (level.getBlockState(pos).is(Blocks.BEDROCK)) {
                        continue;
                    }
                    float pick = noise(pos, 1);
                    BlockState state;
                    if (d < 0.45f) {
                        state = pick < size.coreIridiumChance ? iridium : meteor;
                    } else if (d < 0.7f) {
                        state = pick < MIDDLE_METEOR_CHANCE ? meteor : Blocks.BASALT.defaultBlockState();
                    } else {
                        state = pick < OBSIDIAN_CHANCE ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BASALT.defaultBlockState();
                    }
                    level.setBlock(pos, state, 2);
                }
            }
        }
    }

    /** 위치와 씨앗으로 정해지는 0~1 값 */
    private float noise(BlockPos pos, int salt) {
        long h = Mth.getSeed(pos.getX(), pos.getY() * 31 + salt, pos.getZ()) ^ (seed * 0x9E3779B97F4A7C15L);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }
}
