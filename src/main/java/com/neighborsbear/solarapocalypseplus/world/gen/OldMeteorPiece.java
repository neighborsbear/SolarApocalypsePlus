package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * 옛날 메테오 덩어리 하나. 모양은 {@link MeteorBody} (겉은 현무암).
 */
public class OldMeteorPiece extends StructurePiece {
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

    public BlockPos center() {
        return center;
    }

    public MeteorSize size() {
        return size;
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
        MeteorBody.place(level, center, seed, size, false, chunkBox, 2);
    }
}
