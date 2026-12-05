package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import dev.agartha.crossing.AgarthaCrossing;
import dev.agartha.registry.AgarthaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Headless checks of the Crustglass floor: the Overworld's bottom layers hold Crustglass
 *  instead of bedrock, and a fall through a Crustglass hole finds an open cave on the far side. */
final class CrustValidation {
    private CrustValidation() {
    }

    static JsonObject run(MinecraftServer server) {
        JsonObject out = new JsonObject();
        ServerLevel overworld = server.overworld();
        ServerLevel agartha = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha")));
        // Floor of a 5 x 5 chunk area in the Overworld.
        int bedrock = 0, crustglass = 0, floorCrust = 0, floorColumns = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int cx = 20; cx < 25; cx++) for (int cz = 20; cz < 25; cz++) {
            var chunk = overworld.getChunk(cx, cz, ChunkStatus.FULL, true);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                for (int y = overworld.getMinBuildHeight(); y < overworld.getMinBuildHeight() + 6; y++) {
                    var state = chunk.getBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z));
                    if (state.is(Blocks.BEDROCK)) bedrock++;
                    if (state.is(AgarthaBlocks.CRUSTGLASS)) {
                        crustglass++;
                        if (y == overworld.getMinBuildHeight()) floorCrust++;
                    }
                }
                floorColumns++;
            }
        }
        JsonObject floor = new JsonObject();
        floor.addProperty("columns", floorColumns);
        floor.addProperty("floor_layer_crustglass", floorCrust);
        floor.addProperty("crustglass_blocks", crustglass);
        floor.addProperty("bedrock_blocks", bedrock);
        out.add("overworld_floor", floor);
        // Cave landings in each dimension.
        int[][] spots = {{0, 0}, {800, -400}, {-1500, 2200}, {3000, 3000}, {-2600, -900}, {5000, -5000}};
        for (ServerLevel level : new ServerLevel[] {overworld, agartha}) {
            if (level == null) continue;
            JsonArray caves = new JsonArray();
            for (int[] spot : spots) {
                for (int cx = (spot[0] >> 4) - 2; cx <= (spot[0] >> 4) + 2; cx++)
                    for (int cz = (spot[1] >> 4) - 2; cz <= (spot[1] >> 4) + 2; cz++)
                        level.getChunk(cx, cz, ChunkStatus.FULL, true);
                long start = System.nanoTime();
                BlockPos cave = AgarthaCrossing.findCave(level, new BlockPos(spot[0], level.getMinBuildHeight(), spot[1]));
                JsonObject row = new JsonObject();
                row.addProperty("from", spot[0] + "," + spot[1]);
                row.addProperty("millis", (System.nanoTime() - start) / 1_000_000);
                if (cave == null) {
                    row.addProperty("found", false);
                } else {
                    row.addProperty("found", true);
                    row.addProperty("at", cave.getX() + "," + cave.getY() + "," + cave.getZ());
                    row.addProperty("floor", level.getBlockState(cave.below()).getBlock().builtInRegistryHolder().key().location().toString());
                    int air = 0;
                    boolean fluid = false;
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 2; dy++) {
                        var state = level.getBlockState(cave.offset(dx, dy, dz));
                        if (dy >= 0 && state.isAir()) air++;
                        fluid |= !state.getFluidState().isEmpty();
                    }
                    row.addProperty("air_around", air);
                    row.addProperty("fluid_around", fluid);
                    row.addProperty("sees_sky", level.canSeeSky(cave));
                }
                caves.add(row);
            }
            out.add(level.dimension().location().getPath() + "_caves", caves);
        }
        return out;
    }
}
