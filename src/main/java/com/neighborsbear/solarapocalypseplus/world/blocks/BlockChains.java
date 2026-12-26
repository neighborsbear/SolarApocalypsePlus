package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 현재 적용 중인 블록 사슬과, 블록 종류별 '어느 사슬의 몇 번 위치인가' 표.
 * 표는 설정이나 태그가 바뀔 때 모든 블록에 대해 미리 계산하고, 이후에는 읽기만 한다.
 * 그래서 월드 생성 작업 스레드에서도 안전하게 읽을 수 있다.
 */
public final class BlockChains {
    /** 어느 사슬에도 속하지 않음 */
    public static final int NONE = -1;

    private static final AtomicInteger VERSION = new AtomicInteger();
    private static volatile List<BlockChain> chains = List.of();
    private static volatile Reference2IntOpenHashMap<Block> table = emptyTable();
    /** 사슬 index 별: 녹는 사슬인가 (결과에 용암이나 마그마 블록이 있음) */
    private static volatile boolean[] melting = new boolean[0];
    /** 새 청크 자동 앞당김 기준 확률. 0 = 끔 */
    public static final double DEFAULT_CHUNK_ADVANCE_THRESHOLD = 0.1;
    private static volatile double chunkAdvanceThreshold = DEFAULT_CHUNK_ADVANCE_THRESHOLD;
    /** 레시피로 녹는 사슬 블록에서 만든 블록 표 (RecipeScan 이 서버 스레드에서 만들고, 이후 읽기만 한다) */
    private static volatile Reference2ObjectOpenHashMap<Block, DerivedBlock> derived = new Reference2ObjectOpenHashMap<>();
    private static volatile boolean rockMelting = true;
    private static volatile boolean[] meltSkyOnly = {true, true, true, true, true, false, false};
    public static final double[] DEFAULT_MELT_NEIGHBOR_BONUS = {1, 1, 1, 1, 1, 3, 3.5};
    private static volatile double[] meltNeighborBonus = DEFAULT_MELT_NEIGHBOR_BONUS.clone();
    /** SURFACE·TOP 사슬의 단계별 이웃 영향 배율 (유예, 1, 2, 3, 4, 라스트, 종말). 1 = 영향 없음 */
    public static final double[] DEFAULT_NEIGHBOR_BONUS = {1, 1.5, 2, 2, 2.5, 3, 3.5};
    private static volatile double[] neighborBonus = DEFAULT_NEIGHBOR_BONUS.clone();

    /** 자갈 갈림 기본값: 마그마가 되지 않은 조약돌이 자갈이 될 확률 (유예, 1, 2, 3, 4, 라스트, 종말) */
    public static final double[] DEFAULT_GRAVEL_CHANCE = {0, 0, 0, 0.05, 0.05, 0.6, 1.0};
    /** 자갈 갈림이 있는 사슬: 돌 사슬 7개 */
    public static final List<String> DEFAULT_GRAVEL_CHAINS =
            List.of("rock", "granite", "diorite", "andesite", "deepslate", "basalt", "tuff");
    private static volatile double[] gravelChance = DEFAULT_GRAVEL_CHANCE.clone();
    private static volatile Set<String> gravelChains = Set.copyOf(DEFAULT_GRAVEL_CHAINS);
    private static volatile BlockState gravel = Blocks.GRAVEL.defaultBlockState();

    /** 이 태그의 블록은 6방향 이웃에 물이 있으면 사슬이 진행하지 않는다 (기본: 점토) */
    public static final TagKey<Block> NEEDS_DRY = TagKey.create(Registries.BLOCK,
            SolarApocalypsePlus.id("heat/needs_dry"));

    private BlockChains() {
    }

    public static void configure(List<BlockChain> newChains) {
        chains = List.copyOf(newChains);
        rebuild();
    }

    /** 암석 용융 설정. melting 이 꺼지면 용암으로 가는 칸에서 멈춘다. skyOnly[단계] = 하늘빛 드는 면만 진행. */
    public static void configureMelting(boolean melting, boolean[] skyOnly) {
        rockMelting = melting;
        meltSkyOnly = skyOnly.clone();
    }

    /** 단계별 이웃 영향 배율 (마그마·용암 옆의 암석이 더 빨리 녹는다). */
    public static void configureNeighborBonus(double[] bonus) {
        meltNeighborBonus = bonus.clone();
    }

    /** 자갈 갈림 설정: 단계별 확률, 갈림이 있는 사슬 id, 자갈 대신 놓을 블록. */
    public static void configureGravel(double[] chance, List<String> chainIds, BlockState result) {
        gravelChance = chance.clone();
        gravelChains = Set.copyOf(chainIds);
        gravel = result;
    }

    /**
     * chain 의 current 칸이 자갈 갈림 칸인가: 갈림이 있는 사슬이고 다음 칸이 마그마 블록 (조약돌 칸).
     * 마그마 확률은 그대로 두고, 마그마가 되지 않으면 따로 자갈 확률을 굴린다. 어느 스레드에서도 호출 가능.
     */
    public static boolean gravelBranch(BlockChain chain, int current) {
        return current < chain.last() && chain.results()[current + 1].is(Blocks.MAGMA_BLOCK)
                && gravelChains.contains(chain.id());
    }

    public static double gravelChance(int stage) {
        return gravelChance[stage];
    }

    public static BlockState gravel() {
        return gravel;
    }

    /**
     * 새 청크 앞당김에서 current 에서 target 으로 가며 갈림 칸을 지나면, 그때 자갈이 될 몫.
     * 틱 검사와 같은 비율: 자갈 확률 × (1 - 마그마 확률) / (마그마 확률 + 그것). 지나지 않으면 0.
     */
    public static double gravelShare(BlockChain chain, int current, int target, int stage) {
        for (int p = current; p < target; p++) {
            if (gravelBranch(chain, p)) {
                double magma = Math.min(1, chain.step()[stage][p]);
                double branch = gravelChance[stage] * (1 - magma);
                return magma + branch <= 0 ? 0 : branch / (magma + branch);
            }
        }
        return 0;
    }

    public static double meltNeighborBonus(int stage) {
        return meltNeighborBonus[stage];
    }

    /** SURFACE·TOP 사슬의 단계별 이웃 영향 배율 (옆에 같은 사슬의 더 뒤 칸 블록이 있으면 곱한다). */
    public static void configureSurfaceNeighborBonus(double[] bonus) {
        neighborBonus = bonus.clone();
    }

    public static double neighborBonus(int stage) {
        return neighborBonus[stage];
    }

    /** 새 청크 자동 앞당김 기준 확률 (0 = 끔). */
    public static void configureChunkAdvanceThreshold(double threshold) {
        chunkAdvanceThreshold = threshold;
    }

    /**
     * 새 청크 자동 앞당김: current 부터, 이 단계의 진행 확률이 기준값 이상인 칸을 연달아 진행한 위치.
     * 기준값이 0 이면 current. 어느 스레드에서도 호출 가능.
     */
    public static int autoAdvance(BlockChain chain, int current, int stage) {
        double threshold = chunkAdvanceThreshold;
        if (threshold <= 0) {
            return current;
        }
        double[] steps = chain.step()[stage];
        int pos = current;
        while (pos < chain.last() && pos < steps.length && steps[pos] >= threshold) {
            pos++;
        }
        return pos;
    }

    /** 이 단계에서 자동 앞당김으로 진행할 칸이 하나라도 있는 사슬인가. */
    public static boolean anyAutoAdvance(BlockChain chain, int stage) {
        double threshold = chunkAdvanceThreshold;
        if (threshold <= 0) {
            return false;
        }
        for (double step : chain.step()[stage]) {
            if (step >= threshold) {
                return true;
            }
        }
        return false;
    }

    /** 이 단계에서 EXPOSED 사슬이 하늘빛 드는 면만 진행하는가. */
    public static boolean meltSkyOnly(int stage) {
        return meltSkyOnly[stage];
    }

    /** 사슬이 갈 수 있는 마지막 위치. rockMelting 이 꺼져 있으면 용암 바로 앞. 어느 스레드에서도 호출 가능. */
    public static int limit(BlockChain chain) {
        return !rockMelting && chain.meltAt() > 0 ? chain.meltAt() - 1 : chain.last();
    }

    /** 용암이 흘러 들어갈 수 있는 칸인가: 대체 가능한 블록(공기·풀·불·물 등)이고 용암이 아니다. */
    public static boolean lavaCanEnter(BlockState state) {
        return state.canBeReplaced() && !state.getFluidState().is(FluidTags.LAVA);
    }

    /**
     * 용암이 되면 안 되는 위치면 target 을 용암 바로 앞으로 낮춘다.
     * open = 옆이나 아래에 용암이 흘러 나갈 칸이 있는가 (흐르는 용암이 생기지 않게, 물 증발의 증기와 같은 목적).
     */
    public static int capForFlow(BlockChain chain, int target, boolean open) {
        return open && chain.meltAt() > 0 && target >= chain.meltAt() ? chain.meltAt() - 1 : target;
    }

    public static List<BlockChain> chains() {
        return chains;
    }

    /** 모든 블록에 대해 사슬 위치를 다시 계산한다. 설정 적용 시, 태그가 다시 로드될 때 호출. */
    public static void rebuild() {
        List<BlockChain> current = chains;
        Reference2IntOpenHashMap<Block> next = emptyTable();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            search:
            for (BlockChain chain : current) {
                for (int pos = 0; pos < chain.last(); pos++) {
                    if (state.is(chain.tags()[pos])) {
                        next.put(block, (chain.index() << 8) | pos);
                        break search;
                    }
                }
            }
        }
        table = next;

        int size = 0;
        for (BlockChain chain : current) {
            size = Math.max(size, chain.index() + 1);
        }
        boolean[] meltingNext = new boolean[size];
        for (BlockChain chain : current) {
            boolean melts = chain.meltAt() >= 0;
            for (BlockState result : chain.results()) {
                if (result.is(Blocks.MAGMA_BLOCK)) {
                    melts = true;
                }
            }
            meltingNext[chain.index()] = melts;
        }
        melting = meltingNext;
        VERSION.incrementAndGet();
    }

    /** 사슬·블록 표가 바뀔 때마다 오르는 번호. 이 표로 계산한 결과를 기억해 두는 곳에서 쓴다. 어느 스레드에서도 호출 가능. */
    public static int version() {
        return VERSION.get();
    }

    /** 녹는 사슬(결과에 용암이나 마그마 블록이 있는 사슬)이 아닌 사슬의 블록이면 true. 어느 스레드에서도 호출 가능. */
    public static boolean inNonMeltingChain(BlockState state) {
        int found = lookup(state);
        if (found == NONE) {
            return false;
        }
        int index = found >> 8;
        boolean[] current = melting;
        return index < current.length && !current[index];
    }

    /** 레시피로 만든 블록 표를 바꾼다. */
    public static void configureDerived(Map<Block, DerivedBlock> map) {
        derived = new Reference2ObjectOpenHashMap<>(map);
        VERSION.incrementAndGet();
    }

    /** 레시피로 녹는 사슬 블록에서 만든 블록이면 그 정보, 아니면 null. 어느 스레드에서도 호출 가능. */
    public static DerivedBlock derived(BlockState state) {
        return derived.get(state.getBlock());
    }

    /** (사슬 index << 8) | 위치, 또는 NONE. 어느 스레드에서도 호출 가능. */
    public static int lookup(BlockState state) {
        return table.getInt(state.getBlock());
    }

    private static Reference2IntOpenHashMap<Block> emptyTable() {
        Reference2IntOpenHashMap<Block> map = new Reference2IntOpenHashMap<>();
        map.defaultReturnValue(NONE);
        return map;
    }
}