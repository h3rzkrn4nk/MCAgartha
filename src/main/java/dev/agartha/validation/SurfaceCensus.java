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
    private static final java.util.Set<String> VOLCANIC_COAST = java.util.Set.of("volcanic_beach", "volcanic_cliffs");
    /** {@code cell_size} of density_function/volcano_cone_height.json. */
    private static final int CONE_CELL = 512;
    private static final int COAST_STEP = 64, CHORD_STEP = 8, MAX_WIDTH = 1024;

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
        out.add("volcanic_coast", volcanicCoast(level, radius));
        return out;
    }

    /** Volcanic Beach and Volcanic Cliffs: how wide the strip is (the shortest of four chords through
     *  each sampled point, in blocks), and how many volcano grid cells it crosses hold a coastal cone. */
    private static JsonObject volcanicCoast(ServerLevel level, int radius) {
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        java.util.function.BiPredicate<Integer, Integer> volcanic = (x, z) -> VOLCANIC_COAST.contains(
                source.getNoiseBiome(x >> 2, SURFACE_Y >> 2, z >> 2, sampler).unwrapKey().orElseThrow().identifier().getPath());
        List<Integer> widths = new ArrayList<>();
        java.util.Set<Long> cells = new java.util.HashSet<>();
        for (int x = -radius; x <= radius; x += COAST_STEP) for (int z = -radius; z <= radius; z += COAST_STEP) {
            if (!volcanic.test(x, z)) continue;
            cells.add(net.minecraft.world.level.ChunkPos.pack(Math.floorDiv(x, CONE_CELL), Math.floorDiv(z, CONE_CELL)));
            double narrowest = MAX_WIDTH;
            for (int[] dir : new int[][] {{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
                double unit = CHORD_STEP * Math.hypot(dir[0], dir[1]), length = unit;
                for (int side = -1; side <= 1; side += 2)
                    for (int k = 1; length < narrowest && volcanic.test(x + side * k * CHORD_STEP * dir[0], z + side * k * CHORD_STEP * dir[1]); k++)
                        length += unit;
                narrowest = Math.min(narrowest, length);
            }
            widths.add((int) Math.round(narrowest));
        }
        JsonObject out = new JsonObject();
        out.addProperty("samples", widths.size());
        Collections.sort(widths);
        for (int q : new int[] {10, 25, 50, 75, 90})
            if (!widths.isEmpty()) out.addProperty("width_p" + q, widths.get(Math.min(widths.size() - 1, widths.size() * q / 100)));
        var cones = dev.agartha.world.VolcanoCalderaFeature.cones(level);
        List<Integer> radii = new ArrayList<>();
        if (cones != null) for (var cone : cones.conesAround(0, 0, radius / CONE_CELL)) {
            if (volcanic.test((int) Math.floor(cone.x()), (int) Math.floor(cone.z()))) radii.add((int) Math.round(cone.radius()));
        }
        Collections.sort(radii);
        out.addProperty("cells", cells.size());
        out.addProperty("cones", radii.size());
        if (!radii.isEmpty()) out.addProperty("cone_radius_p50", radii.get(radii.size() / 2));
        return out;
    }
}
