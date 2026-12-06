package com.neighborsbear.solarapocalypseplus.world.blocks;

import com.neighborsbear.solarapocalypseplus.core.RuleCondition;
import com.neighborsbear.solarapocalypseplus.core.RuleTiming;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** config 와 태그로 완성된 블록 규칙. index 는 BlockRules 목록에서의 위치. */
public record BlockRule(int index, String id, TagKey<Block> tag, BlockState result,
                        RuleCondition condition, RuleTiming timing) {
}