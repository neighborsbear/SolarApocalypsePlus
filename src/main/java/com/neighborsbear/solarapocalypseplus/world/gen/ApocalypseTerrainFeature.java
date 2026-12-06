package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.List;

/**
 * 새 청크 생성의 마지막 장식 단계에서, 현재 단계에 맞게 사슬 블록을 앞당겨 둔다.
 * 작업 스레드에서 실행되므로 Apocalypse.generationStage() 와 읽기 전용 BlockChains 만 사용한다.
 */
public class ApocalypseTerrainFeature extends Feature<NoneFeatureConfiguration> {

    public ApocalypseTerrainFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        Stage stage = Apocalypse.generationStage();
        if (stage == null) {
            return false;
        }
        int si = stage.ordinal();
        int minY = BlockSampler.minY(stage);
        if (minY >= BlockSampler.OFF) {
            return false;
        }
        List<BlockChain> chains = BlockChains.chains();
        boolean anyChange = false;
        for (BlockChain chain : chains) {
            anyChange |= chain.chunkAdvance()[si] > 0 || chain.floor()[si] > 0;
        }
        if (!anyChange) {
            return false;
        }

        ChunkAccess chunk = context.level().getChunk(context.origin());
        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX();
        int minZ = chunkPos.getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunkSection[] sections = chunk.getSections();
        boolean changed = false;

        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < minY) {
                continue;
            }
            // 사슬 블록이 하나도 없는 구간은 통째로 건너뛴다
            if (!section.maybeHas(state -> BlockChains.lookup(state) != BlockChains.NONE)) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                int worldY = baseY + y;
                if (worldY < minY) {
                    continue;
                }
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState state = section.getBlockState(x, y, z);
                        int code = BlockChains.lookup(state);
                        if (code == BlockChains.NONE) {
                            continue;
                        }
                        int index = code >> 8;
                        if (index >= chains.size()) {
                            continue;
                        }
                        BlockChain chain = chains.get(index);
                        int current = code & 0xFF;
                        int target = Math.min(chain.last(),
                                Math.max(current + chain.chunkAdvance()[si], chain.floor()[si]));
                        if (target > current) {
                            pos.set(minX + x, worldY, minZ + z);
                            chunk.setBlockState(pos, chain.results()[target], false);
                            changed = true;
                        }
                    }
                }
            }
        }
        return changed;
    }
}