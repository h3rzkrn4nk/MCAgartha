package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Generates a Dreaming Ocean area and measures chamber depth and exposure to open water ({@code karst}). */
final class KarstValidation {
    private static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("agartha", "dreaming_ocean"));
    private static final int CHUNKS = 6;

    private KarstValidation() {}

    static JsonObject run(ServerLevel level) {
        JsonObject out = new JsonObject();
        JsonArray problems = new JsonArray();
        out.add("problems", problems);
        String location = System.getProperty("agartha.validate.karst_at", "");
        BlockPos centre;
        if (location.isBlank()) {
            var found = level.findClosestBiome3d(holder -> holder.is(BIOME), BlockPos.ZERO.atY(100), 16_384, 64, 64);
            if (found == null) {
                problems.add("no Dreaming Ocean within 16,384 blocks");
                return out;
            }
            centre = found.getFirst();
        } else {
            String[] coordinates = location.split(",");
            centre = new BlockPos(Integer.parseInt(coordinates[0].trim()), 100, Integer.parseInt(coordinates[1].trim()));
        }
        out.addProperty("centre", centre.toShortString());
        int cx = centre.getX() >> 4, cz = centre.getZ() >> 4;
        // Generate a ring beyond the sampled square so every sampled chunk is fully decorated.
        for (int x = cx - CHUNKS - 1; x <= cx + CHUNKS + 1; x++) for (int z = cz - CHUNKS - 1; z <= cz + CHUNKS + 1; z++) level.getChunk(x, z);
        int minX = (cx - CHUNKS) << 4, minZ = (cz - CHUNKS) << 4, maxX = ((cx + CHUNKS) << 4) + 15, maxZ = ((cz + CHUNKS) << 4) + 15;
        int chamberCells = 0, sideOpenings = 0, seams = 0, otherBiome = 0;
        int[] byHeight = new int[105];
        int highestShelf = 0;
        JsonArray examples = new JsonArray();
        var pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            if (!level.getBiome(pos.set(x, 100, z)).is(BIOME)) continue;
            int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            if (top < 105) highestShelf = Math.max(highestShelf, top);
            for (int y = 8; y < Math.min(top, 105); y++) {
                if (!level.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)) continue;
                chamberCells++;
                byHeight[y]++;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    int nx = x + side.getStepX(), nz = z + side.getStepZ();
                    int neighbourTop = level.getHeight(Heightmap.Types.OCEAN_FLOOR, nx, nz) - 1;
                    if (y > neighbourTop && level.getBlockState(pos.set(nx, y, nz)).is(Blocks.WATER)) {
                        sideOpenings++;
                        boolean seam = (nx >> 4) != (x >> 4) || (nz >> 4) != (z >> 4);
                        if (seam) seams++;
                        if (!level.getBiome(pos.set(nx, 100, nz)).is(BIOME)) otherBiome++;
                        if (examples.size() < 12 && (sideOpenings % 97 == 1)) {
                            examples.add(x + "," + y + "," + z + " top " + top + " -> " + nx + "," + nz + " top " + neighbourTop
                                    + (seam ? " seam" : "") + " neighbour " + level.getBlockState(pos.set(nx, neighbourTop, nz)).getBlock()
                                    .getDescriptionId());
                        }
                        break;
                    }
                }
            }
        }
        out.addProperty("chamber_water_cells", chamberCells);
        out.addProperty("side_openings", sideOpenings);
        out.addProperty("at_chunk_seams", seams);
        out.addProperty("beside_other_biomes", otherBiome);
        out.addProperty("highest_shelf", highestShelf);
        JsonArray layers = new JsonArray();
        for (int count : byHeight) layers.add(count);
        out.add("chamber_cells_at_y", layers);
        out.add("examples", examples);
        if (chamberCells == 0) problems.add("no chambers in the sampled area");
        // The mouths that open through a shelf's top also contribute to this count.
        if (sideOpenings * 100L > chamberCells) problems.add(sideOpenings + " chamber cells open sideways onto open water");
        return out;
    }
}
