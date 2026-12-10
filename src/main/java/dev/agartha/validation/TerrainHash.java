package dev.agartha.validation;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Dev check that a world generation change leaves the terrain as it was: generates two areas to
 * the SURFACE status (terrain noise, caves, aquifers and surface rules, before features, whose
 * order between neighbours can vary) and hashes every block. Run with
 * {@code -Dagartha.benchmark.terrain_hash=<file>} in benchmark mode, before and after the change.
 */
public final class TerrainHash {
    private TerrainHash() {}

    /** The noise settings' height: the terrain hashed, whatever the dimension's build limit. */
    private static final int TERRAIN_HEIGHT = 384;

    /** Chunk-coordinate centres and radii of the hashed areas (the benchmark's measured area first). */
    private static final int[][] AREAS = {{8192, 4096, 10}, {0, 0, 8}, {-3000, 5000, 6}};

    public static void write(ServerLevel level, Path out) throws java.io.IOException {
        StringBuilder text = new StringBuilder();
        long all = 1125899906842597L;
        long above = 0;
        long biomes = 1125899906842597L;
        // Dev: also list every biome cell, to find where two builds differ.
        String dumpPath = System.getProperty("agartha.benchmark.biome_dump", "");
        StringBuilder dump = dumpPath.isEmpty() ? null : new StringBuilder();
        var pos = new BlockPos.MutableBlockPos();
        for (int[] area : AREAS) {
            long hash = 1125899906842597L;
            int r = area[2];
            for (int cx = area[0] - r; cx <= area[0] + r; cx++) {
                for (int cz = area[1] - r; cz <= area[1] + r; cz++) {
                    ChunkAccess chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.SURFACE, true);
                    for (int y = level.getMinBuildHeight(); y < level.getMinBuildHeight() + TERRAIN_HEIGHT; y++) {
                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                int id = Block.getId(chunk.getBlockState(pos.set(cx * 16 + x, y, cz * 16 + z)));
                                hash = 31 * hash + id;
                            }
                        }
                    }
                    // Every biome cell of the chunk, up to the build limit.
                    for (int qy = level.getMinBuildHeight() >> 2; qy <= level.getMaxBuildHeight() >> 2; qy++) {
                        for (int qx = 0; qx < 4; qx++) {
                            for (int qz = 0; qz < 4; qz++) {
                                String biome = chunk.getNoiseBiome(cx * 4 + qx, qy, cz * 4 + qz).getRegisteredName();
                                biomes = 31 * biomes + biome.hashCode();
                                if (dump != null) dump.append(cx * 4 + qx).append(' ').append(qy).append(' ')
                                        .append(cz * 4 + qz).append(' ').append(biome).append('\n');
                            }
                        }
                    }
                    for (int y = level.getMinBuildHeight() + TERRAIN_HEIGHT; y <= level.getMaxBuildHeight(); y++) {
                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                if (!chunk.getBlockState(pos.set(cx * 16 + x, y, cz * 16 + z)).isAir()) above++;
                            }
                        }
                    }
                }
            }
            all = 31 * all + hash;
            text.append(area[0]).append(',').append(area[1]).append(" r").append(r).append(' ')
                    .append(Long.toHexString(hash)).append('\n');
        }
        text.append("all ").append(Long.toHexString(all)).append('\n');
        text.append("non-air above the terrain height ").append(above).append('\n');
        text.append("biomes ").append(Long.toHexString(biomes)).append('\n');
        Files.writeString(out, text);
        if (dump != null) Files.writeString(Path.of(dumpPath), dump);
        System.out.println("[TerrainHash] " + text.toString().replace('\n', ' '));
    }
}
