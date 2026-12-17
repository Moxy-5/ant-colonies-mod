package com.antcolonies.savanna.registry;

import com.antcolonies.savanna.SavannaMod;
import com.antcolonies.savanna.worldgen.FloodplainTreePiece;
import com.antcolonies.savanna.worldgen.FloodplainTreeStructure;
import com.antcolonies.savanna.worldgen.GiantTreePiece;
import com.antcolonies.savanna.worldgen.GiantTreeStructure;
import com.antcolonies.savanna.worldgen.TermiteMoundPiece;
import com.antcolonies.savanna.worldgen.TermiteMoundStructure;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The savanna's structures: the giant savanna trees in new land (M7.5 step 3), the floodplain's figs and doum palms (floodplain trees step 7) and the termite mounds (M8 step 1b). */
public final class SavannaStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, SavannaMod.MODID);
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, SavannaMod.MODID);

    /** A giant savanna tree; placed in savannas by data/antcolonies/worldgen/structure/ and structure_set/. */
    public static final DeferredHolder<StructureType<?>, StructureType<GiantTreeStructure>> GIANT_TREE =
            STRUCTURE_TYPES.register("giant_tree", () -> () -> GiantTreeStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> GIANT_TREE_PIECE =
            STRUCTURE_PIECES.register("giant_tree", () -> (StructurePieceType.ContextlessType) GiantTreePiece::new);

    /** The mopane groves of the red thornveld, three to seven trees at a place, each a giant tree piece; placed by data/antcolonies/worldgen/structure/mopane_grove.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.antcolonies.savanna.worldgen.MopaneGroveStructure>> MOPANE_GROVE =
            STRUCTURE_TYPES.register("mopane_grove", () -> () -> com.antcolonies.savanna.worldgen.MopaneGroveStructure.CODEC);

    /** The rocky steppe's kopjes, a hero and its tors at a place, each a piece; placed by data/antcolonies/worldgen/structure/kopjes.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.antcolonies.savanna.worldgen.KopjeStructure>> KOPJE =
            STRUCTURE_TYPES.register("kopjes", () -> () -> com.antcolonies.savanna.worldgen.KopjeStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> KOPJE_PIECE =
            STRUCTURE_PIECES.register("kopje", () -> (StructurePieceType.ContextlessType) com.antcolonies.savanna.worldgen.KopjePiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> KOPJE_SPRING_PIECE =
            STRUCTURE_PIECES.register("kopje_spring", () -> (StructurePieceType.ContextlessType) com.antcolonies.savanna.worldgen.KopjeSpringPiece::new);

    /** The highland's caves, big ones and hollows, each a piece; placed by data/antcolonies/worldgen/structure/highland_caves.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.antcolonies.savanna.worldgen.HighlandCaveStructure>> HIGHLAND_CAVE =
            STRUCTURE_TYPES.register("highland_caves", () -> () -> com.antcolonies.savanna.worldgen.HighlandCaveStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HIGHLAND_CAVE_PIECE =
            STRUCTURE_PIECES.register("highland_cave", () -> (StructurePieceType.ContextlessType) com.antcolonies.savanna.worldgen.HighlandCavePiece::new);

    /** The highland rivers' trees, each a giant tree piece; placed by data/antcolonies/worldgen/structure/river_groves.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.antcolonies.savanna.worldgen.RiverGroveStructure>> RIVER_GROVE =
            STRUCTURE_TYPES.register("river_groves", () -> () -> com.antcolonies.savanna.worldgen.RiverGroveStructure.CODEC);

    /** Shallow Kopje Caverns beneath the rocky steppe (Step 7); placed by data/antcolonies/worldgen/structure/kopje_caverns.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<com.antcolonies.savanna.worldgen.KopjeCavernStructure>> KOPJE_CAVERN =
            STRUCTURE_TYPES.register("kopje_caverns", () -> () -> com.antcolonies.savanna.worldgen.KopjeCavernStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> KOPJE_CAVERN_PIECE =
            STRUCTURE_PIECES.register("kopje_cavern", () -> (StructurePieceType.ContextlessType) com.antcolonies.savanna.worldgen.KopjeCavernPiece::new);

    /** A sycamore fig or a doum palm grove of the floodplain; placed by data/antcolonies/worldgen/structure/floodplain_*.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<FloodplainTreeStructure>> FLOODPLAIN_TREE =
            STRUCTURE_TYPES.register("floodplain_tree", () -> () -> FloodplainTreeStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> FLOODPLAIN_TREE_PIECE =
            STRUCTURE_PIECES.register("floodplain_tree", () -> (StructurePieceType.ContextlessType) FloodplainTreePiece::new);

    /** A termite mound's place, living or dead; placed in savannas by data/antcolonies/worldgen/structure/termite_mound.json. */
    public static final DeferredHolder<StructureType<?>, StructureType<TermiteMoundStructure>> TERMITE_MOUND =
            STRUCTURE_TYPES.register("termite_mound", () -> () -> TermiteMoundStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TERMITE_MOUND_PIECE =
            STRUCTURE_PIECES.register("termite_mound", () -> (StructurePieceType.ContextlessType) TermiteMoundPiece::new);

    private SavannaStructures() {
    }
}
