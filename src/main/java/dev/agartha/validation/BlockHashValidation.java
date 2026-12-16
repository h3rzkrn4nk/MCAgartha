package dev.agartha.validation;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Spec "blockhash": hashes every block of the chunks around -Dagartha.validate.stream_at=x,z
 *  (radius in chunks from -Dagartha.validate.radius) as they stand after the SURFACE step, which
 *  is deterministic. Two runs that differ only in an optimisation must report the same hash. */
final class BlockHashValidation {
    private BlockHashValidation() {}

    static JsonObject run(ServerLevel level, String at, int radius) {
        String[] p = at.split(",");
        int cx = Integer.parseInt(p[0].trim()) >> 4, cz = Integer.parseInt(p[1].trim()) >> 4;
        long total = 1125899906842597L;
        JsonObject chunks = new JsonObject();
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.SURFACE, true);
                long h = 17;
                for (LevelChunkSection section : chunk.getSections()) {
                    for (int y = 0; y < 16; y++) for (int dz = 0; dz < 16; dz++) for (int dx = 0; dx < 16; dx++) {
                        h = h * 31 + Block.BLOCK_STATE_REGISTRY.getId(section.getBlockState(dx, y, dz));
                    }
                }
                // The biomes too: every quart of the chunk, by registry id.
                var biomes = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
                for (int qy = chunk.getMinBuildHeight() >> 2; qy < ((chunk.getMaxBuildHeight() - 1) + 1) >> 2; qy++) {
                    for (int qx = 0; qx < 4; qx++) for (int qz = 0; qz < 4; qz++) {
                        var biome = chunk.getNoiseBiome((x << 2) + qx, qy, (z << 2) + qz);
                        h = h * 31 + biomes.getId(biome.value());
                    }
                }
                chunks.addProperty(x + "," + z, Long.toHexString(h));
                total = total * 1_000_003L + h;
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("chunks", (2 * radius + 1) * (2 * radius + 1));
        out.addProperty("hash", Long.toHexString(total));
        out.add("per_chunk", chunks);
        return out;
    }
}
