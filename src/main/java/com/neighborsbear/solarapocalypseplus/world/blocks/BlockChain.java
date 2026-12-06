package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * config 와 태그로 완성된 블록 사슬. 단계별 배열은 Stage.ordinal() 로 꺼낸다.
 * tags[i] = 위치 i 의 대상 블록 (i = 0 ~ last-1), results[i] = 위치 i 로 바뀔 때의 블록.
 */
public record BlockChain(int index, String id, ChainMode mode, TagKey<Block>[] tags, BlockState[] results,
                         int[] floor, double[] step, double[] jump, double[] finalStep,
                         int[] chunkAdvance, int[] columns) {

    public int last() {
        return results.length - 1;
    }
}