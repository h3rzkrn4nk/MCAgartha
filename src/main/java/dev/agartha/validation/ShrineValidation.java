package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.world.Leylines;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Headless check that every leyline node's dormant Wayshrine generated and survived decoration:
 * generates the terrain around the nodes of a square of leyline cells and looks for the shrine
 * three blocks east of the node, with air above it. Enabled with {@code agartha.validate.shrines}.
 */
final class ShrineValidation {
    private ShrineValidation() {}

    static JsonObject run(ServerLevel level, int cells) {
        Leylines lines = Leylines.forSeed(level.getSeed());
        JsonObject out = new JsonObject();
        JsonArray missing = new JsonArray();
        int checked = 0, found = 0, blocked = 0, steep = 0;
        Integer row = Integer.getInteger("agartha.validate.shrine_row");
        for (int cx = -cells; cx <= cells; cx++) for (int cz = -cells; cz <= cells; cz++) {
            if (row != null && cx != row) continue;
            Leylines.Node node = lines.node(cx, cz);
            int sx = (int) Math.floor(node.x()) + 3, sz = (int) Math.floor(node.z());
            // Generate the 5x5 chunks around the shrine so neighbours' decoration has run too.
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) level.getChunk((sx >> 4) + dx, (sz >> 4) + dz);
            checked++;
            int top = level.getChunk(sx >> 4, sz >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, sx & 15, sz & 15) + 2;
            BlockPos at = null;
            for (int y = top; y > level.getMinBuildHeight(); y--) {
                if (level.getBlockState(new BlockPos(sx, y, sz)).is(AgarthaMagic.WAYSHRINE.get())) { at = new BlockPos(sx, y, sz); break; }
            }
            if (at != null) {
                found++;
                int maxEdge = 0;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                    int wx = dx + dev.agartha.world.LeylineFeature.SHRINE_OFFSET;
                    if (wx * wx + dz * dz <= 5) continue;
                    int x = sx + dx, z = sz + dz;
                    int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                    BlockPos ground = new BlockPos(x, y, z);
                    while (y > level.getMinBuildHeight()) {
                        var state = level.getBlockState(ground);
                        if (!state.isAir() && !state.canBeReplaced() && state.getFluidState().isEmpty()
                                && !state.is(net.minecraft.tags.BlockTags.LOGS)
                                && !state.is(net.minecraft.tags.BlockTags.LEAVES)) break;
                        ground = ground.below();
                        y--;
                    }
                    if (level.getBlockState(ground).is(dev.agartha.registry.AgarthaBlocks.MAW_STANDING_STONE.get())) continue;
                    maxEdge = Math.max(maxEdge, Math.abs(y - (at.getY() - 1)));
                }
                if (maxEdge > 2) {
                    steep++;
                    missing.add("steep edge " + at.toShortString() + ": " + maxEdge);
                }
                if (!level.getBlockState(at.above()).isAir()) {
                    blocked++;
                    missing.add("blocked " + at.toShortString() + " under "
                            + level.getBlockState(at.above()).getBlock().builtInRegistryHolder().key().location());
                }
            } else {
                StringBuilder col = new StringBuilder("missing " + sx + "," + sz + " (" + level.getBiome(new BlockPos(sx, top, sz))
                        .unwrapKey().map(k -> k.location().getPath()).orElse("?") + "):");
                for (int y = top; y > top - 8; y--) col.append(' ').append(level.getBlockState(new BlockPos(sx, y, sz))
                        .getBlock().builtInRegistryHolder().key().location().getPath());
                missing.add(col.toString());
            }
        }
        out.addProperty("nodes_checked", checked);
        out.addProperty("shrines_found", found);
        out.addProperty("shrines_blocked_above", blocked);
        out.addProperty("shrines_with_steep_edges", steep);
        out.add("problems", missing);
        return out;
    }
}
