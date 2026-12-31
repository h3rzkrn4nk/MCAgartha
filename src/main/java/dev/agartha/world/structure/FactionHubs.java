package dev.agartha.world.structure;

import dev.agartha.Agartha;
import dev.agartha.vril.ShrineType;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import javax.annotation.Nullable;

/** The faction welcomes nearest the world's origin. Resolve each layout once per level and check
 * the actual arrival floor on every trip, including after player edits or a world border change. */
public final class FactionHubs {
    private static final int SEARCH_REGIONS = 12;
    private static final int ARCHIVE_SEARCH_REGIONS = 32;
    private static final Map<ServerLevel, EnumMap<ShrineType, BlockPos>> ANCHORS = new WeakHashMap<>();

    private FactionHubs() {}

    public static Component name(ShrineType shrine) {
        return Component.translatable("hub.agartha." + shrine.faction().getSerializedName());
    }

    private static String structure(ShrineType shrine) {
        return switch (shrine) {
            case WAYSHRINE -> "keeper_sanctum";
            case WAYSTONE -> "waymeet";
            case STAR_LENS -> ArchiveLift.ARCHIVE.location().getPath();
            case HOLLOW_ALTAR -> "hollowed_warren";
        };
    }

    public static @Nullable BlockPos arrival(ServerLevel level, ShrineType shrine) {
        var anchors = ANCHORS.computeIfAbsent(level, key -> new EnumMap<>(ShrineType.class));
        BlockPos anchor = anchors.get(shrine);
        if (anchor == null) {
            anchor = locate(level, shrine);
            if (anchor == null) return null;
            anchors.put(shrine, anchor);
        }
        return safeLanding(level, anchor);
    }

    static @Nullable BlockPos safeLanding(ServerLevel level, BlockPos anchor) {
        // Keep arrivals on the authored floor.
        for (BlockPos candidate : BlockPos.spiralAround(anchor, 2, Direction.EAST, Direction.SOUTH)) {
            if (!level.getWorldBorder().isWithinBounds(candidate)) continue;
            level.getChunk(candidate);
            if (level.isEmptyBlock(candidate) && level.isEmptyBlock(candidate.above())) {
                BlockPos floor = candidate.below();
                var support = level.getBlockState(floor);
                if (support.getFluidState().isEmpty() && !support.is(Blocks.MAGMA_BLOCK)
                        && support.isFaceSturdy(level, floor, Direction.UP)) return candidate.immutable();
            }
        }
        return null;
    }

    public static boolean atDestination(ServerLevel level, ShrineType shrine, BlockPos bowl, BlockPos arrival) {
        if (arrival.distSqr(bowl) <= 16 * 16) return true;
        var holder = structureHolder(level, shrine);
        if (holder == null) return false;
        var manager = level.structureManager();
        var start = manager.getStructureWithPieceAt(arrival, holder.value());
        if (!start.isValid()) return false;
        if (shrine != ShrineType.HOLLOW_ALTAR) return manager.structureHasPieceAt(bowl, start);
        return start.getPieces().stream().anyMatch(piece -> piece instanceof WarrenModulePiece room
                && switch (room.module()) {
                    case "penitents_rest", "penitent_homes", "penitent_memorial" -> room.getBoundingBox().isInside(bowl);
                    default -> false;
                });
    }

    private static @Nullable Holder<Structure> structureHolder(ServerLevel level, ShrineType shrine) {
        var key = ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, structure(shrine)));
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null);
    }

    private static @Nullable BlockPos locate(ServerLevel level, ShrineType shrine) {
        var holder = structureHolder(level, shrine);
        if (holder == null) return null;
        var source = level.getChunkSource();
        int searchRegions = shrine == ShrineType.STAR_LENS ? ARCHIVE_SEARCH_REGIONS : SEARCH_REGIONS;
        var found = source.getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), BlockPos.ZERO, searchRegions, false);
        if (found == null) return null;
        BlockPos at = found.getFirst();
        StructureStart start = source.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS, true)
                .getStartForStructure(holder.value());
        if (start == null || !start.isValid()) return null;

        if (shrine == ShrineType.STAR_LENS) {
            return start.getPieces().getFirst() instanceof PoolElementStructurePiece observatory
                    ? ArchiveLift.onTerrace(observatory, ArchiveLift.TERRACE) : null;
        }
        if (shrine == ShrineType.HOLLOW_ALTAR) {
            for (var piece : start.getPieces()) {
                if (piece instanceof WarrenModulePiece room
                        && switch (room.module()) {
                            case "penitents_rest", "refuge_passage", "refuge" -> true;
                            default -> false;
                        }) {
                    return room.at(7, 1, 7);
                }
            }
            // The original fixed Warren also had a refuge, in the centre of its upper template.
            if (start.getPieces().stream().noneMatch(TileTemplatePiece.class::isInstance)) return null;
            var bounds = start.getBoundingBox();
            return new BlockPos(bounds.minX() + 56, bounds.minY() + 16, bounds.minZ() + 56);
        }
        return floorCentre(start);
    }

    /** The middle of the ground floor of a site whose first piece is the whole building. */
    public static BlockPos floorCentre(StructureStart start) {
        var bounds = start.getPieces().getFirst().getBoundingBox();
        return bounds.getCenter().atY(bounds.minY() + 1);
    }
}
