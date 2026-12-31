package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** How many sites of each structure set stand within +-radius blocks, without generating chunks.
 *  Enabled with -Dagartha.validate.structure_census=true. For each set: the grid's candidates, those left
 *  after its exclusion zone, those whose middle lies in one of its biomes, and the sites that stand. */
final class StructureCensus {
    /** Depth is a pure Y function; Y 128 is well inside the surface layer. */
    private static final int SURFACE_Y = 128;

    private StructureCensus() {}

    static JsonObject run(ServerLevel level, int radius) {
        JsonObject out = new JsonObject();
        level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements()
                .filter(set -> set.key().identifier().getNamespace().equals(Agartha.MOD_ID))
                .sorted(java.util.Comparator.comparing(set -> set.key().identifier().getPath()))
                .forEach(set -> {
                    // A spacing of 1 only offers every chunk; the set's locator holds the real grid.
                    if (set.value().placement() instanceof RandomSpreadStructurePlacement grid && grid.spacing() > 1) {
                        out.add(set.key().identifier().getPath(), count(level, set.value(), grid, radius >> 4));
                    }
                });
        return out;
    }

    /** The leyline nodes nearest the origin, each with its biome: where the standing-stone rings are. */
    static JsonArray nodes(ServerLevel level, int cells) {
        JsonArray out = new JsonArray();
        var lines = dev.agartha.world.Leylines.forSeed(level.getSeed());
        var biomes = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        for (int i = -cells; i <= cells; i++) {
            for (int j = -cells; j <= cells; j++) {
                int x = (int) Math.floor(lines.node(i, j).x()), z = (int) Math.floor(lines.node(i, j).z());
                out.add(x + "," + z + "," + biomes.getNoiseBiome(x >> 2, SURFACE_Y >> 2, z >> 2, sampler).unwrapKey().orElseThrow().identifier().getPath());
            }
        }
        return out;
    }

    private static JsonObject count(ServerLevel level, StructureSet set, RandomSpreadStructurePlacement grid, int radius) {
        List<ChunkPos> candidates = new ArrayList<>();
        int cells = radius / grid.spacing() + 1;
        for (int i = -cells; i <= cells; i++) {
            for (int j = -cells; j <= cells; j++) {
                ChunkPos chunk = grid.getPotentialStructureChunk(level.getSeed(), i * grid.spacing(), j * grid.spacing());
                if (Math.abs(chunk.x()) <= radius && Math.abs(chunk.z()) <= radius) candidates.add(chunk);
            }
        }
        var state = level.getChunkSource().getGeneratorState();
        List<ChunkPos> free = candidates.parallelStream().filter(chunk -> grid.isStructureChunk(state, chunk.x(), chunk.z())).toList();
        var biomes = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        long home = free.parallelStream().filter(chunk -> {
            var biome = biomes.getNoiseBiome(chunk.getMiddleBlockX() >> 2, SURFACE_Y >> 2, chunk.getMiddleBlockZ() >> 2, sampler);
            return set.structures().stream().anyMatch(entry -> entry.structure().value().biomes().contains(biome));
        }).count();
        // Vanilla plans a stronghold's rooms in static fields: one at a time.
        boolean stronghold = set.structures().stream().anyMatch(entry -> entry.structure().value() instanceof dev.agartha.world.structure.AgarthaStrongholdStructure);
        List<ChunkPos> sites = (stronghold ? free.stream() : free.parallelStream()).filter(chunk -> stands(level, set, chunk)).toList();
        JsonObject out = new JsonObject();
        out.addProperty("spacing", grid.spacing());
        out.addProperty("candidates", candidates.size());
        out.addProperty("free", free.size());
        out.addProperty("in_biome", home);
        out.addProperty("sites", sites.size());
        JsonArray at = new JsonArray();
        for (ChunkPos chunk : sites) at.add(chunk.getMiddleBlockX() + "," + chunk.getMiddleBlockZ() + "," + biomes.getNoiseBiome(
                chunk.getMiddleBlockX() >> 2, SURFACE_Y >> 2, chunk.getMiddleBlockZ() >> 2, sampler).unwrapKey().orElseThrow().identifier().getPath());
        out.add("at", at);
        return out;
    }

    private static boolean stands(ServerLevel level, StructureSet set, ChunkPos chunk) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        return set.structures().stream().map(entry -> entry.structure().value()).anyMatch(structure ->
                structure.findValidGenerationPoint(new Structure.GenerationContext(level.registryAccess(), generator,
                        generator.getBiomeSource(), source.randomState(), level.getStructureManager(), level.getSeed(), chunk,
                        level, structure.biomes()::contains)).isPresent());
    }
}
