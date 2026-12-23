package com.neighborsbear.solarapocalypseplus.platform.registry;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import com.neighborsbear.solarapocalypseplus.world.gen.OldMeteorPiece;
import com.neighborsbear.solarapocalypseplus.world.gen.OldMeteorStructure;
import com.neighborsbear.solarapocalypseplus.world.gen.RecentMeteorPiece;
import com.neighborsbear.solarapocalypseplus.world.gen.RecentMeteorStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

/** 구조물 종류와 조각 종류. 실제 구조물·배치는 데이터 (worldgen/structure, worldgen/structure_set). */
public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, SolarApocalypsePlus.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, SolarApocalypsePlus.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<OldMeteorStructure>> OLD_METEOR =
            TYPES.register("old_meteor", () -> () -> OldMeteorStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> OLD_METEOR_PIECE =
            PIECES.register("old_meteor", () -> (StructurePieceType.ContextlessType) OldMeteorPiece::new);
    public static final DeferredHolder<StructureType<?>, StructureType<RecentMeteorStructure>> RECENT_METEOR =
            TYPES.register("recent_meteor", () -> () -> RecentMeteorStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RECENT_METEOR_PIECE =
            PIECES.register("recent_meteor", () -> (StructurePieceType.ContextlessType) RecentMeteorPiece::new);

    private ModStructures() {
    }
}
