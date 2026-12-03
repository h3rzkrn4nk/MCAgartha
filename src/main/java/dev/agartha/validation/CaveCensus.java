package dev.agartha.validation;

import com.google.gson.JsonObject;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Climate;

/** Climate-only census of cave-biome coverage per height (no chunk generation).
 *  Enabled with -Dagartha.validate.census=true. Samples a 64-block grid over
 *  +-radius blocks and reports, per Y, the share of each cave biome plus the share of
 *  points that satisfy the Understory depth/weirdness band but lose it to the
 *  continentalness guard (ocean side). */
final class CaveCensus {
    private CaveCensus() {}

    static JsonObject run(ServerLevel level, int radius) {
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        JsonObject out = new JsonObject();
        long minC = Climate.quantizeCoord(-0.40F), maxD = Climate.quantizeCoord(-0.90F), maxW = Climate.quantizeCoord(-0.55F);
        for (int y = 4; y <= 92; y += 8) {
            Map<String, Integer> counts = new TreeMap<>();
            int total = 0, bandButOcean = 0;
            for (int x = -radius; x <= radius; x += 64) for (int z = -radius; z <= radius; z += 64) {
                Climate.TargetPoint p = sampler.sample(x >> 2, y >> 2, z >> 2);
                String biome = source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler).unwrapKey().orElseThrow().identifier().getPath();
                if (biome.equals("understory") || biome.equals("dreaming_deep") || biome.equals("azure_caverns"))
                    counts.merge(biome, 1, Integer::sum);
                if (p.depth() <= maxD && p.weirdness() <= maxW && p.continentalness() < minC) bandButOcean++;
                total++;
            }
            JsonObject row = new JsonObject();
            row.addProperty("samples", total);
            counts.forEach(row::addProperty);
            row.addProperty("understory_band_lost_to_ocean", bandButOcean);
            out.add("y" + y, row);
        }
        // Weirdness is column-only (y_scale 0): its land percentiles set the cave split thresholds.
        java.util.List<Float> w = new java.util.ArrayList<>();
        long land = Climate.quantizeCoord(-0.35F);
        for (int x = -radius; x <= radius; x += 64) for (int z = -radius; z <= radius; z += 64) {
            Climate.TargetPoint p = sampler.sample(x >> 2, 16, z >> 2);
            if (p.continentalness() >= land) w.add(Climate.unquantizeCoord(p.weirdness()));
        }
        java.util.Collections.sort(w);
        JsonObject pct = new JsonObject();
        pct.addProperty("land_columns", w.size());
        for (int q : new int[]{5, 10, 14, 20, 25, 33, 50, 67, 75, 80, 86, 90, 95})
            if (!w.isEmpty()) pct.addProperty("p" + q, Math.round(w.get(Math.min(w.size() - 1, w.size() * q / 100)) * 1000) / 1000.0);
        out.add("land_weirdness_percentiles", pct);
        return out;
    }
}
