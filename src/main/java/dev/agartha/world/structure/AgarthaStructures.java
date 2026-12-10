package dev.agartha.world.structure;

import dev.agartha.Agartha;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Agartha's structure types. */
public final class AgarthaStructures {
    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, Agartha.MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<VaelSiteStructure>> VAEL_SITE =
            TYPES.register("vael_site", () -> () -> VaelSiteStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<FloatingSiteStructure>> FLOATING_SITE =
            TYPES.register("floating_site", () -> () -> FloatingSiteStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<TiledSiteStructure>> TILED_SITE =
            TYPES.register("tiled_site", () -> () -> TiledSiteStructure.CODEC);

    private static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Agartha.MOD_ID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> TILE_PIECE =
            PIECES.register("tile", () -> (StructurePieceType.ContextlessType) TileTemplatePiece::new);

    private AgarthaStructures() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        PIECES.register(modBus);
    }
}
