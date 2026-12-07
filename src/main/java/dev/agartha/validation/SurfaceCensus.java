package dev.agartha.validation;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.Heightmap;

/** Census of surface biome coverage and terrain flatness, without generating chunks.
 *  Enabled with -Dagartha.validate.surface_census=true. Samples a grid over +-radius blocks:
 *  the surface biome's share of land columns, land erosion percentiles, and how much of the land
 *  is flat (the surface rises or falls at most {@link #FLAT_RISE} over {@link #SLOPE_STEP} blocks). */
final class SurfaceCensus {
    static final int STEP = 96, SLOPE_STEP = 16, FLAT_RISE = 3, STEEP_RISE = 10;
    /** Depth is a pure Y function; Y 128 is well inside the surface layer (depth 0.42). */
    private static final int SURFACE_Y = 128;

    private SurfaceCensus() {}

    static JsonObject run(ServerLevel level, int radius) {
        var generator = level.getChunkSource().getGenerator();
        var source = generator.getBiomeSource();
        var random = level.getChunkSource().randomState();
        var sampler = random.sampler();
        long land = Climate.quantizeCoord(-0.35F);
        Map<String, Integer> counts = new TreeMap<>();
        List<Float> erosion = new ArrayList<>();
        int total = 0, flat = 0, steep = 0;
        for (int x = -radius; x <= radius; x += STEP) for (int z = -radius; z <= radius; z += STEP) {
            Climate.TargetPoint p = sampler.sample(x >> 2, SURFACE_Y >> 2, z >> 2);
            if (p.continentalness() < land) continue;
            total++;
            counts.merge(source.getNoiseBiome(x >> 2, SURFACE_Y >> 2, z >> 2, sampler).unwrapKey().orElseThrow()
                    .identifier().toString(), 1, Integer::sum);
            erosion.add(Climate.unquantizeCoord(p.erosion()));
            int h = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
            int rise = Math.max(Math.abs(generator.getBaseHeight(x + SLOPE_STEP, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - h),
                    Math.abs(generator.getBaseHeight(x, z + SLOPE_STEP, Heightmap.Types.WORLD_SURFACE_WG, level, random) - h));
            if (rise <= FLAT_RISE) flat++;
            if (rise >= STEEP_RISE) steep++;
        }
        JsonObject out = new JsonObject();
        out.addProperty("land_samples", total);
        out.addProperty("flat_share", total == 0 ? 0 : Math.round(1000.0 * flat / total) / 1000.0);
        out.addProperty("steep_share", total == 0 ? 0 : Math.round(1000.0 * steep / total) / 1000.0);
        JsonObject shares = new JsonObject();
        final int n = total;
        counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> shares.addProperty(e.getKey(), Math.round(1000.0 * e.getValue() / Math.max(1, n)) / 1000.0));
        out.add("biome_share", shares);
        Collections.sort(erosion);
        JsonObject pct = new JsonObject();
        for (int q : new int[] {10, 25, 33, 50, 67, 75, 90})
            if (!erosion.isEmpty()) pct.addProperty("p" + q, Math.round(erosion.get(Math.min(erosion.size() - 1, erosion.size() * q / 100)) * 1000) / 1000.0);
        out.add("land_erosion_percentiles", pct);
        return out;
    }
}
