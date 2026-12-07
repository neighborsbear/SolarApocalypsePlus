package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
        return advance(context.level(), context.level().getChunk(context.origin()), stage, true);
    }

    /**
     * 청크 하나의 사슬 블록을 현재 단계에 맞게 올린다. 이웃 갱신 없이 청크에 직접 쓴다.
     * 생성 중(작업 스레드)과, 새 청크가 처음 로드될 때(서버 스레드, 옆 청크 나무가 놓은 잎 처리)에 쓴다.
     * 즉시 증발 높이 위의 물이 든 블록도 증발시킨다 (산호 죽음 검사는 tickLevel 에 예약).
     *
     * @param tickLevel        산호 죽음 검사를 예약할 월드 (생성 중이면 생성 월드)
     * @param withChunkAdvance true 면 chunkAdvance 만큼 앞당기고, false 면 최소 위치까지만 올린다
     */
    public static boolean advance(LevelAccessor tickLevel, ChunkAccess chunk, Stage stage, boolean withChunkAdvance) {
        int si = stage.ordinal();
        int minY = BlockSampler.minY(stage);
        int waterMinY = WaterEvaporation.instantMinY(si);
        boolean water = waterMinY < BlockSampler.OFF;
        int lowest = Math.min(minY, waterMinY);
        if (lowest >= BlockSampler.OFF) {
            return false;
        }
        List<BlockChain> chains = BlockChains.chains();
        boolean anyChange = water;
        for (BlockChain chain : chains) {
            anyChange |= (withChunkAdvance && chain.chunkAdvance()[si] > 0) || chain.floor()[si] > 0;
        }
        if (!anyChange) {
            return false;
        }

        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX();
        int minZ = chunkPos.getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LevelChunkSection[] sections = chunk.getSections();
        boolean changed = false;

        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < lowest) {
                continue;
            }
            // 사슬 블록이 하나도 없는 구간은 통째로 건너뛴다
            if (!section.maybeHas(state -> BlockChains.lookup(state) != BlockChains.NONE
                    || (water && WaterEvaporation.dried(state) != null))) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                int worldY = baseY + y;
                if (worldY < lowest) {
                    continue;
                }
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState state = section.getBlockState(x, y, z);
                        int code = BlockChains.lookup(state);
                        if (code == BlockChains.NONE) {
                            BlockState dried = worldY >= waterMinY ? WaterEvaporation.dried(state) : null;
                            if (dried != null) {
                                pos.set(minX + x, worldY, minZ + z);
                                chunk.setBlockState(pos, dried, false);
                                BlockPos above = pos.above();
                                if (chunk.getBlockState(above).is(WaterEvaporation.FLOATS)) {
                                    chunk.setBlockState(above, Blocks.AIR.defaultBlockState(), false);
                                }
                                WaterEvaporation.scheduleDryOut(tickLevel, chunk, pos.immutable());
                                changed = true;
                            }
                            continue;
                        }
                        int index = code >> 8;
                        if (worldY < minY || index >= chains.size()) {
                            continue;
                        }
                        BlockChain chain = chains.get(index);
                        int current = code & 0xFF;
                        int target = Math.min(chain.last(),
                                Math.max(current + (withChunkAdvance ? chain.chunkAdvance()[si] : 0), chain.floor()[si]));
                        if (target > current) {
                            pos.set(minX + x, worldY, minZ + z);
                            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                                // 두 칸짜리 식물: 아래 칸에 결과, 위 칸은 비운다 (아래에서 위로 돌므로 아래 칸을 먼저 만난다)
                                if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
                                    chunk.setBlockState(pos, Blocks.AIR.defaultBlockState(), false);
                                    BlockPos lower = pos.below();
                                    if (chunk.getBlockState(lower).is(state.getBlock())) {
                                        chunk.setBlockState(lower, chain.results()[target], false);
                                    }
                                    changed = true;
                                    continue;
                                }
                                BlockPos upper = pos.above();
                                if (chunk.getBlockState(upper).is(state.getBlock())) {
                                    chunk.setBlockState(upper, Blocks.AIR.defaultBlockState(), false);
                                }
                            }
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