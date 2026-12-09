package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;

/**
 * 현재 적용 중인 블록 사슬과, 블록 종류별 '어느 사슬의 몇 번 위치인가' 표.
 * 표는 설정이나 태그가 바뀔 때 모든 블록에 대해 미리 계산하고, 이후에는 읽기만 한다.
 * 그래서 월드 생성 작업 스레드에서도 안전하게 읽을 수 있다.
 */
public final class BlockChains {
    /** 어느 사슬에도 속하지 않음 */
    public static final int NONE = -1;

    private static volatile List<BlockChain> chains = List.of();
    private static volatile Reference2IntOpenHashMap<Block> table = emptyTable();
    /** 레시피로 녹는 사슬 블록에서 만든 블록 표 (RecipeScan 이 서버 스레드에서 만들고, 이후 읽기만 한다) */
    private static volatile Reference2ObjectOpenHashMap<Block, DerivedBlock> derived = new Reference2ObjectOpenHashMap<>();
    private static volatile boolean rockMelting = true;
    private static volatile boolean[] meltSkyOnly = {true, true, true, true, true, false, false};
    public static final double[] DEFAULT_MELT_NEIGHBOR_BONUS = {1, 1, 1, 1, 1, 3, 3.5};
    private static volatile double[] meltNeighborBonus = DEFAULT_MELT_NEIGHBOR_BONUS.clone();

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

    public static double meltNeighborBonus(int stage) {
        return meltNeighborBonus[stage];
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
    }

    /** 레시피로 만든 블록 표를 바꾼다. */
    public static void configureDerived(Map<Block, DerivedBlock> map) {
        derived = new Reference2ObjectOpenHashMap<>(map);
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