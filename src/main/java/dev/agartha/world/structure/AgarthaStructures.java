package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Agartha's structure types. */
public final class AgarthaStructures {
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Agartha.MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<VaelSiteStructure>> VAEL_SITE =
            TYPES.register("vael_site", () -> () -> VaelSiteStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<VaelMillRuinStructure>> VAEL_MILL_RUIN =
            TYPES.register("vael_mill_ruin", () -> () -> VaelMillRuinStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<FloatingSiteStructure>> FLOATING_SITE =
            TYPES.register("floating_site", () -> () -> FloatingSiteStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<TiledSiteStructure>> TILED_SITE =
            TYPES.register("tiled_site", () -> () -> TiledSiteStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<HollowedWarrenStructure>> HOLLOWED_WARREN =
            TYPES.register("hollowed_warren", () -> () -> HollowedWarrenStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<WreckStructure>> WRECK =
            TYPES.register("wreck", () -> () -> WreckStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<PyramidStructure>> PYRAMID =
            TYPES.register("pyramid", () -> () -> PyramidStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<AgarthaStrongholdStructure>> STRONGHOLD =
            TYPES.register("stronghold", () -> () -> AgarthaStrongholdStructure.CODEC);

    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Agartha.MOD_ID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TILE_PIECE =
            PIECES.register("tile", () -> (StructurePieceType.ContextlessType) TileTemplatePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WARREN_SHAFT =
            PIECES.register("warren_shaft", () -> (StructurePieceType.ContextlessType) HollowedWarrenStructure.Shaft::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WARREN_MODULE =
            PIECES.register("warren_module", () -> WarrenModulePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ARCHIVE_LIFT =
            PIECES.register("archive_lift", () -> (StructurePieceType.ContextlessType) ArchiveLiftPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> WRECK_PIECE =
            PIECES.register("wreck", () -> WreckPiece::new);

    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Agartha.MOD_ID);
    public static final DeferredHolder<StructureProcessorType<?>,
            StructureProcessorType<LeverPuzzleProcessor>> LEVER_PUZZLE =
            PROCESSORS.register("lever_puzzle", () -> () -> LeverPuzzleProcessor.CODEC);
    public static final DeferredHolder<StructureProcessorType<?>,
            StructureProcessorType<SunCourtProcessor>> SUN_COURT =
            PROCESSORS.register("sun_court", () -> () -> SunCourtProcessor.CODEC);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType<?>,
            net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType<NaturalGroundProcessor>> NATURAL_GROUND =
            PROCESSORS.register("natural_ground", () -> () -> NaturalGroundProcessor.CODEC);

    static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<PaintingAnchorProcessor>> PAINTING_ANCHOR =
            PROCESSORS.register("painting_anchor", () -> () -> PaintingAnchorProcessor.CODEC);

    private AgarthaStructures() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
        PROCESSORS.register(modBus);
    }
}
