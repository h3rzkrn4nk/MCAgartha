package dev.agartha.validation;

import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A shaded height map of the terrain's shape, without generating chunks. Enabled with
 * -Dagartha.validate.terrain_map=centreX,centreZ,size,step: writes terrain_map.png beside the
 * report (one pixel per step blocks) and reports slope statistics for land columns.
 * <p>Water: columns whose ground lies below the waterline are drawn blue, darker where deeper;
 * "dry channel" counts land columns lower than all four neighbours at {@link #DRY_REACH} blocks
 * by at least {@link #DRY_DEPTH}, yet above the waterline: hollows the lowland water never fills.
 */
final class TerrainMap {
    private static final int WATERLINE = 105, DRY_REACH = 12, DRY_DEPTH = 3;

    private TerrainMap() {}

    static JsonObject run(ServerLevel level, String spec, Path dir) {
        String[] parts = spec.split(",");
        int cx = Integer.parseInt(parts[0].trim()), cz = Integer.parseInt(parts[1].trim());
        int size = Integer.parseInt(parts[2].trim()), step = Integer.parseInt(parts[3].trim());
        int n = size / step;
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        int x0 = cx - size / 2, z0 = cz - size / 2;
        var channels = random.getOrCreateNoise(dev.agartha.world.LowlandWaterFeature.CHANNELS);
        var sampler = random.sampler();
        var source = generator.getBiomeSource();
        net.minecraft.tags.TagKey<net.minecraft.world.level.biome.Biome> riverWater = net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "has_river_water"));
        int[][] h = new int[n][n];
        boolean[][] channel = new boolean[n][n];
        String[][] biomes = new String[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            int x = x0 + i * step, z = z0 + j * step;
            h[i][j] = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            biomes[i][j] = source.getNoiseBiome(x >> 2, Math.max(h[i][j], WATERLINE) >> 2, z >> 2, sampler).unwrapKey()
                    .map(key -> key.location().getPath()).orElse("?");
            // A river's centre line: the channel noise's zero contour in a river-water biome.
            if (Math.abs(channels.getValue(x, 0, z)) < 0.012
                    && source.getNoiseBiome(x >> 2, Math.max(h[i][j], WATERLINE) >> 2, z >> 2, sampler).is(riverWater)) {
                channel[i][j] = true;
            }
        }
        BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        int land = 0, dry = 0, below = 0, riverWet = 0, riverDry = 0;
        java.util.List<String> dryExamples = new java.util.ArrayList<>();
        double[] slopes = new double[n * n];
        int count = 0;
        int reach = Math.max(1, DRY_REACH / step);
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            int y = h[i][j];
            int e = h[Math.min(n - 1, i + 1)][j], w = h[Math.max(0, i - 1)][j];
            int s = h[i][Math.min(n - 1, j + 1)], no = h[i][Math.max(0, j - 1)];
            double gx = (e - w) / (2.0 * step), gz = (s - no) / (2.0 * step);
            double slope = Math.hypot(gx, gz);
            int rgb;
            if (y < WATERLINE) {
                below++;
                int depth = Math.min(30, WATERLINE - y);
                rgb = rgb(40 - depth, 90 - depth, 200 - depth * 3);
            } else {
                land++;
                slopes[count++] = slope;
                if (i >= reach && j >= reach && i < n - reach && j < n - reach
                        && h[i + reach][j] - y >= DRY_DEPTH && h[i - reach][j] - y >= DRY_DEPTH
                        && h[i][j + reach] - y >= DRY_DEPTH && h[i][j - reach] - y >= DRY_DEPTH) dry++;
                // Height tint: green lowland, ochre hills, grey-white heights; lit from the north-west.
                double t = Math.min(1, Math.max(0, (y - WATERLINE) / 120.0));
                double light = Math.max(0.35, Math.min(1.25, 0.85 - 0.9 * (gx + gz)));
                int r = (int) ((70 + 150 * t) * light), g = (int) ((140 + 60 * t - 40 * t * t) * light), b = (int) ((60 + 150 * t * t) * light);
                rgb = rgb(r, g, b);
            }
            if (channel[i][j]) {
                if (y < WATERLINE) {
                    riverWet++;
                    rgb = rgb(80, 230, 255);
                } else {
                    riverDry++;
                    rgb = rgb(255, 40, 40);
                    if (dryExamples.size() < 8 && riverDry % 25 == 1) dryExamples.add((x0 + i * step) + "," + y + "," + (z0 + j * step));
                }
            }
            image.setRGB(i, j, rgb);
        }
        JsonObject out = new JsonObject();
        out.addProperty("area", spec);
        try {
            Path file = dir.resolve("terrain_map.png");
            ImageIO.write(image, "png", file.toFile());
            out.addProperty("image", file.toString());
            Path raw = dir.resolve("terrain_map_heights.txt");
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) sb.append(h[i][j]).append(i == n - 1 ? '\n' : ' ');
            }
            Files.writeString(raw, sb);
            StringBuilder names = new StringBuilder();
            for (int j = 0; j < n; j++) {
                for (int i = 0; i < n; i++) names.append(biomes[i][j]).append(i == n - 1 ? '\n' : ' ');
            }
            Files.writeString(dir.resolve("terrain_map_biomes.txt"), names);
        } catch (IOException e) {
            out.addProperty("image_error", e.toString());
        }
        double[] land_slopes = Arrays.copyOf(slopes, count);
        Arrays.sort(land_slopes);
        JsonObject pct = new JsonObject();
        for (int q : new int[] {25, 50, 75, 90, 95, 99}) {
            if (count > 0) pct.addProperty("p" + q, Math.round(land_slopes[Math.min(count - 1, count * q / 100)] * 1000) / 1000.0);
        }
        out.add("land_slope_percentiles", pct);
        out.addProperty("land_columns", land);
        out.addProperty("below_waterline_columns", below);
        out.addProperty("dry_hollows", dry);
        out.addProperty("river_centre_wet", riverWet);
        out.addProperty("river_centre_dry", riverDry);
        out.addProperty("river_dry_examples", String.join(" ", dryExamples));
        return out;
    }

    private static int rgb(int r, int g, int b) {
        return Math.max(0, Math.min(255, r)) << 16 | Math.max(0, Math.min(255, g)) << 8 | Math.max(0, Math.min(255, b));
    }
}
