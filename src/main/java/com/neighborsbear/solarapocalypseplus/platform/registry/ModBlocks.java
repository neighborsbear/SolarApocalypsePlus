package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.block.AshBlock;
import com.neighborsbear.solarapocalypseplus.world.block.CrushedDirtBlock;
import com.neighborsbear.solarapocalypseplus.world.block.SteamBlock;
import com.neighborsbear.solarapocalypseplus.world.block.WitheredLeavesBlock;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, SolarApocalypsePlus.MODID);

    public static final RegistryObject<Block> CRUSHED_DIRT = BLOCKS.register("crushed_dirt", CrushedDirtBlock::new);
    public static final RegistryObject<Block> ASH = BLOCKS.register("ash", AshBlock::new);
    public static final RegistryObject<Block> WITHERED_LEAVES = BLOCKS.register("withered_leaves", WitheredLeavesBlock::new);
    /** 증기: 물이 증발한 자리의 보이지 않는 블록. 아이템 없음 */
    public static final RegistryObject<Block> STEAM = BLOCKS.register("steam", SteamBlock::new);

    private ModBlocks() {
    }
}