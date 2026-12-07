package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.ChainMode;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 설정에서 만들어진, 실제 적용 중인 사슬 하나.
 * tags[i] = i번 위치에 해당하는 블록 태그, results[i] = i번 위치로 바뀔 때 놓을 블록.
 * 단계별 배열(floor, step, jump, chunkAdvance, columns)은 Stage.ordinal() 로 꺼낸다.
 * dropItems 면 마지막 위치(소멸)로 갈 때 아이템을 떨어뜨리며 부순다.
 * waterMultiplier > 0 이면 하늘빛 드는 물에 닿아도 진행하고, 그때 확률에 이 배율을 곱한다.
 * meltAt = 결과가 용암인 첫 위치 (-1 = 없음). rockMelting 이 꺼지면 그 앞에서 멈춘다.
 */
public record BlockChain(
        int index,
        String id,
        ChainMode mode,
        TagKey<Block>[] tags,
        BlockState[] results,
        int[] floor,
        double[][] step,
        double[] jump,
        int[] chunkAdvance,
        int[] columns,
        boolean dropItems,
        double waterMultiplier,
        int meltAt
) {
    /** 마지막 위치 번호 */
    public int last() {
        return results.length - 1;
    }
}