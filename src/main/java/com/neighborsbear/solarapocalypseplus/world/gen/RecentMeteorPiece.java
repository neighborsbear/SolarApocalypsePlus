package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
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
 * 최근 메테오 하나 (구덩이 + 마그마 덩어리 + 받침). 구조물 단계에서는 아무것도 놓지 않고,
 * 새 청크 처리 뒤에 {@link RecentMeteorFeature} 가 {@link #draw} 로 청크마다 나눠 그린다.
 * 높이는 처음 그리는 청크가 "새 청크 처리 뒤의 지표"로 한 번 정해 조각에 저장하고, 나머지 청크도 그 값을 쓴다.
 * 모양은 위치와 씨앗으로만 정해진다.
 */
public class RecentMeteorPiece extends StructurePiece {
    /** 덩어리 아래를 채우는 최대 깊이 */
    private static final int FILL_DEPTH = 16;
    /** 구덩이 깊이 = 반지름 × 이 값 */
    private static final float CRATER_DEPTH = 0.4f;
    /** 덩어리를 떨어지는 메테오보다 더 묻는 칸 수 */
    private static final int EXTRA_SINK = 2;
    /** 아직 지표 높이를 정하지 않음 */
    private static final int UNSET = Integer.MIN_VALUE;

    /** 구조물 시작 때의 중심 (x, z 와 /locate 용). y 는 노이즈 지형 기준이라 그릴 때는 쓰지 않는다. */
    private final BlockPos center;
    /** 생성 당시 노이즈 지형의 지표 높이 (흙·모래가 사라지기 전). 구덩이를 이 위부터 판다. */
    private final int surface;
    /** 새 청크 처리 뒤 남는 지표 높이. 처음 그릴 때 정한다. */
    private volatile int ground = UNSET;
    private final long seed;
    private final MeteorSize size;
    private final int craterRadius;

    public RecentMeteorPiece(BlockPos center, int surface, long seed, MeteorSize size, int craterRadius) {
        super(ModStructures.RECENT_METEOR_PIECE.get(), 0, box(center, surface, size, craterRadius));
        this.center = center;
        this.surface = surface;
        this.seed = seed;
        this.size = size;
        this.craterRadius = craterRadius;
    }

    public RecentMeteorPiece(CompoundTag tag) {
        super(ModStructures.RECENT_METEOR_PIECE.get(), tag);
        this.center = new BlockPos(tag.getInt("CX"), tag.getInt("CY"), tag.getInt("CZ"));
        this.surface = tag.getInt("Surface");
        this.seed = tag.getLong("Seed");
        int ordinal = tag.getInt("Size");
        this.size = MeteorSize.values()[Math.max(0, Math.min(ordinal, MeteorSize.values().length - 1))];
        this.craterRadius = tag.getInt("Crater");
        this.ground = tag.contains("Ground") ? tag.getInt("Ground") : UNSET;
    }

    /** 구조물 참조(어느 청크에 걸치는지)에 쓰는 상자. 높이는 그릴 때 내려갈 수 있어 넉넉히 잡는다. */
    private static BoundingBox box(BlockPos center, int surface, MeteorSize size, int craterRadius) {
        int horizontal = Math.max(size.extent(), craterRadius);
        return new BoundingBox(
                center.getX() - horizontal, center.getY() - size.extent() - FILL_DEPTH - 64, center.getZ() - horizontal,
                center.getX() + horizontal, Math.max(center.getY() + size.extent(), surface + craterRadius),
                center.getZ() + horizontal);
    }

    public MeteorSize size() {
        return size;
    }

    /**
     * 덩어리 중심. 이미 그렸으면 실제 위치, 아니면 노이즈 지표로 짐작한 위치 (흙·모래가 사라지기 전이라 실제보다 높을 수 있다).
     */
    public BlockPos bodyCenter() {
        int g = ground;
        return new BlockPos(center.getX(), (g == UNSET ? surface : g) - sink(), center.getZ());
    }

    /** 지표에서 덩어리 중심까지 내려가는 칸 수: 떨어지는 메테오처럼 절반쯤 묻고 조금 더 */
    private int sink() {
        return Math.max(1, Math.round(size.height * 0.5f)) + EXTRA_SINK;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CX", center.getX());
        tag.putInt("CY", center.getY());
        tag.putInt("CZ", center.getZ());
        tag.putInt("Surface", surface);
        tag.putLong("Seed", seed);
        tag.putInt("Size", size.ordinal());
        tag.putInt("Crater", craterRadius);
        int g = ground;
        if (g != UNSET) {
            tag.putInt("Ground", g);
        }
    }

    /** 구조물 단계에서는 놓지 않는다 (새 청크 처리가 땅속 흙까지 지운 뒤에 그려야 뜨지 않는다). */
    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource unused, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
    }

    /**
     * chunkBox 안의 부분만 그린다. 새 청크 처리 뒤, 작업 스레드에서 부른다.
     *
     * @return 이번에 지표 높이를 새로 정했으면 true (시작 청크를 다시 저장해야 함)
     */
    public boolean draw(WorldGenLevel level, BoundingBox chunkBox, Stage stage) {
        if (!chunkBox.intersects(boundingBox)) {
            return false;
        }
        boolean decided = false;
        int g;
        synchronized (this) {
            g = ground;
            if (g == UNSET) {
                g = findGround(level, stage);
                ground = g;
                decided = true;
            }
        }
        // 떨어지는 메테오처럼 덩어리 절반쯤이 땅에 묻히게, 거기서 조금 더 아래로 (테스트 뒤 조정)
        BlockPos body = new BlockPos(center.getX(), g - sink(), center.getZ());
        carveCrater(level, chunkBox, g);
        MeteorBody.place(level, body, seed, size, true, chunkBox, 2);
        MeteorBody.fillBelow(level, body, seed, size, Blocks.BASALT.defaultBlockState(), FILL_DEPTH, chunkBox, 2);
        return decided;
    }

    /**
     * 중심 열을 위에서 아래로 훑어, 공기·액체·이 단계 새 청크 처리에서 사라질 블록을 건너뛴 첫 블록의 높이.
     * 중심 청크가 이미 처리됐든 아니든 거의 같은 답이 나온다. 못 찾으면 노이즈 지표.
     */
    private int findGround(WorldGenLevel level, Stage stage) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bottom = level.getMinBuildHeight() + 6 + size.maxHeight();
        for (int y = Math.min(surface, level.getMaxBuildHeight() - 1); y >= bottom; y--) {
            pos.set(center.getX(), y, center.getZ());
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.liquid()) {
                continue;
            }
            if (stage != null && ApocalypseTerrainFeature.removedInNewChunk(state, stage, y)) {
                continue;
            }
            return y;
        }
        return surface;
    }

    /** 사발 모양 구덩이. 위의 물이 든 곳은 물로, 그 밖은 공기로 판다. 액체와 기반암은 그대로. */
    private void carveCrater(WorldGenLevel level, BoundingBox chunkBox, int ground) {
        if (craterRadius <= 0) {
            return;
        }
        float depth = Math.max(1.0f, craterRadius * CRATER_DEPTH);
        // 원래 지표 위부터 파서, 사라지지 않고 남은 것도 깎는다
        int top = Math.max(surface, ground) + craterRadius;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -craterRadius; dx <= craterRadius; dx++) {
            for (int dz = -craterRadius; dz <= craterRadius; dz++) {
                float r = Mth.sqrt(dx * dx + dz * dz) / craterRadius;
                if (r >= 1.0f) {
                    continue;
                }
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                if (x < chunkBox.minX() || x > chunkBox.maxX() || z < chunkBox.minZ() || z > chunkBox.maxZ()) {
                    continue;
                }
                int floor = Mth.ceil(ground - depth * (1.0f - r * r));
                boolean waterAbove = false;
                for (int y = top; y > floor; y--) {
                    pos.set(x, y, z);
                    if (level.isOutsideBuildHeight(pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (state.liquid()) {
                        waterAbove = state.getFluidState().is(FluidTags.WATER);
                        continue;
                    }
                    if (state.isAir() || state.is(Blocks.BEDROCK)) {
                        waterAbove = false;
                        continue;
                    }
                    level.setBlock(pos, waterAbove ? water : air, 2);
                }
            }
        }
    }
}
