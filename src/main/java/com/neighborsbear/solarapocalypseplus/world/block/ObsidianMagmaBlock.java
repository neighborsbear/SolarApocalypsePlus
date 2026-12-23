package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.material.MapColor;

/**
 * 흑요석 마그마 블록: 흑요석이 녹기 직전의 균열 상태. 마그마 블록처럼 밟으면 뜨겁고 빛난다.
 * 마그마 블록보다 단단하다 (흑요석의 절반).
 */
public class ObsidianMagmaBlock extends MagmaBlock {
    public ObsidianMagmaBlock() {
        super(Properties.ofLegacyCopy(Blocks.MAGMA_BLOCK)
                .mapColor(MapColor.COLOR_BLACK)
                .strength(25.0F, 600.0F));
    }
}
