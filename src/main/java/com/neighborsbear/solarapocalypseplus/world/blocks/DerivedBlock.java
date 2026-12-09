package com.neighborsbear.solarapocalypseplus.world.blocks;

import net.minecraft.world.level.block.Block;

/**
 * 레시피로 사슬 블록에서 만든 블록 (14-4). 재료 블록과 같은 사슬 칸에 있는 것으로 보고, 같은 확률로 진행한다.
 * material = 재료가 된 사슬 블록. 사슬 번호 대신 블록을 저장해, 설정으로 사슬이 바뀌어도 그때의 위치를 다시 찾는다.
 * - 녹는 사슬(EXPOSED): 재료 블록이 다음에 될 블록으로 바뀐다 (조약돌 계단·화로 → 마그마, 돌 계단 → 조약돌).
 *   small 이면(버튼·발판) 사라진다.
 * - 이끼 사슬(TOP, 이끼 낀 조약돌 등): counterpart(이름에서 mossy_ 를 뺀 블록)로 바뀐다. 방향 등 상태는 유지.
 *   counterpart 는 이끼 사슬일 때만 있다 (그 밖에는 null).
 */
public record DerivedBlock(Block material, boolean small, Block counterpart) {
}
