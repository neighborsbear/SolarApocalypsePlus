package com.neighborsbear.solarapocalypseplus.world.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * 옛날 메테오: 아주 옛날에 떨어져 식은 메테오. 크기(소형·중형·대형)마다 구조물이 따로 있다. 구덩이 없이 땅속(Y 16 ~ -32)에 묻혀 있다.
 * 바닐라 구조물이라 위치가 시드로 미리 정해진다 (/locate, 나중의 메테오 나침반).
 */
public class OldMeteorStructure extends Structure {
    public static final MapCodec<OldMeteorStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            MeteorSize.CODEC.fieldOf("size").forGetter(structure -> structure.size)
    ).apply(instance, OldMeteorStructure::new));
    private static final int TOP_Y = 16;
    private static final int BOTTOM_Y = -32;
    /** 덩어리 꼭대기가 지표에서 적어도 이만큼 아래 */
    private static final int MIN_COVER = 6;

    private final MeteorSize size;

    public OldMeteorStructure(StructureSettings settings, MeteorSize size) {
        super(settings);
        this.size = size;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!MeteorGen.settings().oldEnabled()) {
            return Optional.empty();
        }
        var random = context.random();
        // 청크 가운데: /locate 와 나침반이 가리키는 x, z 바로 아래에 묻힌다
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        int top = Math.min(TOP_Y, surface - MIN_COVER - size.maxHeight());
        int bottom = Math.max(BOTTOM_Y, context.heightAccessor().getMinBuildHeight() + 6 + size.maxHeight());
        if (top < bottom) {
            return Optional.empty();
        }
        int y = bottom + random.nextInt(top - bottom + 1);
        BlockPos center = new BlockPos(x, y, z);
        long seed = random.nextLong();
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new OldMeteorPiece(center, seed, size))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.OLD_METEOR.get();
    }
}
