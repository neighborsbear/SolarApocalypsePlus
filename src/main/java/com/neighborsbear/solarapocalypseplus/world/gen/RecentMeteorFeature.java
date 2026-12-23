package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Map;

/**
 * 새 청크 처리(apocalypse_terrain) 바로 뒤에, 이 청크에 걸친 최근 메테오를 그린다.
 * 구조물 참조로 시작 청크(이 청크나 옆 청크)를 찾아 그 조각의 이 청크 부분만 그린다. 작업 스레드에서 실행된다.
 */
public class RecentMeteorFeature extends Feature<NoneFeatureConfiguration> {

    public RecentMeteorFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        Stage stage = Apocalypse.generationStage();
        ChunkAccess chunk = level.getChunk(context.origin());
        ChunkPos chunkPos = chunk.getPos();
        BoundingBox chunkBox = new BoundingBox(chunkPos.getMinBlockX(), level.getMinBuildHeight(), chunkPos.getMinBlockZ(),
                chunkPos.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunkPos.getMaxBlockZ());
        boolean placed = false;
        for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
            Structure structure = entry.getKey();
            if (!(structure instanceof RecentMeteorStructure)) {
                continue;
            }
            for (long ref : entry.getValue()) {
                ChunkPos startPos = new ChunkPos(ref);
                // 조각은 시작 청크에서 한 청크 안에만 걸친다
                if (Math.abs(startPos.x - chunkPos.x) > 1 || Math.abs(startPos.z - chunkPos.z) > 1) {
                    continue;
                }
                ChunkAccess startChunk = level.getChunk(startPos.x, startPos.z, ChunkStatus.STRUCTURE_STARTS);
                StructureStart start = startChunk.getStartForStructure(structure);
                if (start == null || !start.isValid()) {
                    continue;
                }
                for (StructurePiece piece : start.getPieces()) {
                    if (piece instanceof RecentMeteorPiece meteor) {
                        if (meteor.draw(level, chunkBox, stage)) {
                            // 정한 지표 높이를 조각과 함께 저장하도록 (확실하지 않음: 이미 저장된 시작 청크면 다시 저장되길 기대)
                            startChunk.setUnsaved(true);
                        }
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }
}
