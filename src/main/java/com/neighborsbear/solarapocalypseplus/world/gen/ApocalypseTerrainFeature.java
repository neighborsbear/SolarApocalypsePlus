package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.DerivedBlock;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.SupportCheck;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import net.minecraft.world.level.block.BaseFireBlock;
import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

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
        // Distant Horizons 가 미리보기만 만드는 중이면 어느 단계까지 입혔는지 적어 둔다 (44-3)
        boolean preview = PreviewStages.isActive()
                && context.level().getClass().getName().startsWith("com.seibel.distanthorizons.");
        if (preview && (stage == null || PreviewStages.isStagedOnScreen())) {
            // 바닐라 모습으로 저장하고 단계는 화면에 올릴 때 입힌다 (44-4)
            PreviewStages.record(new ChunkPos(context.origin()), Stage.GRACE.ordinal());
            return false;
        }
        if (stage == null) {
            return false;
        }
        ChunkAccess chunk = context.level().getChunk(context.origin());
        boolean changed = advance(context.level(), chunk, stage, true);
        ChunkStages.set(chunk, stage.ordinal());
        if (preview) {
            PreviewStages.record(chunk.getPos(), stage.ordinal());
        }
        return changed;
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
        return advance(tickLevel, chunk, stage, withChunkAdvance, true);
    }

    /**
     * advance 와 같고, burnAllowed 가 false 면 불탄 채 생성(chunkBurnStage)을 하지 않는다 (발화 배율 0 인 행성, 39-4).
     */
    public static boolean advance(LevelAccessor tickLevel, ChunkAccess chunk, Stage stage, boolean withChunkAdvance,
                                  boolean burnAllowed) {
        return advance(tickLevel, chunk, stage, withChunkAdvance, burnAllowed, ChunkStages.UNKNOWN);
    }

    /**
     * advance 와 같고, 이 처리를 doneStage 단계에 이미 받은 청크면 그때 앞당긴 칸 수는 빼고 앞당긴다 (44-2).
     *
     * @param tickLevel 산호 죽음 검사를 예약할 월드, 월드에 없는 청크(PreviewChunk)면 null
     * @param doneStage 이미 받은 단계의 ordinal, 처음이거나 모르면 {@link ChunkStages#UNKNOWN}
     */
    public static boolean advance(LevelAccessor tickLevel, ChunkAccess chunk, Stage stage, boolean withChunkAdvance,
                                  boolean burnAllowed, int doneStage) {
        int si = stage.ordinal();
        int minY = BlockSampler.minY(stage);
        int waterMinY = WaterEvaporation.instantMinY(si);
        boolean water = waterMinY < BlockSampler.OFF;
        int lowest = Math.min(minY, waterMinY);
        if (lowest >= BlockSampler.OFF) {
            return false;
        }
        List<BlockChain> chains = BlockChains.chains();
        // 벌레 먹은 블록은 생성·로드 모두에서 블록마다 단계별 확률로 원래 블록으로 (시작 높이 위)
        double infestedChance = BlockSampler.infestedChance(si);
        boolean infested = infestedChance > 0 && minY < BlockSampler.OFF;
        // 라스트부터(설정) 새 청크는 시작 높이 위의 불에 타는 블록이 모두 사라진 채 생성 (하늘에 드러났는지 상관없이)
        boolean burnAll = burnAllowed && withChunkAdvance && minY < BlockSampler.OFF && BlockSampler.chunkBurns(stage);
        boolean anyChange = water || infested || burnAll;
        // 이번 호출에서 바뀔 수 있는 사슬 (생성: 앞당김·최소 위치, 로드: 최소 위치만)
        boolean[] active = new boolean[chains.size()];
        for (int i = 0; i < chains.size(); i++) {
            BlockChain chain = chains.get(i);
            active[i] = (withChunkAdvance && (chain.chunkAdvance()[si] > 0 || BlockChains.anyAutoAdvance(chain, si)))
                    || chain.floor()[si] > 0;
            anyChange |= active[i];
        }
        if (!anyChange) {
            return false;
        }

        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX();
        int minZ = chunkPos.getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        boolean skyOnly = BlockChains.meltSkyOnly(si);
        LevelChunkSection[] sections = chunk.getSections();
        boolean changed = false;
        boolean anyChanged = false;

        // 위에서 아래로 돈다: 위의 흙·모래가 먼저 사라져야 그 아래 블록(테라코타 등)이 드러난 것으로 보인다
        for (int s = sections.length - 1; s >= 0; s--) {
            LevelChunkSection section = sections[s];
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(s));
            if (section.hasOnlyAir() || baseY + 15 < lowest) {
                continue;
            }
            // 바뀔 수 있는 사슬 블록(과 증발할 물)이 하나도 없는 구간은 통째로 건너뛴다.
            // 돌처럼 흔한 사슬 블록이 있어도 이번에 바뀌지 않는 사슬이면 훑지 않는다.
            if (!section.maybeHas(state -> isActive(BlockChains.lookup(state), active)
                    || (water && (WaterEvaporation.dried(state) != null || state.is(WaterEvaporation.DRIES_OUT)))
                    || (withChunkAdvance && BlockChains.derived(state) != null)
                    || (infested && BlockSampler.infestedHost(state) != null)
                    || (burnAll && BlockSampler.burnable(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state)))) {
                continue;
            }
            // 이 구간과 위아래 구간에 옆을 드러낼 블록이 하나도 없으면, 이 구간에서 처음 바뀐 블록이 생길 때까지는
            // 드러난 블록이 없다: 블록마다 여섯 방향을 볼 필요가 없다
            Boolean sealed = null;
            anyChanged |= changed;
            changed = false;
            for (int y = 15; y >= 0; y--) {
                int worldY = baseY + y;
                if (worldY < lowest) {
                    continue;
                }
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState state = section.getBlockState(x, y, z);
                        // 물이 사라질 자리의 산호는 처음부터 죽은 산호로 바꾸고, 아래에서 죽은 산호의 사슬을 이어 간다
                        if (worldY >= waterMinY && state.is(WaterEvaporation.DRIES_OUT)
                                && !waterInChunk(chunk, minX, minZ, x, worldY, z, waterMinY, near)) {
                            BlockState dead = WaterEvaporation.driedOut(state);
                            if (dead != null) {
                                pos.set(minX + x, worldY, minZ + z);
                                write(chunk, pos, dead);
                                SupportCheck.changed(chunk, pos, true);
                                state = dead;
                                changed = true;
                            }
                        }
                        if (burnAll && worldY >= minY) {
                            pos.set(minX + x, worldY, minZ + z);
                            if (BlockSampler.burnable(chunk, pos, state)) {
                                write(chunk, pos, Blocks.AIR.defaultBlockState());
                                SupportCheck.changed(chunk, pos, false);
                                changed = true;
                                continue;
                            }
                        }
                        int code = BlockChains.lookup(state);
                        if (code == BlockChains.NONE) {
                            BlockState dried = worldY >= waterMinY ? WaterEvaporation.dried(state) : null;
                            if (dried != null) {
                                pos.set(minX + x, worldY, minZ + z);
                                write(chunk, pos, dried);
                                SupportCheck.changed(chunk, pos, true);
                                BlockPos above = pos.above();
                                if (chunk.getBlockState(above).is(WaterEvaporation.FLOATS)) {
                                    write(chunk, above, Blocks.AIR.defaultBlockState());
                                }
                                if (tickLevel != null) {
                                    WaterEvaporation.scheduleDryOut(tickLevel, chunk, pos.immutable());
                                }
                                changed = true;
                            } else if (infested && worldY >= minY && BlockSampler.infestedHost(state) != null) {
                                // 월드 생성 스레드에서도 안전한 난수
                                if (ThreadLocalRandom.current().nextDouble() < infestedChance) {
                                    pos.set(minX + x, worldY, minZ + z);
                                    write(chunk, pos, BlockSampler.infestedHost(state));
                                    changed = true;
                                }
                            } else if (withChunkAdvance && worldY >= minY
                                    && advanceDerived(chunk, state, si, active, skyOnly, waterMinY, minX, minZ, x,
                                    worldY, z, pos, near, doneStage)) {
                                changed = true;
                            }
                            continue;
                        }
                        int index = code >> 8;
                        if (worldY < minY || !isActive(code, active)) {
                            continue;
                        }
                        BlockChain chain = chains.get(index);
                        int current = code & 0xFF;
                        // 앞당김: 정해진 칸 수와 자동 앞당김(진행 확률이 기준값 이상인 칸까지) 중 큰 쪽
                        int advanced = withChunkAdvance
                                ? Math.max(current + chunkAdvance(chain, si, doneStage),
                                BlockChains.autoAdvance(chain, current, si))
                                : current;
                        // EXPOSED 사슬(암석)은 공기·용암에 닿은 블록만 앞당긴다 (최소 위치는 그대로)
                        if (advanced > current && chain.mode() == ChainMode.EXPOSED) {
                            if (sealed == null) {
                                sealed = !changed && sealed(sections, s);
                            }
                            if (sealed && !changed
                                    || !exposedInChunk(chunk, minX, minZ, x, worldY, z, skyOnly, waterMinY, near)) {
                                advanced = current;
                            }
                        }
                        // 물이 닿아 있으면 진행하지 않는 블록 (점토)
                        if (advanced > current && state.is(BlockChains.NEEDS_DRY)
                                && waterInChunk(chunk, minX, minZ, x, worldY, z, waterMinY, near)) {
                            advanced = current;
                        }
                        int target = Math.min(BlockChains.limit(chain), Math.max(advanced, chain.floor()[si]));
                        // 흐를 수 있는 자리에는 용암을 만들지 않는다 (청크 밖 이웃은 막힌 것으로 본다)
                        if (chain.meltAt() > 0 && target >= chain.meltAt()) {
                            target = BlockChains.capForFlow(chain, target,
                                    lavaCouldFlowInChunk(chunk, minX, minZ, x, worldY, z, near));
                        }
                        if (target > current) {
                            pos.set(minX + x, worldY, minZ + z);
                            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                                // 두 칸짜리 식물: 아래 칸에 결과, 위 칸은 비운다 (위에서 아래로 돌므로 보통 위 칸을 먼저 만난다)
                                if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
                                    write(chunk, pos, Blocks.AIR.defaultBlockState());
                                    BlockPos lower = pos.below();
                                    if (chunk.getBlockState(lower).is(state.getBlock())) {
                                        write(chunk, lower, chain.results()[target]);
                                    }
                                    changed = true;
                                    continue;
                                }
                                BlockPos upper = pos.above();
                                if (chunk.getBlockState(upper).is(state.getBlock())) {
                                    write(chunk, upper, Blocks.AIR.defaultBlockState());
                                }
                            }
                            BlockState result = chain.results()[target];
                            // 자갈 갈림: 조약돌 → 마그마 칸을 지나면 틱 검사와 같은 비율로 자갈 (그 뒤 자갈의 사슬로 이어 감)
                            if (chain.mode() == ChainMode.EXPOSED && ThreadLocalRandom.current().nextDouble()
                                    < BlockChains.gravelShare(chain, current, target, si)) {
                                result = BlockChains.gravel();
                            }
                            // 결과가 다른 사슬의 블록이면(사암 → 모래 등) 그 사슬로 이어서 앞당긴다 (자동 앞당김 포함)
                            for (int hop = 0; hop < 4; hop++) {
                                int nextCode = BlockChains.lookup(result);
                                if (!isActive(nextCode, active) || (nextCode >> 8) == chain.index()) {
                                    break;
                                }
                                BlockChain nextChain = chains.get(nextCode >> 8);
                                if (nextChain.mode() == ChainMode.EXPOSED) {
                                    break;
                                }
                                int nextPos = nextCode & 0xFF;
                                int nextAdvanced = withChunkAdvance
                                        ? Math.max(nextPos + chunkAdvance(nextChain, si, doneStage),
                                        BlockChains.autoAdvance(nextChain, nextPos, si))
                                        : nextPos;
                                int nextTarget = Math.min(BlockChains.limit(nextChain),
                                        Math.max(nextAdvanced, nextChain.floor()[si]));
                                if (nextTarget <= nextPos) {
                                    break;
                                }
                                chain = nextChain;
                                result = nextChain.results()[nextTarget];
                            }
                            // 생성·로드 중에는 불을 놓지 않는다 (틱이 없어 꺼지지 않음): 불타는 사슬은 바로 비운다
                            if (result.getBlock() instanceof BaseFireBlock) {
                                result = Blocks.AIR.defaultBlockState();
                            }
                            // 얼음이 녹은 물도 즉시 증발 높이 위면 바로 증발한다. 그대로 두면 아래 물만 사라져 물 한 겹이 공중에 남는다
                            BlockState melted = worldY >= waterMinY ? WaterEvaporation.dried(result) : null;
                            if (melted != null) {
                                result = melted;
                            }
                            write(chunk, pos, result);
                            SupportCheck.changed(chunk, pos, false);
                            changed = true;
                        }
                    }
                }
            }
        }
        return anyChanged || changed;
    }

    /** 이 구간과 위아래 구간에 옆 블록을 드러낼 수 있는 블록(공기, 용암, 증발할 물)이 하나도 없는가. */
    private static boolean sealed(LevelChunkSection[] sections, int index) {
        for (int i = Math.max(0, index - 1); i <= Math.min(sections.length - 1, index + 1); i++) {
            if (sections[i].hasOnlyAir()) {
                return false;
            }
            // 팔레트에는 이미 사라진 블록이 남아 있을 수 있어 실제로 센다
            boolean[] opens = {false};
            sections[i].getStates().count((state, count) -> opens[0] |= count > 0 && (state.isAir()
                    || state.getFluidState().is(FluidTags.LAVA) || WaterEvaporation.dried(state) != null));
            if (opens[0]) {
                return false;
            }
        }
        return true;
    }

    /**
     * 이 단계의 새 청크 처리가 이 블록을 지우는지 (최근 메테오의 지표 높이용).
     * {@link #advance} 와 같은 사슬 계산이지만 노출·물·흐름 조건은 보지 않는다.
     * EXPOSED 사슬(암석·점토 등)은 남는 것으로 본다 (공기에 닿은 면만 변하므로).
     * 이미 처리된 블록(공기·남은 블록)에도 같은 답이 나오도록, 결과가 자기 자신인 블록은 남는 것으로 본다.
     */
    public static boolean removedInNewChunk(BlockState state, Stage stage, int y) {
        int si = stage.ordinal();
        int minY = BlockSampler.minY(stage);
        if (minY >= BlockSampler.OFF || y < minY) {
            return false;
        }
        if (BlockSampler.chunkBurns(stage) && BlockSampler.burnable(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state)) {
            return true;
        }
        int code = BlockChains.lookup(state);
        if (code == BlockChains.NONE) {
            return false;
        }
        List<BlockChain> chains = BlockChains.chains();
        BlockChain chain = chains.get(code >> 8);
        if (chain.mode() == ChainMode.EXPOSED) {
            return false;
        }
        int current = code & 0xFF;
        int advanced = Math.max(current + chain.chunkAdvance()[si], BlockChains.autoAdvance(chain, current, si));
        int target = Math.min(BlockChains.limit(chain), Math.max(advanced, chain.floor()[si]));
        if (target <= current) {
            return false;
        }
        BlockState result = chain.results()[target];
        for (int hop = 0; hop < 4; hop++) {
            int nextCode = BlockChains.lookup(result);
            if (nextCode == BlockChains.NONE || (nextCode >> 8) == chain.index()) {
                break;
            }
            BlockChain nextChain = chains.get(nextCode >> 8);
            if (nextChain.mode() == ChainMode.EXPOSED) {
                break;
            }
            int nextPos = nextCode & 0xFF;
            int nextAdvanced = Math.max(nextPos + nextChain.chunkAdvance()[si],
                    BlockChains.autoAdvance(nextChain, nextPos, si));
            int nextTarget = Math.min(BlockChains.limit(nextChain), Math.max(nextAdvanced, nextChain.floor()[si]));
            if (nextTarget <= nextPos) {
                break;
            }
            chain = nextChain;
            result = nextChain.results()[nextTarget];
        }
        return result.isAir() || result.getBlock() instanceof BaseFireBlock;
    }

    /**
     * 블록 하나를 쓴다. 생성 중(ProtoChunk)에는 그대로 setBlockState.
     * 로드 중(LevelChunk, 청크를 FULL 로 올리는 도중)에는 onPlace 없이 구간에 직접 쓴다: onPlace(물·용암)가 로드되지 않은
     * 이웃 청크를 읽으면, 그 청크를 기다리느라 서버 스레드가 영원히 멈춘다 (교착 상태, 스레드 덤프로 확인).
     * 대신 높이 지도를 갱신하고, 빛 재계산을 요청한다 (빛 엔진은 요청을 대기열에 넣는다).
     * 블록 엔티티가 있던 블록을 바꾸면 블록 엔티티를 먼저 지운다.
     */
    private static void write(ChunkAccess chunk, BlockPos pos, BlockState state) {
        // 블록 엔티티가 있던 블록(종 등)을 다른 블록으로 바꾸면 블록 엔티티도 지운다 (구간에 직접 쓰면 남기 때문)
        BlockState previous = chunk.getBlockState(pos);
        if (previous.hasBlockEntity() && !state.is(previous.getBlock())) {
            chunk.removeBlockEntity(pos);
        }
        if (!(chunk instanceof LevelChunk levelChunk)) {
            chunk.setBlockState(pos, state, false);
            return;
        }
        int y = pos.getY();
        LevelChunkSection section = levelChunk.getSection(levelChunk.getSectionIndex(y));
        int x = pos.getX() & 15;
        int z = pos.getZ() & 15;
        BlockState old = section.setBlockState(x, y & 15, z, state);
        if (old == state) {
            return;
        }
        for (Map.Entry<Heightmap.Types, Heightmap> entry : levelChunk.getHeightmaps()) {
            entry.getValue().update(x, y, z, state);
        }
        levelChunk.setUnsaved(true);
        levelChunk.getLevel().getChunkSource().getLightEngine().checkBlock(pos.immutable());
    }

    /**
     * 레시피로 만든 블록: 재료 블록과 같은 사슬 칸으로 보고, 재료 사슬의 앞당김 칸 수만큼 진행한다.
     * 녹는 사슬(EXPOSED)은 공기·용암에 닿은 것만, 재료가 그 칸에서 될 블록으로 (작은 블록은 공기).
     * 이끼 사슬(TOP)은 짝 블록(mossy_ 를 뺀 것)으로, 방향 등 상태는 유지.
     * 블록 엔티티가 있는 블록(화로 등)은 생성·로드 중에 직접 바꾸면 블록 엔티티가 남을 수 있어 건너뛴다 (나중에 틱 검사로 바뀜).
     */
    private static boolean advanceDerived(ChunkAccess chunk, BlockState state, int si, boolean[] active,
                                          boolean skyOnly, int waterMinY, int minX, int minZ, int x, int worldY,
                                          int z, BlockPos.MutableBlockPos pos, BlockPos.MutableBlockPos near,
                                          int doneStage) {
        DerivedBlock derived = BlockChains.derived(state);
        if (derived == null || state.hasBlockEntity()) {
            return false;
        }
        int code = BlockChains.lookup(derived.material().defaultBlockState());
        if (!isActive(code, active)) {
            return false;
        }
        BlockChain chain = BlockChains.chains().get(code >> 8);
        int current = code & 0xFF;
        int target = Math.min(BlockChains.limit(chain),
                Math.max(current + chunkAdvance(chain, si, doneStage),
                        BlockChains.autoAdvance(chain, current, si)));
        if (target <= current) {
            return false;
        }
        BlockState result;
        if (derived.counterpart() != null) {
            if (chain.mode() != ChainMode.TOP) {
                return false;
            }
            result = BlockSampler.withSameProperties(state, derived.counterpart());
        } else {
            if (chain.mode() != ChainMode.EXPOSED || !exposedInChunk(chunk, minX, minZ, x, worldY, z, skyOnly, waterMinY, near)) {
                return false;
            }
            if (derived.small()) {
                result = Blocks.AIR.defaultBlockState();
            } else {
                if (chain.meltAt() > 0 && target >= chain.meltAt()) {
                    target = BlockChains.capForFlow(chain, target,
                            lavaCouldFlowInChunk(chunk, minX, minZ, x, worldY, z, near));
                }
                if (target <= current) {
                    return false;
                }
                result = ThreadLocalRandom.current().nextDouble() < BlockChains.gravelShare(chain, current, target, si)
                        ? BlockChains.gravel() : chain.results()[target];
            }
        }
        pos.set(minX + x, worldY, minZ + z);
        write(chunk, pos, result);
        SupportCheck.changed(chunk, pos, false);
        return true;
    }

    /** 이번에 앞당길 칸 수: 이미 받은 단계가 있으면 그 단계의 칸 수를 뺀다. */
    private static int chunkAdvance(BlockChain chain, int si, int doneStage) {
        int advance = chain.chunkAdvance()[si];
        return doneStage < 0 ? advance : Math.max(0, advance - chain.chunkAdvance()[doneStage]);
    }

    /** 사슬 코드가 이번 호출에서 바뀔 수 있는 사슬인가. */
    private static boolean isActive(int code, boolean[] active) {
        if (code == BlockChains.NONE) {
            return false;
        }
        int index = code >> 8;
        return index < active.length && active[index];
    }

    /** 청크 안의 옆·아래 이웃 중 용암이 흘러 들어갈 칸이 있는가. */
    private static boolean lavaCouldFlowInChunk(ChunkAccess chunk, int minX, int minZ, int x, int y, int z,
                                                BlockPos.MutableBlockPos near) {
        for (Direction dir : Direction.values()) {
            if (dir == Direction.UP) {
                continue;
            }
            int nx = x + dir.getStepX();
            int ny = y + dir.getStepY();
            int nz = z + dir.getStepZ();
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < chunk.getMinBuildHeight()) {
                continue;
            }
            if (BlockChains.lavaCanEnter(chunk.getBlockState(near.set(minX + nx, ny, minZ + nz)))) {
                return true;
            }
        }
        return false;
    }

    /** 이번 처리에서 증발할 물이 든 블록인가 (즉시 증발 높이 이상). */
    private static boolean willDry(BlockState state, int y, int waterMinY) {
        return y >= waterMinY && WaterEvaporation.dried(state) != null;
    }

    /**
     * 청크 안의 6방향 이웃 중 물(물에 잠긴 블록 포함)이 있는가. 청크 경계 밖의 이웃은 보지 않는다.
     * 이번 처리에서 증발할 물(즉시 증발 높이 waterMinY 이상)은 아직 남아 있어도 없는 것으로 본다
     * (위에서 아래로 돌아서, 같은 높이·아래의 물은 아직 증발 전일 수 있다).
     */
    private static boolean waterInChunk(ChunkAccess chunk, int minX, int minZ, int x, int y, int z, int waterMinY,
                                        BlockPos.MutableBlockPos near) {
        for (Direction dir : Direction.values()) {
            int nx = x + dir.getStepX();
            int ny = y + dir.getStepY();
            int nz = z + dir.getStepZ();
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < chunk.getMinBuildHeight()
                    || ny >= chunk.getMaxBuildHeight()) {
                continue;
            }
            BlockState state = chunk.getBlockState(near.set(minX + nx, ny, minZ + nz));
            if (state.getFluidState().is(FluidTags.WATER) && !willDry(state, ny, waterMinY)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 청크 안의 이웃만 보고, 공기나 용암에 닿아 있는가. skyOnly 면 닿은 칸이 그 열의 지표(WORLD_SURFACE) 위여야 한다.
     * 생성 중에는 빛 정보가 없어서 하늘빛 대신 높이 지도를 쓴다. 청크 경계 밖의 이웃은 보지 않는다.
     * 이번 처리에서 증발해 공기가 될 물(즉시 증발 높이 waterMinY 이상)은 공기로 본다.
     */
    private static boolean exposedInChunk(ChunkAccess chunk, int minX, int minZ, int x, int y, int z, boolean skyOnly,
                                          int waterMinY, BlockPos.MutableBlockPos near) {
        for (Direction dir : Direction.values()) {
            int nx = x + dir.getStepX();
            int ny = y + dir.getStepY();
            int nz = z + dir.getStepZ();
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < chunk.getMinBuildHeight()
                    || ny >= chunk.getMaxBuildHeight()) {
                continue;
            }
            // 지표보다 아래 칸은 무엇이든 하늘에 드러나지 않는다: 블록을 읽지 않고 넘긴다 (땅속 블록 대부분)
            int top = skyOnly ? chunk.getHeight(Heightmap.Types.WORLD_SURFACE, nx, nz) : Integer.MIN_VALUE;
            if (ny < top) {
                continue;
            }
            BlockState state = chunk.getBlockState(near.set(minX + nx, ny, minZ + nz));
            boolean drying = false;
            if (!state.isAir() && !state.getFluidState().is(FluidTags.LAVA)) {
                BlockState dried = willDry(state, ny, waterMinY) ? WaterEvaporation.dried(state) : null;
                if (dried == null || !dried.isAir()) {
                    continue;
                }
                drying = true;
            }
            // 증발할 물은 아직 높이 지도에 들어 있으므로, 그 물이 열의 맨 위면 하늘에 드러난 것으로 본다
            if (skyOnly && !drying && ny == top) {
                continue;
            }
            return true;
        }
        return false;
    }
}