package com.neighborsbear.solarapocalypseplus.world.gen;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChain;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockChains;
import com.neighborsbear.solarapocalypseplus.world.blocks.BlockSampler;
import com.neighborsbear.solarapocalypseplus.world.blocks.WaterEvaporation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 먼 거리 미리보기에서 되살린, 월드에는 없는 청크 (44-3). 새 청크 처리를 받은 뒤 다시 미리보기 자료가 된다.
 * 월드의 같은 위치에 영향을 주면 안 되므로 받침 검사(SupportCheck)와 산호 예약에서 빠진다.
 */
public final class PreviewChunk extends ProtoChunk {
    /** 겉흙 두께가 저장된 열이 근처에 하나도 없을 때의 두께 (맨 위 블록 포함). 그 아래는 돌. */
    private static final int SOIL_DEPTH = 4;
    /** 겉흙이 유난히 두꺼운 열을 가릴 때 둘레로 이만큼까지 견준다. */
    private static final int SOIL_REACH = 12;
    /** 겉흙이 둘레의 중앙값보다 이만큼 넘게 두꺼운 열은 짐작에 쓰지 않는다. */
    private static final int SOIL_VARIATION = 2;
    /** 비치는 블록(잎 등)이 세로로 이어질 수 있는 최대 두께. 더 두꺼우면 가려진 땅까지 이어 적힌 것. */
    private static final int MAX_THICKNESS = 16;

    /** 열마다 [x * 16 + z] 겉흙 두께 (맨 위 블록 포함). */
    private final int[] soilDepths;

    /** 세로로 이어진 같은 블록 (bottom 이상 top 미만, 월드 좌표). */
    public record Run(int bottom, int top, BlockState state, Holder<Biome> biome) {
    }

    /**
     * @param columns    [x * 16 + z] 마다 위에서 아래 순서의 블록. 비어 있는 열이 없어야 한다.
     * @param soilDepths 열마다 겉흙 두께 ({@link #soilDepths(int[], int)})
     */
    public PreviewChunk(ChunkPos pos, LevelHeightAccessor height, Registry<Biome> biomes, List<Run>[] columns,
                        int[] soilDepths) {
        super(pos, UpgradeData.EMPTY, height, biomes, null);
        // 높이 지도 네 가지를 블록을 쓸 때 갱신하는 단계 (빛 단계 전)
        setPersistedStatus(ChunkStatus.FEATURES);
        this.soilDepths = soilDepths;
        for (int i = 0; i < columns.length; i++) {
            for (Run run : columns[i]) {
                fill(i >> 4, i & 15, run.bottom(), run.top(), run.state());
            }
        }
        for (int i = 0; i < columns.length; i++) {
            for (Run run : columns[i]) {
                restoreGround(i >> 4, i & 15, run);
            }
        }
        for (int i = 0; i < columns.length; i++) {
            for (Run run : columns[i]) {
                restoreHidden(i >> 4, i & 15, run);
            }
        }
        fillBiomesFromNoise((x, y, z, sampler) -> biomeAt(columns[(x & 3) * 4 * 16 + (z & 3) * 4], y * 4),
                Climate.empty());
        Heightmap.primeHeightmaps(this, ChunkStatus.FEATURES.heightmapsAfter());
    }

    /** 이 단계의 새 청크 처리가 바꿀 것이 있는가 (유예 등은 없음). */
    public static boolean changes(Stage stage) {
        return Math.min(BlockSampler.minY(stage), WaterEvaporation.instantMinY(stage.ordinal())) < BlockSampler.OFF;
    }

    /** 지금 단계의 새 청크 처리를 한다. 바뀐 것이 없으면 false. */
    public boolean advance(Stage stage, int doneStage) {
        return ApocalypseTerrainFeature.advance(null, this, stage, true, true, doneStage);
    }

    /**
     * 이 열의 블록을 위에서 아래로, 빈틈없이 (공기 포함).
     *
     * @param original 만들 때 쓴 같은 열 (바이옴을 그대로 쓴다)
     */
    public List<Run> runs(int x, int z, List<Run> original) {
        List<Run> runs = new ArrayList<>();
        int top = getMaxBuildHeight();
        BlockState state = null;
        Holder<Biome> biome = null;
        for (int y = top - 1; y >= getMinBuildHeight(); y--) {
            if ((y & 15) == 15 && state != null && state.isAir() && getSection(getSectionIndex(y)).hasOnlyAir()) {
                y -= 15;
                continue;
            }
            BlockState here = getSection(getSectionIndex(y)).getBlockState(x, y & 15, z);
            Holder<Biome> biomeHere = biomeAt(original, y);
            if (here != state || biomeHere != biome) {
                if (state != null) {
                    runs.add(new Run(y + 1, top, state, biome));
                }
                top = y + 1;
                state = here;
                biome = biomeHere;
            }
        }
        runs.add(new Run(getMinBuildHeight(), top, state, biome));
        return runs;
    }

    private void fill(int x, int z, int bottom, int top, BlockState state) {
        if (state.isAir()) {
            return;
        }
        for (int y = Math.max(bottom, getMinBuildHeight()); y < Math.min(top, getMaxBuildHeight()); y++) {
            getSection(getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
        }
    }

    /**
     * 미리보기는 사방이 막힌 블록을 저장하지 않고 바로 위 블록이 이어진 것으로 적는다 (잔디 밑이 바닥까지 잔디).
     * 그대로 두면 잔디가 사라질 때 땅 전체가 사라지므로, 보이는 곳보다 아래는 겉흙 몇 칸과 돌로 되돌린다.
     * 원래 단단한 블록(암석 사슬이거나 변하지 않는 블록)은 그대로 둔다.
     */
    private void restoreHidden(int x, int z, Run run) {
        BlockState state = run.state();
        if (run.top() - run.bottom() <= 1 || !opaque(state) || !wearsAway(state)) {
            return;
        }
        // 물에 뜬 얼음(빙산)은 속까지 얼음이다
        if (state.is(BlockTags.ICE) && floats(x, run.bottom() - 1, z)) {
            return;
        }
        // 이 블록들 중 옆이 트여 보이는 가장 낮은 곳. 없으면 맨 위만 보이는 것으로 본다.
        int visible = run.top() - 1;
        for (int y = Math.max(run.bottom(), getMinBuildHeight()); y < visible; y++) {
            if (open(x - 1, y, z) || open(x + 1, y, z) || open(x, y, z - 1) || open(x, y, z + 1)) {
                visible = y;
            }
        }
        boolean log = state.is(BlockTags.LOGS);
        BlockState soil = log ? Blocks.DIRT.defaultBlockState() : state;
        int surface = log ? visible : soilTop(x, run.top(), z);
        int soilBottom = Math.max(Math.min(visible, surface - soilDepths[x * 16 + z]), run.bottom());
        fill(x, z, soilBottom, visible, soil);
        fill(x, z, Math.max(run.bottom(), 0), soilBottom, Blocks.STONE.defaultBlockState());
        fill(x, z, run.bottom(), Math.min(soilBottom, 0), Blocks.DEEPSLATE.defaultBlockState());
    }

    /**
     * 눈·잎처럼 비치는 블록도 그 아래 가려진 땅까지 이어진 것으로 적혀 있다 (눈이 월드 바닥까지).
     * 그대로 두면 눈이 녹을 때 바닥까지 뚫리므로 땅을 되살린다. 눈은 맨 위 한 칸만 눈이고,
     * 나머지는 나무보다 두꺼울 때만 옆 땅의 높이부터(모르면 맨 위에서 나무 두께만큼 아래부터) 땅으로 본다.
     */
    private void restoreGround(int x, int z, Run run) {
        BlockState state = run.state();
        if (state.isAir() || !state.getFluidState().isEmpty() || opaque(state)) {
            return;
        }
        int ground;
        if (state.getBlock() instanceof SnowLayerBlock) {
            ground = run.top() - 1;
        } else if (run.top() - run.bottom() > MAX_THICKNESS) {
            ground = run.top() - MAX_THICKNESS;
            for (int y = run.top() - 1; y > ground; y--) {
                if (solid(x - 1, y, z) || solid(x + 1, y, z) || solid(x, y, z - 1) || solid(x, y, z + 1)) {
                    ground = y + 1;
                }
            }
        } else {
            return;
        }
        int soilBottom = Math.max(ground - soilDepths[x * 16 + z], run.bottom());
        fill(x, z, soilBottom, ground, Blocks.DIRT.defaultBlockState());
        fill(x, z, Math.max(run.bottom(), 0), soilBottom, Blocks.STONE.defaultBlockState());
        fill(x, z, run.bottom(), Math.min(soilBottom, 0), Blocks.DEEPSLATE.defaultBlockState());
    }

    /** 바로 위로 이어진 겉흙의 맨 위 (top 이 이미 맨 위면 그대로). */
    private int soilTop(int x, int top, int z) {
        while (top < getMaxBuildHeight() && isSoil(getSection(getSectionIndex(top)).getBlockState(x, top & 15, z))) {
            top++;
        }
        return top;
    }

    /**
     * 구역의 열마다 겉흙 두께 (맨 위 블록 포함). 미리보기는 옆 자료가 없던 열만 땅속까지 저장하므로,
     * 나머지 열은 가까운 저장된 두께들의 중앙값으로 한다 (가까울수록 크게 친다. 평균은 튀는 열 하나에 끌려간다).
     * 한 값으로 정하면 단계가 올라 흙이 사라질 때 두께가 저장된 가장자리만 높이가 달라 청크마다 격자가 보인다.
     *
     * @param stored 열 [x * width + z] 마다 {@link #storedSoilDepth}, 모르면 0
     */
    public static int[] soilDepths(int[] stored, int width) {
        int[] known = new int[stored.length];
        int count = 0;
        for (int i = 0; i < stored.length; i++) {
            // 땅속 흙·자갈 덩어리가 낀 열은 그 열만 깊다: 가려진 열까지 번지지 않게 뺀다
            if (stored[i] > 0 && stored[i] <= usualDepth(stored, width, i) + SOIL_VARIATION) {
                known[count++] = i;
            }
        }
        int[] depths = stored.clone();
        double[] weights = new double[MAX_THICKNESS + 1];
        for (int i = 0; i < stored.length; i++) {
            if (stored[i] > 0) {
                continue;
            }
            // 땅속까지 저장된 열은 구역 테두리에만 있을 때가 많다. 거리를 제한하면 안쪽에 턱이 진다
            Arrays.fill(weights, 0);
            for (int k = 0; k < count; k++) {
                int x = known[k] / width - i / width;
                int z = known[k] % width - i % width;
                weights[stored[known[k]]] += 1.0 / (x * x + z * z);
            }
            depths[i] = median(weights);
        }
        return depths;
    }

    /** 둘레 {@link #SOIL_REACH} 칸 안에 저장된 두께들의 중앙값. */
    private static int usualDepth(int[] stored, int width, int index) {
        int x = index / width;
        int z = index % width;
        double[] weights = new double[MAX_THICKNESS + 1];
        for (int nearX = Math.max(0, x - SOIL_REACH); nearX <= Math.min(width - 1, x + SOIL_REACH); nearX++) {
            for (int nearZ = Math.max(0, z - SOIL_REACH); nearZ <= Math.min(width - 1, z + SOIL_REACH); nearZ++) {
                int depth = stored[nearX * width + nearZ];
                if (depth > 0) {
                    weights[depth]++;
                }
            }
        }
        return median(weights);
    }

    /** 두께마다의 무게로 구한 중앙값. 무게가 없으면 {@link #SOIL_DEPTH}. */
    private static int median(double[] weights) {
        double total = 0;
        for (double weight : weights) {
            total += weight;
        }
        double sum = 0;
        for (int depth = 1; depth < weights.length && total > 0; depth++) {
            sum += weights[depth];
            if (sum * 2 >= total) {
                return depth;
            }
        }
        return SOIL_DEPTH;
    }

    /** 이 열에 저장된 지표의 겉흙 두께 (최대 {@link #MAX_THICKNESS}). 가려져 저장되지 않았거나 겉흙이 없으면 0. */
    public static int storedSoilDepth(List<Run> column) {
        int top = 0;
        int bottom = 0;
        boolean found = false;
        for (Run run : column) {
            BlockState state = run.state();
            if (found && run.top() == bottom && !isSoil(state)) {
                // 단단한 땅에 닿았다. 그 밖(동굴 등)이면 두께를 알 수 없다
                return opaque(state) && top - bottom <= MAX_THICKNESS ? top - bottom : 0;
            }
            if (!isSoil(state)) {
                if (opaque(state) && !state.is(BlockTags.LOGS)) {
                    return 0;
                }
                continue;
            }
            if (run.top() - run.bottom() > MAX_THICKNESS) {
                return 0;
            }
            if (!found) {
                found = true;
                top = run.top();
            }
            bottom = run.bottom();
        }
        return 0;
    }

    /**
     * 가려진 블록까지 그대로 저장된 열인가: 사방이 막힌 층이 아직 남아 있으면 그렇다.
     * 가려진 블록이 지워진 열은 동굴 등에 드러난 층까지 위 블록이 이어진 것으로 적혀 두께를 알 수 없다.
     *
     * @param sides 옆 네 열, 모르는 열은 null
     */
    public static boolean keepsHidden(List<Run> column, List<List<Run>> sides) {
        for (int i = 1; i < column.size() - 1; i++) {
            Run run = column.get(i);
            if (opaque(run.state()) && opaque(column.get(i - 1).state()) && opaque(column.get(i + 1).state())
                    && sides.stream().allMatch(side -> side != null && covers(side, run))) {
                return true;
            }
        }
        return false;
    }

    /** 옆 열이 이 층의 높이 전체를 막는가. */
    private static boolean covers(List<Run> side, Run layer) {
        for (Run run : side) {
            if (run.top() > layer.bottom() && run.bottom() < layer.top() && !opaque(run.state())) {
                return false;
            }
        }
        return true;
    }

    /** 단계가 오르면 사라지는 땅 (원목과 얼음은 아니다). */
    private static boolean isSoil(BlockState state) {
        return opaque(state) && !state.is(BlockTags.LOGS) && !state.is(BlockTags.ICE) && wearsAway(state);
    }

    /** 청크 안의 옆 칸이 꽉 찬 블록인가. */
    private boolean solid(int x, int y, int z) {
        return x >= 0 && x < 16 && z >= 0 && z < 16
                && opaque(getSection(getSectionIndex(y)).getBlockState(x, y & 15, z));
    }

    /** 여기서부터 아래로 이어진 얼음 밑이 물인가. */
    private boolean floats(int x, int y, int z) {
        for (; y >= getMinBuildHeight(); y--) {
            BlockState state = getSection(getSectionIndex(y)).getBlockState(x, y & 15, z);
            if (!state.is(BlockTags.ICE)) {
                return !state.getFluidState().isEmpty();
            }
        }
        return false;
    }

    /** 청크 안의 옆 칸이 비쳐 보이는가. 청크 밖은 막힌 것으로 본다. */
    private boolean open(int x, int y, int z) {
        return x >= 0 && x < 16 && z >= 0 && z < 16
                && !opaque(getSection(getSectionIndex(y)).getBlockState(x, y & 15, z));
    }

    private static boolean opaque(BlockState state) {
        return state.isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    /** 단계가 오르면 사라질 수 있는 블록인가. 암석은 녹아도 자리에 남지만, 점토·테라코타는 끝에 사라진다. */
    private static boolean wearsAway(BlockState state) {
        if (state.is(BlockTags.LOGS)) {
            return true;
        }
        int code = BlockChains.lookup(state);
        if (code == BlockChains.NONE) {
            return false;
        }
        BlockChain chain = BlockChains.chains().get(code >> 8);
        return chain.mode() != ChainMode.EXPOSED || chain.results()[chain.results().length - 1].isAir();
    }

    private static Holder<Biome> biomeAt(List<Run> column, int y) {
        for (Run run : column) {
            if (y >= run.bottom()) {
                return run.biome();
            }
        }
        return column.get(column.size() - 1).biome();
    }
}
