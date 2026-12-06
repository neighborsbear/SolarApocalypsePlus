package com.neighborsbear.solarapocalypseplus.world.blocks;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** 현재 적용 중인 블록 사슬과, 블록 종류별 '어느 사슬의 몇 번 위치인가' 캐시. */
public final class BlockChains {
    /** 어느 사슬에도 속하지 않음 */
    public static final int NONE = -1;
    private static final int UNKNOWN = -2;

    private static volatile List<BlockChain> chains = List.of();
    private static volatile Object2IntOpenHashMap<Block> cache = newCache();

    private BlockChains() {
    }

    public static void configure(List<BlockChain> newChains) {
        chains = List.copyOf(newChains);
        clearCache();
    }

    public static List<BlockChain> chains() {
        return chains;
    }

    /** 태그가 다시 로드되면 호출. */
    public static void clearCache() {
        cache = newCache();
    }

    /** (사슬 index << 8) | 위치, 또는 NONE. 블록 종류별로 한 번만 계산한다. 서버 스레드에서만 호출. */
    public static int lookup(BlockState state) {
        Object2IntOpenHashMap<Block> current = cache;
        Block block = state.getBlock();
        int code = current.getInt(block);
        if (code == UNKNOWN) {
            code = NONE;
            search:
            for (BlockChain chain : chains) {
                for (int pos = 0; pos < chain.last(); pos++) {
                    if (state.is(chain.tags()[pos])) {
                        code = (chain.index() << 8) | pos;
                        break search;
                    }
                }
            }
            current.put(block, code);
        }
        return code;
    }

    private static Object2IntOpenHashMap<Block> newCache() {
        Object2IntOpenHashMap<Block> map = new Object2IntOpenHashMap<>();
        map.defaultReturnValue(UNKNOWN);
        return map;
    }
}