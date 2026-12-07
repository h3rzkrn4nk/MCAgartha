package dev.agartha.validation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.agartha.world.PolarMawFeature;
import dev.agartha.world.PolarMawLocator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Polar Compass check, enabled with -Dagartha.validate.compass=true: predicts Maw sites near
 *  a point, generates those chunks and compares; also times a full nearest-Maw search. */
final class CompassValidation {
    private CompassValidation() {}

    /** One server tick between compass updates while background predictions run. */
    private static void pause() {
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static JsonObject run(MinecraftServer server) {
        JsonObject out = run(server.overworld(), 12);
        ServerLevel agartha = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha", "agartha")));
        if (agartha != null) out.add("agartha", run(agartha, 6));
        return out;
    }

    private static JsonObject run(ServerLevel level, int samples) {
        JsonObject out = new JsonObject();
        BlockPos origin = new BlockPos(3000, 64, 3000);
        long seed = level.getSeed();
        int chance = PolarMawLocator.chance(level);

        long start = System.nanoTime();
        PolarMawLocator.Result result;
        int calls = 0;
        do { result = PolarMawLocator.nearest(level, origin); calls++; pause(); } while (!result.done() && calls < 10_000);
        out.addProperty("search_ms", (System.nanoTime() - start) / 1_000_000L);
        out.addProperty("search_calls", calls);
        result.maw().ifPresent(p -> { JsonArray a = new JsonArray(); a.add(p.getX()); a.add(p.getZ()); out.add("nearest", a); });
        out.addProperty("search_done", result.done());
        // The compass's target must be a real Maw once its chunks generate.
        result.maw().ifPresent(p -> {
            int cx = p.getX() >> 4, cz = p.getZ() >> 4;
            for (int gx = cx - 1; gx <= cx + 1; gx++) for (int gz = cz - 1; gz <= cz + 1; gz++)
                level.getChunkSource().getChunk(gx, gz, ChunkStatus.FULL, true);
            out.addProperty("nearest_generated", PolarMawFeature.hasGeneratedMaw(level, p.getX(), p.getZ()));
            out.addProperty("nearest_distance", Math.sqrt(p.distToLowCornerSqr(origin.getX(), p.getY(), origin.getZ())));
        });
        start = System.nanoTime();
        PolarMawLocator.nearest(level, origin);
        out.addProperty("cached_search_ms", (System.nanoTime() - start) / 1_000_000L);
        // Warm searches from fresh places: worst single call (one server tick) and total.
        JsonArray warm = new JsonArray();
        for (int i = 1; i <= 6; i++) {
            BlockPos from = new BlockPos(-6000 + i * 1700, 64, 5000 - i * 1300);
            long total = 0, worst = 0; int n = 0;
            PolarMawLocator.Result r;
            do {
                long t = System.nanoTime(); r = PolarMawLocator.nearest(level, from); t = System.nanoTime() - t;
                total += t; worst = Math.max(worst, t); n++;
                if (!r.done()) pause();
            } while (!r.done() && n < 10_000);
            JsonObject w = new JsonObject();
            w.addProperty("calls", n); w.addProperty("worst_call_ms", worst / 1e6); w.addProperty("server_thread_total_ms", total / 1e6);
            w.addProperty("wall_ms_until_settled", n * 50);
            w.addProperty("found", r.maw().isPresent());
            warm.add(w);
        }
        out.add("warm_searches", warm);
        // Share of random chunk centres whose site passes the Maw checks: Maw density is this
        // share divided by the placement chance (1 chunk in `chance`).
        var random = new java.util.SplittableRandom(seed);
        int sites = 0, siteSamples = Integer.getInteger("agartha.validate.compass_sites", 3000);
        for (int i = 0; i < siteSamples; i++)
            if (PolarMawFeature.predictSite(level, (random.nextInt(-3000, 3000) << 4) + 8, (random.nextInt(-3000, 3000) << 4) + 8)) sites++;
        out.addProperty("site_samples", siteSamples);
        out.addProperty("site_acceptance", sites / (double) siteSamples);
        out.addProperty("maws_per_million_chunks", 1e6 * sites / (double) siteSamples / chance);
        if (level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            // Measure density inside the snowy and icy biomes that can host a Maw.
            var generator = level.getChunkSource().getGenerator();
            var sampler = level.getChunkSource().randomState().sampler();
            int cold = 0, coldSites = 0;
            for (int i = 0; i < 400_000 && cold < 600; i++) {
                int x = (random.nextInt(-3000, 3000) << 4) + 8, z = (random.nextInt(-3000, 3000) << 4) + 8;
                var biome = generator.getBiomeSource().getNoiseBiome(x >> 2, 80 >> 2, z >> 2, sampler);
                if (!biome.is(PolarMawFeature.OVERWORLD_MAW_BIOMES)) continue;
                cold++;
                if (PolarMawFeature.predictSite(level, x, z)) coldSites++;
            }
            out.addProperty("cold_land_site_samples", cold);
            out.addProperty("cold_land_site_acceptance", cold == 0 ? 0 : coldSites / (double) cold);
            out.addProperty("cold_land_maws_per_million_chunks", cold == 0 ? 0 : 1e6 * coldSites / (double) cold / chance);
        }
        if (level.dimension().identifier().getPath().equals("agartha")) {
            // Agartha Maws only form in Frostspire Ranges: density where a player meets them.
            var generator = level.getChunkSource().getGenerator();
            var sampler = level.getChunkSource().randomState().sampler();
            int frost = 0, frostSites = 0;
            for (int i = 0; i < 400_000 && frost < 600; i++) {
                int x = (random.nextInt(-3000, 3000) << 4) + 8, z = (random.nextInt(-3000, 3000) << 4) + 8;
                if (!generator.getBiomeSource().getNoiseBiome(x >> 2, 130 >> 2, z >> 2, sampler)
                        .is(PolarMawFeature.FROSTSPIRE)) continue;
                frost++;
                if (PolarMawFeature.predictSite(level, x, z)) frostSites++;
            }
            out.addProperty("frostspire_site_samples", frost);
            out.addProperty("frostspire_site_acceptance", frost == 0 ? 0 : frostSites / (double) frost);
            out.addProperty("frostspire_maws_per_million_chunks", frost == 0 ? 0 : 1e6 * frostSites / (double) frost / chance);
        }
        start = System.nanoTime();
        for (int i = 0; i < 50; i++) PolarMawFeature.predictSite(level, 20_000 + i * 160, -20_000);
        out.addProperty("predict_site_avg_ms", (System.nanoTime() - start) / 1e6 / 50);

        int predictedYes = 0, confirmedYes = 0, predictedNo = 0, falseNegatives = 0;
        JsonArray protrusions = new JsonArray();
        JsonArray misses = new JsonArray();
        BlockPos generationOrigin = origin;
        if (level.dimension().identifier().getPath().equals("agartha")) {
            var frostspire = level.findClosestBiome3d(biome -> biome.is(PolarMawFeature.FROSTSPIRE),
                    origin.atY(130), 24_000, 64, 32);
            if (frostspire != null) generationOrigin = frostspire.getFirst();
        }
        int oc = generationOrigin.getX() >> 4, oz = generationOrigin.getZ() >> 4;
        for (int r = 0; r <= 160 && (predictedYes < samples || predictedNo < samples); r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                int cx = oc + dx, cz = oz + dz;
                if (!PolarMawLocator.isMawChunk(seed, cx, cz, chance)) continue;
                int x = (cx << 4) + 8, z = (cz << 4) + 8;
                boolean predicted = PolarMawFeature.predictSite(level, x, z);
                if (predicted ? predictedYes >= samples : predictedNo >= samples) continue;
                for (int gx = cx - 1; gx <= cx + 1; gx++) for (int gz = cz - 1; gz <= cz + 1; gz++)
                    level.getChunkSource().getChunk(gx, gz, ChunkStatus.FULL, true);
                boolean actual = PolarMawFeature.hasGeneratedMaw(level, x, z);
                if (predicted) { predictedYes++; if (actual) confirmedYes++; } else { predictedNo++; if (actual) falseNegatives++; }
                if (actual) protrusions.add(wallProtrusion(level, x, z));
                if (predicted != actual) {
                    JsonObject m = new JsonObject();
                    m.addProperty("x", x); m.addProperty("z", z); m.addProperty("predicted", predicted);
                    var gen = level.getChunkSource().getGenerator(); var rs = level.getChunkSource().randomState();
                    var H = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
                    int ps = gen.getFirstFreeHeight(x, z, H, level, rs), as = level.getHeight(H, x, z);
                    m.addProperty("pred_surface", ps); m.addProperty("actual_surface", as);
                    m.addProperty("pred_floor", gen.getFirstFreeHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs));
                    m.addProperty("pred_biome", gen.getBiomeSource().getNoiseBiome(x >> 2, (ps - 1) >> 2, z >> 2, rs.sampler()).getRegisteredName());
                    m.addProperty("actual_biome", level.getBiome(new BlockPos(x, as - 1, z)).getRegisteredName());
                    m.addProperty("actual_block_below", level.getBlockState(new BlockPos(x, as - 1, z)).toString());
                    JsonArray hs = new JsonArray();
                    for (int sx = -6; sx <= 6; sx += 3) for (int sz = -6; sz <= 6; sz += 3)
                        hs.add(gen.getFirstFreeHeight(x + sx, z + sz, H, level, rs) + "/" + level.getHeight(H, x + sx, z + sz));
                    m.add("pred/actual_heights", hs);
                    boolean village = false;
                    for (int sx = -8; sx <= 8; sx += 4) for (int sz = -8; sz <= 8; sz += 4)
                        village |= level.structureManager().getStructureWithPieceAt(new BlockPos(x + sx, as, z + sz),
                                net.minecraft.tags.StructureTags.VILLAGE).isValid();
                    m.addProperty("village", village);
                    misses.add(m);
                }
            }
        }
        out.addProperty("predicted_maw", predictedYes);
        out.addProperty("predicted_maw_confirmed", confirmedYes);
        out.addProperty("predicted_none", predictedNo);
        out.addProperty("predicted_none_but_maw", falseNegatives);
        out.add("mismatches", misses);
        out.add("maw_wall_protrusion", protrusions);
        return out;
    }

    /** How far a generated Maw's walls stand above the terrain around it: for every column
     *  within 14 blocks whose top block is a Maw wall material (snow block or packed ice), the
     *  height above the noise terrain there, which the Maw was built on. Reports the largest
     *  value and how many columns stand 2 or more blocks proud. */
    private static JsonObject wallProtrusion(ServerLevel level, int x, int z) {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        var type = net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        int worst = 0, proud = 0, walls = 0, minGround = Integer.MAX_VALUE, maxGround = Integer.MIN_VALUE;
        for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++) {
            int cx = x + dx, cz = z + dz;
            int before = generator.getFirstFreeHeight(cx, cz, type, level, randomState);
            minGround = Math.min(minGround, before); maxGround = Math.max(maxGround, before);
            int top = level.getHeight(type, cx, cz) - 1;
            var state = level.getBlockState(new BlockPos(cx, top, cz));
            if (!state.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) && !state.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)) continue;
            walls++;
            int height = top + 1 - before;
            worst = Math.max(worst, height);
            if (height >= 2) proud++;
        }
        JsonObject o = new JsonObject();
        o.addProperty("x", x); o.addProperty("z", z);
        o.addProperty("ground_relief", maxGround - minGround);
        o.addProperty("wall_top_columns", walls);
        o.addProperty("max_wall_above_ground", worst);
        o.addProperty("columns_2plus_above_ground", proud);
        return o;
    }
}
