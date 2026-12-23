package com.neighborsbear.solarapocalypseplus.world.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.platform.registry.ModStructures;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * 최근 메테오: 재앙 중(기본 4단계부터)에 생성되는 새 청크에 이미 떨어져 있는 메테오. 지표 구덩이에 겉이 마그마인 덩어리.
 * 구조물은 위치만 정한다 (/locate, 메테오 나침반). 블록은 새 청크 처리 뒤에 {@link RecentMeteorFeature} 가 그린다.
 * 생성 당시 단계가 확률 0이면 시작 기록이 남지 않아, 그 전에 생성된 청크는 /locate 가 건너뛴다.
 */
public class RecentMeteorStructure extends Structure {
    public static final MapCodec<RecentMeteorStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            MeteorSize.CODEC.fieldOf("size").forGetter(structure -> structure.size)
    ).apply(instance, RecentMeteorStructure::new));

    private final MeteorSize size;

    public RecentMeteorStructure(StructureSettings settings, MeteorSize size) {
        super(settings);
        this.size = size;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        MeteorGen.Settings settings = MeteorGen.settings();
        Stage stage = Apocalypse.generationStage();
        if (!settings.recentEnabled() || stage == null) {
            return Optional.empty();
        }
        var random = context.random();
        double chance = settings.recentChance(stage);
        if (chance <= 0 || random.nextDouble() >= chance) {
            return Optional.empty();
        }
        // 청크 가운데: /locate 와 나침반이 가리키는 x, z
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        // 맨 위 단단한 블록 (물은 건너뜀). 노이즈 지형만 보므로 청크 생성 순서와 상관없이 같다.
        int surface = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
        int minY = context.heightAccessor().getMinBuildHeight() + 6 + size.maxHeight();
        if (surface < minY || surface >= context.heightAccessor().getMaxBuildHeight() - 1) {
            return Optional.empty();
        }
        // 떨어지는 메테오처럼 덩어리 절반쯤이 땅에 묻히게
        BlockPos center = new BlockPos(x, surface - Math.max(1, Math.round(size.height * 0.5f)), z);
        long seed = random.nextLong();
        int crater = settings.craterRadius(size);
        return Optional.of(new GenerationStub(center,
                builder -> builder.addPiece(new RecentMeteorPiece(center, surface, seed, size, crater))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.RECENT_METEOR.get();
    }
}
