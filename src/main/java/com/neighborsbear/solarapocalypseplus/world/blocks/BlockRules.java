package com.neighborsbear.solarapocalypseplus.world.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 현재 적용 중인 블록 규칙과, 블록 종류별 '해당 규칙' 캐시. */
public final class BlockRules {
    private static final int[] NONE = new int[0];

    private static volatile List<BlockRule> rules = List.of();
    private static volatile Map<Block, int[]> cache = new HashMap<>();

    private BlockRules() {
    }

    public static void configure(List<BlockRule> newRules) {
        rules = List.copyOf(newRules);
        clearCache();
    }

    public static List<BlockRule> rules() {
        return rules;
    }

    /** 태그가 다시 로드되면 호출. */
    public static void clearCache() {
        cache = new HashMap<>();
    }

    /** 이 블록에 해당하는 규칙들의 index. 블록 종류별로 한 번만 계산한다. 서버 스레드에서만 호출. */
    public static int[] rulesFor(BlockState state) {
        Map<Block, int[]> current = cache;
        Block block = state.getBlock();
        int[] found = current.get(block);
        if (found == null) {
            List<BlockRule> list = rules;
            int[] temp = new int[list.size()];
            int count = 0;
            for (BlockRule rule : list) {
                if (state.is(rule.tag())) {
                    temp[count++] = rule.index();
                }
            }
            found = count == 0 ? NONE : Arrays.copyOf(temp, count);
            current.put(block, found);
        }
        return found;
    }
}