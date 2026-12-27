package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.agartha.Agartha;
import dev.agartha.world.AgarthaBiomeSource;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Spec "far_shore": the survey dev/asset-generators/far_shore.py paints the far shore from. The
 * hollow world is a sphere of {@code agartha.validate.shore_radius} blocks with the viewer standing
 * at its bottom. Its inner surface is this seed's real Agartha: the half around the viewer is the
 * land around the first centre and the half overhead the land around the second
 * ({@code agartha.validate.shore_centres=x,z;x,z}), both at true scale. Climate and height cross
 * over in a band between the two, and the biome source picks the band's biomes from that climate.
 *
 * <p>Writes beside the report: {@code far_shore_survey.bin} (per azimuth and arc step the biome and
 * the ground height) and {@code far_shore_palette.json} (the blocks seen from above in generated
 * chunks of every surveyed biome). {@code agartha.validate.shore_reuse=<far_shore_survey.bin>} takes
 * the map from an earlier run with the same seed and centres and only collects the blocks, going on
 * from the {@code far_shore_palette.json} beside it: chunks stay in memory until the server ticks,
 * so a run may use up its heap before it has seen every biome.
 */
final class FarShoreSurvey {
    private static final int WATERLINE = 105;
    /** Arc from the viewer, in degrees, over which one centre's land becomes the other's. */
    private static final double BLEND_FROM = 78, BLEND_TO = 104;

    private FarShoreSurvey() {}

    static JsonObject run(ServerLevel level, Path dir) throws IOException {
        int columns = Integer.getInteger("agartha.validate.shore_columns", 4096);
        int steps = Integer.getInteger("agartha.validate.shore_steps", 2048);
        int radius = Integer.getInteger("agartha.validate.shore_radius", 4000);
        int threads = Math.max(1, Integer.getInteger("agartha.validate.shore_threads", 6));
        String[] centres = System.getProperty("agartha.validate.shore_centres", "0,0;24000,24000").split(";");
        double[] near = point(centres[0]), far = point(centres[1]);
        Files.createDirectories(dir);
        int samples = Integer.getInteger("agartha.validate.shore_chunks", 4);
        String reuse = System.getProperty("agartha.validate.shore_reuse");
        if (reuse != null) return reuse(level, dir, Path.of(reuse), near, samples);

        var random = level.getChunkSource().randomState();
        var sampler = random.sampler();
        // Agartha's initial density is (surface - y) / 32 + 0.390625 + 1/64 (tools/port_to_1_21_1.py), so at y 0 it gives the surface.
        DensityFunction surface = random.router().initialDensityWithoutJaggedness();
        var source = (AgarthaBiomeSource) level.getChunkSource().getGenerator().getBiomeSource();
        Map<String, Integer> ids = new ConcurrentHashMap<>();
        List<String> names = new ArrayList<>();
        short[][] heights = new short[columns][steps];
        byte[][] biomes = new byte[columns][steps];

        long start = System.nanoTime();
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> tasks = new ArrayList<>();
            for (int column = 0; column < columns; column++) {
                int c = column;
                tasks.add(pool.submit(() -> {
                    double azimuth = (c + 0.5) / columns * Math.PI * 2, east = Math.sin(azimuth), south = Math.cos(azimuth);
                    for (int s = 0; s < steps; s++) {
                        double arc = (s + 0.5) / steps * Math.PI;
                        double t = Mth.clamp((Math.toDegrees(arc) - BLEND_FROM) / (BLEND_TO - BLEND_FROM), 0, 1);
                        Sample a = t < 1 ? sample(sampler, surface, near, arc * radius, east, south) : null;
                        Sample b = t > 0 ? sample(sampler, surface, far, (Math.PI - arc) * radius, east, south) : null;
                        Sample mixed = a == null ? b : b == null ? a : a.crossfade(b, t);
                        int y = Math.max(WATERLINE, Mth.floor(mixed.height));
                        var biome = source.biomeAtClimate(new Climate.TargetPoint(mixed.t, mixed.h, mixed.c, mixed.e,
                                Climate.quantizeCoord((float) Mth.clamp(-1.5 + 0.015 * y, -1, 1)), mixed.w));
                        String name = biome.unwrapKey().orElseThrow().location().getPath();
                        heights[c][s] = (short) Math.round(mixed.height);
                        biomes[c][s] = (byte) (int) ids.computeIfAbsent(name, key -> {
                            synchronized (names) {
                                names.add(key);
                                return names.size() - 1;
                            }
                        });
                    }
                }));
            }
            for (Future<?> task : tasks) task.get();
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IOException("Far shore survey failed", e);
        }
        Agartha.LOGGER.info("[FarShoreSurvey] sampled {}x{} in {} ms", columns, steps, (System.nanoTime() - start) / 1_000_000L);

        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(dir.resolve("far_shore_survey.bin")), 1 << 20))) {
            out.writeInt(columns);
            out.writeInt(steps);
            out.writeInt(radius);
            out.writeInt(names.size());
            for (String name : names) out.writeUTF(name);
            for (byte[] row : biomes) out.write(row);
            for (short[] row : heights) for (short height : row) out.writeShort(height);
        }
        JsonObject report = new JsonObject();
        report.addProperty("columns", columns);
        report.addProperty("steps", steps);
        report.addProperty("radius", radius);
        report.addProperty("sample_ms", (System.nanoTime() - start) / 1_000_000L);
        if (samples > 0) writePalette(level, dir, near, radius, names, biomes, samples, report);
        return report;
    }

    private static JsonObject reuse(ServerLevel level, Path dir, Path survey, double[] near, int samples) throws IOException {
        List<String> names = new ArrayList<>();
        byte[][] biomes;
        int radius;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(survey), 1 << 20))) {
            int columns = in.readInt(), steps = in.readInt();
            radius = in.readInt();
            for (int i = in.readInt(); i > 0; i--) names.add(in.readUTF());
            biomes = new byte[columns][steps];
            for (byte[] row : biomes) in.readFully(row);
        }
        Files.copy(survey, dir.resolve("far_shore_survey.bin"));
        JsonObject report = new JsonObject();
        report.addProperty("reused", survey.toString());
        Path palette = survey.resolveSibling("far_shore_palette.json");
        if (Files.exists(palette)) Files.copy(palette, dir.resolve("far_shore_palette.json"));
        writePalette(level, dir, near, radius, names, biomes, samples, report);
        return report;
    }

    private static void writePalette(ServerLevel level, Path dir, double[] near, int radius, List<String> names,
                                     byte[][] biomes, int samples, JsonObject report) throws IOException {
        JsonObject palette = palette(level, dir.resolve("far_shore_palette.json"), near, radius, names, biomes, samples);
        report.addProperty("palette_biomes", palette.getAsJsonObject("biomes").size());
    }

    /** The survey runs inside one server tick, so chunks it is done with only unload when told to. */
    private static void unloadChunks(ServerLevel level) {
        var chunks = level.getChunkSource();
        for (int i = 0; i < 30; i++) {
            chunks.tick(() -> true, false);
            while (chunks.pollTask()) { }
        }
    }

    private static double[] point(String text) {
        String[] parts = text.split(",");
        return new double[]{Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim())};
    }

    private record Sample(long t, long h, long c, long e, long w, double height) {
        /** Equal-power, so the band keeps the climate's spread and with it the usual biomes. */
        Sample crossfade(Sample o, double x) {
            double eased = x * x * (3 - 2 * x) * Math.PI / 2, a = Math.cos(eased), b = Math.sin(eased);
            return new Sample(mix(t, o.t, a, b), mix(h, o.h, a, b), mix(c, o.c, a, b), mix(e, o.e, a, b), mix(w, o.w, a, b),
                    WATERLINE + (height - WATERLINE) * a + (o.height - WATERLINE) * b);
        }

        private static long mix(long p, long q, double a, double b) {
            return Math.round(Mth.clamp(p * a + q * b, -10_000, 10_000));
        }
    }

    private static Sample sample(Climate.Sampler sampler, DensityFunction surface, double[] centre, double distance,
                                 double east, double south) {
        int x = Mth.floor(centre[0] + east * distance), z = Mth.floor(centre[1] + south * distance);
        double height = (surface.compute(new DensityFunction.SinglePointContext(x, 0, z)) - 0.390625 - 1 / 64.0) * 32;
        Climate.TargetPoint p = sampler.sample(x >> 2, WATERLINE >> 2, z >> 2);
        return new Sample(p.temperature(), p.humidity(), p.continentalness(), p.erosion(), p.weirdness(), height);
    }

    /** The top blocks of a few chunks well inside each biome: what the land looks like from across the hollow. */
    private static JsonObject palette(ServerLevel level, Path file, double[] near, int radius, List<String> names, byte[][] biomes, int samples) throws IOException {
        int columns = biomes.length, steps = biomes[0].length;
        JsonObject out = Files.exists(file) ? JsonParser.parseString(Files.readString(file)).getAsJsonObject() : new JsonObject();
        for (String key : new String[]{"blocks", "map_colors"}) if (!out.has(key)) out.add(key, new JsonArray());
        if (!out.has("biomes")) out.add("biomes", new JsonObject());
        JsonArray blockNames = out.getAsJsonArray("blocks"), blockColors = out.getAsJsonArray("map_colors");
        JsonObject byBiome = out.getAsJsonObject("biomes");
        Map<String, Integer> blocks = new HashMap<>();
        for (int i = 0; i < blockNames.size(); i++) blocks.put(blockNames.get(i).getAsString(), i);
        int[] taken = new int[names.size()];
        for (int i = 0; i < taken.length; i++) if (byBiome.has(names.get(i))) taken[i] = byBiome.getAsJsonArray(names.get(i)).size();
        int limit = (int) (BLEND_FROM / 180 * steps);
        for (int margin : new int[]{12, 5, 1}) {
            for (int s = steps / 60; s < limit - margin; s += 5) {
                for (int c = (s * 37) % 23; c < columns; c += 23) {
                    int biome = biomes[c][s];
                    if (taken[biome] >= samples || !interior(biomes, c, s, margin)) continue;
                    double azimuth = (c + 0.5) / columns * Math.PI * 2, distance = (s + 0.5) / steps * Math.PI * radius;
                    int x = Mth.floor(near[0] + Math.sin(azimuth) * distance), z = Mth.floor(near[1] + Math.cos(azimuth) * distance);
                    var chunk = level.getChunk(x >> 4, z >> 4);
                    JsonArray cells = new JsonArray();
                    BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                    for (int i = 0; i < 256; i++) {
                        int bx = chunk.getPos().getBlockX(i & 15), bz = chunk.getPos().getBlockZ(i >> 4);
                        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) - 1;
                        int solid = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz) - 1;
                        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, bx, bz) - 1;
                        for (int y : new int[]{top, solid, floor}) {
                            var state = level.getBlockState(pos.set(bx, y, bz));
                            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                            Integer index = blocks.get(id);
                            if (index == null) {
                                index = blocks.size();
                                blocks.put(id, index);
                                blockNames.add(id);
                                blockColors.add(state.getMapColor(level, pos).col);
                            }
                            cells.add(index);
                        }
                        cells.add(solid - floor);
                    }
                    String name = names.get(biome);
                    if (!byBiome.has(name)) byBiome.add(name, new JsonArray());
                    byBiome.getAsJsonArray(name).add(cells);
                    taken[biome]++;
                    Files.writeString(file, out.toString());
                    unloadChunks(level);
                    Agartha.LOGGER.info("[FarShoreSurvey] {} {}/{}, {} chunks loaded", name, taken[biome], samples,
                            level.getChunkSource().getLoadedChunksCount());
                }
            }
        }
        for (int i = 0; i < taken.length; i++) if (taken[i] == 0) Agartha.LOGGER.warn("[FarShoreSurvey] no chunk for {}", names.get(i));
        return out;
    }

    private static boolean interior(byte[][] biomes, int c, int s, int margin) {
        int columns = biomes.length;
        for (int dc = -margin; dc <= margin; dc += margin)
            for (int ds = -margin; ds <= margin; ds += margin)
                if (biomes[Math.floorMod(c + dc, columns)][Math.max(0, s + ds)] != biomes[c][s]) return false;
        return true;
    }
}
