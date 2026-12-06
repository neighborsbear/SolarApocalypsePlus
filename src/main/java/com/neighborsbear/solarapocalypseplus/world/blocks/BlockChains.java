package com.neighborsbear.solarapocalypseplus.world.blocks;

import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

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

    private BlockChains() {
    }

    public static void configure(List<BlockChain> newChains) {
        chains = List.copyOf(newChains);
        rebuild();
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