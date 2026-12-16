package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.world.GroundColumn;
import dev.agartha.world.structure.WreckPiece;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Spec "wrecks": generates wrecked ships of each kind around several places and measures how far
 * their lowest planks hang over the ground beneath. A wreck that means to rest on the ground
 * (coastal, deep) must touch it.
 */
final class WreckValidation {
    private static final String[] KINDS = {"coastal", "deep", "dreaming"};
    private static final int[][] ORIGINS = {{0, 0}, {3000, 0}, {0, 3000}, {-3000, -3000}, {5000, 5000}, {-5000, 2000},
            {2000, -5000}, {8000, 0}, {0, -8000}, {-7000, 7000}};

    private WreckValidation() {
    }

    static JsonObject run(ServerLevel level) {
        JsonObject report = new JsonObject();
        JsonArray problems = new JsonArray();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String kind : KINDS) {
            var holder = structures.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "wrecked_ship_" + kind)));
            JsonArray found = new JsonArray();
            Set<ChunkPos> seen = new HashSet<>();
            for (int[] origin : ORIGINS) {
                var location = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                        HolderSet.direct(holder), new BlockPos(origin[0], 100, origin[1]), 100, false);
                if (location == null || !seen.add(new ChunkPos(location.getFirst()))) continue;
                BlockPos at = location.getFirst();
                var start = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getStartForStructure(holder.value());
                if (start == null || !start.isValid()) continue;
                WreckPiece piece = (WreckPiece) start.getPieces().getFirst();
                BoundingBox box = piece.getBoundingBox();
                for (int x = (box.minX() >> 4) - 1; x <= (box.maxX() >> 4) + 1; x++) {
                    for (int z = (box.minZ() >> 4) - 1; z <= (box.maxZ() >> 4) + 1; z++) level.getChunk(x, z);
                }
                JsonObject wreck = measure(level, piece.getBoundingBox());
                wreck.addProperty("at", box.getCenter().toShortString());
                var generator = level.getChunkSource().getGenerator();
                long column = GroundColumn.heights(generator, box.getCenter().getX(), box.getCenter().getZ(), level,
                        level.getChunkSource().randomState());
                wreck.addProperty("predicted_floor", GroundColumn.floor(column));
                found.add(wreck);
                if (!kind.equals("dreaming") && wreck.get("gap").getAsInt() > 1) {
                    problems.add(kind + " wreck floats " + wreck.get("gap").getAsInt() + " over the ground at "
                            + box.getCenter().toShortString());
                }
            }
            report.add(kind, found);
        }
        report.add("problems", problems);
        return report;
    }

    /** The least air or water between the hull's lowest planks and the ground, over all its columns. */
    private static JsonObject measure(ServerLevel level, BoundingBox box) {
        int gap = Integer.MAX_VALUE, lowest = Integer.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                int y = box.minY();
                while (y <= box.maxY() && !hull(level.getBlockState(pos.set(x, y, z)))) y++;
                if (y > box.maxY()) continue;
                lowest = Math.min(lowest, y);
                int under = 0;
                while (under < 64 && open(level.getBlockState(pos.set(x, y - 1 - under, z)))) under++;
                gap = Math.min(gap, under);
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("gap", gap == Integer.MAX_VALUE ? -1 : gap);
        out.addProperty("hull_bottom", lowest);
        out.addProperty("box_bottom", box.minY());
        return out;
    }

    private static boolean hull(BlockState state) {
        String name = state.getBlock().builtInRegistryHolder().key().location().getPath();
        return name.contains("plank") || name.contains("log") && !name.contains("leaves") || name.endsWith("_stairs")
                || name.endsWith("_slab") || name.endsWith("_wood") || name.contains("fence") || name.contains("trapdoor")
                || name.equals("chest");
    }

    private static boolean open(BlockState state) {
        return state.isAir() || !state.blocksMotion();
    }
}
