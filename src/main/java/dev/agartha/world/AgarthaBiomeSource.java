package dev.agartha.world;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Preserve vanilla nearest-climate selection inside hard ocean/coast/land bands.
 * Multi-noise ranges are distance targets, not exclusion bounds: without this
 * partition an inland biome can beat a shore entry despite its C range.
 */
public final class AgarthaBiomeSource extends BiomeSource {
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, "agartha");
    public static final MapCodec<AgarthaBiomeSource> CODEC = MultiNoiseBiomeSource.DIRECT_CODEC
            .xmap(AgarthaBiomeSource::new, source -> source.parameters);
    static { SOURCES.register("coastal_multi_noise", () -> CODEC); }

    static final Set<String> OCEANS = Set.of("deep_ocean", "warm_ocean", "kelp_forest",
            "ocean_shelf", "coral_reef", "icy_seas", "dreaming_ocean");
    static final Set<String> COASTS = Set.of("cliffs", "snowy_cliffs", "volcanic_cliffs", "tropics_cliffs",
            "snowy_beach", "tropics_beach", "volcanic_beach", "stony_shore", "reefstrand", "sunlit_shallows");
    private final Climate.ParameterList<Holder<Biome>> parameters;
    private final Climate.ParameterList<Holder<Biome>> oceans;
    private final List<Pair<Climate.ParameterPoint, Holder<Biome>>> dreamingOceans;
    private final Climate.ParameterList<Holder<Biome>> coasts;
    private final Climate.ParameterList<Holder<Biome>> inland;
    private final Climate.ParameterList<Holder<Biome>> inlandWithoutExtremeTerrain;
    private final Holder<Biome> understory, azureCaverns, dreamingDeep;
    /** Cave biomes are selected by their own bands (see biomeAtClimate), never by nearest climate. */
    static final Set<String> CAVES = Set.of("understory", "azure_caverns", "dreaming_deep");
    /** Cave zone split into a deep layer (Y <= ~52) and a high layer (Y ~56-92); weirdness
     *  divides each. Thresholds are land-weirdness percentiles (seeds 24680/12345, see
     *  CaveCensus) chosen so Understory, Dreaming Deep and Azure Caverns each take about a
     *  third of the cave zone: Understory ~57% of the deep layer, Azure ~80% of the high
     *  layer, Dreaming Deep the high-weirdness columns through both. */
    static final long CAVE_DEEP_MAX_DEPTH = Climate.quantizeCoord(-0.70F), CAVE_MAX_DEPTH = Climate.quantizeCoord(-0.075F),
            UNDERSTORY_MAX_WEIRDNESS = Climate.quantizeCoord(0.075F), AZURE_MAX_WEIRDNESS = Climate.quantizeCoord(0.27F);
    /** Continentalness bands: ocean below COAST_MIN_C, coast up to INLAND_MIN_C, inland above. */
    static final long COAST_MIN_C = Climate.quantizeCoord(-0.40F), INLAND_MIN_C = Climate.quantizeCoord(-0.35F);
    /** Hot, dry coasts (Volcanic Beach and Volcanic Cliffs) reach further inland than others, so that
     *  volcano cones find room on them. The extra width grows over {@link #VOLCANIC_COAST_FADE} from the
     *  climate edges in dev/generators/coast_band.py, so the strip widens instead of stepping out. */
    static final long VOLCANIC_COAST_EXTRA_C = Climate.quantizeCoord(0.05F), VOLCANIC_COAST_FADE = Climate.quantizeCoord(0.08F),
            VOLCANIC_COAST_MIN_T = Climate.quantizeCoord(0.38F), VOLCANIC_COAST_MAX_H = Climate.quantizeCoord(0.1F);
    static final Set<String> CLIFFS = Set.of("cliffs", "snowy_cliffs", "volcanic_cliffs", "tropics_cliffs");
    /** Coast entries as [Tmin,Tmax,Hmin,Hmax,Emin,Emax,Dmin,Dmax,Wmin,Wmax,offset], cliffs first. */
    private final double[][] coastCliffs, coastOthers;
    /** Nearest-climate fallback may pick a biome far outside its temperature range where no
     *  entry covers a climate (e.g. Taiga or Mistwood at warm, dry points), which put snowy
     *  biomes beside tropical ones. Such picks are re-chosen among entries within this gap. */
    static final long TEMPERATURE_SLACK = Climate.quantizeCoord(0.15F);
    private final java.util.Map<Holder<Biome>, long[]> temperatureSpan = new java.util.HashMap<>();
    /** Fallback choice per 0.05-wide temperature band: the entries (without extreme terrain)
     *  whose slack-widened temperature range overlaps the band, as an R-tree. A brute-force
     *  scan here cost noticeable biome-stage time. Band overlap admits entries up to 0.05
     *  beyond the slack at band edges. */
    static final long BUCKET_WIDTH = Climate.quantizeCoord(0.05F);
    private final Climate.ParameterList<Holder<Biome>>[] fallbackBuckets;
    /** Biomes whose terrain is made for them alone: they never win outside their own climate. */
    static final Set<String> EXTREME_TERRAIN = Set.of("volcano", "canyon", "razor_cliffs", "jagged_peaks", "inland_jagged_peaks");

    private static volatile AgarthaBiomeSource latest;
    /** The most recently decoded Agartha biome source (datapack-defined, identical per world). */
    public static AgarthaBiomeSource latest() { return latest; }

    public AgarthaBiomeSource(Climate.ParameterList<Holder<Biome>> parameters) {
        this.parameters = parameters;
        // Rare dream seas must match their whole climate cell. Nearest-climate matching
        // would otherwise spread them into ordinary oceans beyond the offshore band.
        dreamingOceans = parameters.values().stream().filter(p -> path(p).equals("dreaming_ocean")).toList();
        oceans = partition(parameters.values().stream().filter(p -> !path(p).equals("dreaming_ocean")).toList(), OCEANS, true);
        coasts = partition(parameters.values(), COASTS, true);
        inland = new Climate.ParameterList<>(parameters.values().stream()
                .filter(p -> !OCEANS.contains(path(p)) && !COASTS.contains(path(p)) && !CAVES.contains(path(p))).toList());
        inlandWithoutExtremeTerrain = new Climate.ParameterList<>(parameters.values().stream()
                .filter(p -> !OCEANS.contains(path(p)) && !COASTS.contains(path(p)) && !CAVES.contains(path(p)))
                .filter(p -> !EXTREME_TERRAIN.contains(path(p))).toList());
        understory = parameters.values().stream().filter(p -> path(p).equals("understory"))
                .findFirst().orElseThrow().getSecond();
        azureCaverns = parameters.values().stream().filter(p -> path(p).equals("azure_caverns"))
                .findFirst().orElseThrow().getSecond();
        dreamingDeep = parameters.values().stream().filter(p -> path(p).equals("dreaming_deep"))
                .findFirst().orElseThrow().getSecond();
        coastCliffs = coasts.values().stream().filter(p -> CLIFFS.contains(path(p))).map(AgarthaBiomeSource::box).toArray(double[][]::new);
        coastOthers = coasts.values().stream().filter(p -> !CLIFFS.contains(path(p))).map(AgarthaBiomeSource::box).toArray(double[][]::new);
        for (var entry : inland.values()) {
            var t = entry.getFirst().temperature();
            temperatureSpan.merge(entry.getSecond(), new long[]{t.min(), t.max()},
                    (a, b) -> new long[]{Math.min(a[0], b[0]), Math.max(a[1], b[1])});
        }
        int buckets = (int) (20000L / BUCKET_WIDTH);
        @SuppressWarnings("unchecked")
        Climate.ParameterList<Holder<Biome>>[] lists = new Climate.ParameterList[buckets];
        for (int b = 0; b < buckets; b++) {
            long lo = -10000L + b * BUCKET_WIDTH, hi = lo + BUCKET_WIDTH;
            var entries = inlandWithoutExtremeTerrain.values().stream().filter(e -> {
                var tp = e.getFirst().temperature();
                return tp.min() - TEMPERATURE_SLACK <= hi && tp.max() + TEMPERATURE_SLACK >= lo;
            }).toList();
            lists[b] = entries.isEmpty() ? null : new Climate.ParameterList<>(entries);
        }
        fallbackBuckets = lists;
        // Every surface list shares one depth range ([0, 1] today), so a surface point's
        // nearest biome cannot depend on its depth: every candidate gains the same depth term.
        // Then one search per climate column serves every height in it.
        var depths = new java.util.HashSet<List<Long>>();
        for (var list : List.of(oceans, coasts, inland)) {
            for (var entry : list.values()) depths.add(List.of(entry.getFirst().depth().min(), entry.getFirst().depth().max()));
        }
        depthFreeSurface = depths.size() == 1 && !Boolean.getBoolean("agartha.biome_cache.off");
        latest = this;
    }

    /** Whether surface picks may be shared down a column (see the constructor). */
    private final boolean depthFreeSurface;
    /** Per-thread surface picks by climate (temperature, humidity, continentalness, erosion,
     *  weirdness): a biome chunk asks the same column at each of its heights. */
    private final ThreadLocal<SurfaceCache> surfaceCache = ThreadLocal.withInitial(SurfaceCache::new);

    private static final class SurfaceCache {
        static final int SIZE = 64;
        final long[] keys = new long[SIZE * 5];
        @SuppressWarnings("unchecked") final Holder<Biome>[] values = new Holder[SIZE];

        int slot(long t, long h, long c, long e, long w) {
            long x = t * 0x9E3779B97F4A7C15L ^ h * 0xC2B2AE3D27D4EB4FL ^ c * 0x165667B19E3779F9L
                    ^ e * 0xD6E8FEB86659FD93L ^ w * 0xFF51AFD7ED558CCDL;
            return (int) ((x ^ (x >>> 29)) & (SIZE - 1));
        }
    }

    /** The surface pick for {@code point}: oceans, coasts or inland (by continentalness). */
    private Holder<Biome> surfaceBiome(Climate.TargetPoint point) {
        if (!depthFreeSurface) return pickSurface(point);
        long t = point.temperature(), h = point.humidity(), c = point.continentalness(), e = point.erosion(),
                w = point.weirdness();
        SurfaceCache cache = surfaceCache.get();
        int slot = cache.slot(t, h, c, e, w), k = slot * 5;
        long[] keys = cache.keys;
        Holder<Biome> hit = cache.values[slot];
        if (hit != null && keys[k] == t && keys[k + 1] == h && keys[k + 2] == c && keys[k + 3] == e && keys[k + 4] == w) {
            return hit;
        }
        Holder<Biome> picked = pickSurface(point);
        keys[k] = t; keys[k + 1] = h; keys[k + 2] = c; keys[k + 3] = e; keys[k + 4] = w;
        cache.values[slot] = picked;
        return picked;
    }

    private static String path(Pair<Climate.ParameterPoint, Holder<Biome>> entry) {
        return entry.getSecond().unwrapKey().orElseThrow().identifier().getPath();
    }

    private static double[] box(Pair<Climate.ParameterPoint, Holder<Biome>> entry) {
        Climate.ParameterPoint p = entry.getFirst();
        var ranges = List.of(p.temperature(), p.humidity(), p.erosion(), p.depth(), p.weirdness());
        double[] box = new double[11];
        for (int i = 0; i < 5; i++) {
            box[2 * i] = ranges.get(i).min() / 10000.0;
            box[2 * i + 1] = ranges.get(i).max() / 10000.0;
        }
        box[10] = p.offset() / 10000.0;
        return box;
    }

    private static double score(double[][] boxes, double t, double h, double e, double d, double w) {
        double best = Double.MAX_VALUE, v[] = {t, h, e, d, w};
        for (double[] b : boxes) {
            double s = b[10] * b[10];
            for (int i = 0; i < 5; i++) {
                double g = v[i] < b[2 * i] ? b[2 * i] - v[i] : v[i] > b[2 * i + 1] ? v[i] - b[2 * i + 1] : 0;
                s += g * g;
            }
            best = Math.min(best, s);
        }
        return Math.sqrt(best);
    }

    /** Signed climate margin by which a cliff biome wins the coast band (positive: a
     *  cliff wins). Continuous in the climate, so the terrain can take its block-distance
     *  contour and lift exactly the columns that become cliff biomes. */
    public double coastCliffMargin(double t, double h, double e, double d, double w) {
        return score(coastOthers, t, h, e, d, w) - score(coastCliffs, t, h, e, d, w);
    }

    private static Climate.ParameterList<Holder<Biome>> partition(
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> values, Set<String> names, boolean include) {
        var entries = values.stream().filter(p -> names.contains(path(p)) == include).toList();
        if (entries.isEmpty()) throw new IllegalArgumentException("Agartha biome source has an empty coastal partition");
        return new Climate.ParameterList<>(entries);
    }

    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return parameters.values().stream().map(entry -> entry.getSecond());
    }
    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }
    @Override public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        return biomeAtClimate(sampler.sample(x,y,z));
    }
    /** Shared exact climate selection for deterministic headless boundary probes. */
    public Holder<Biome> biomeAtClimate(Climate.TargetPoint point) {
        // The matrix explicitly allows the deepest Understory below every C band.
        // Keep this below its own depth/weirdness thresholds, away from seabeds.
        long c = point.continentalness();
        long depth = point.depth(), weirdness = point.weirdness();
        // Not below the ocean partition: seabeds now reach Y25, inside Understory's depth.
        if (depth <= CAVE_DEEP_MAX_DEPTH && weirdness <= UNDERSTORY_MAX_WEIRDNESS
                && c >= COAST_MIN_C) return understory;
        // Cave biomes fill their own bands directly; nearest-climate matching is only for
        // surface biomes (cave entries are left out of the inland lists). As climate entries
        // they leaked: without its offset Azure Caverns won low surfaces (Y100-112), with it
        // Azure only held Y55-65, and Dreaming Deep won every deep point by nearest match
        // (weirdness 0.12 included), mostly solid stone because its caverns follow W >= 0.55.
        // Under land, everything up to Y ~92 is one of the three; below sea and shore the
        // deep stone keeps the ocean/coast biome above it.
        if (c >= INLAND_MIN_C && depth <= CAVE_MAX_DEPTH) {
            if (depth > CAVE_DEEP_MAX_DEPTH && weirdness <= AZURE_MAX_WEIRDNESS) return azureCaverns;
            return dreamingDeep;
        }
        // Coast band -0.40..-0.35: the shelf below it is ocean, the bank above it inland.
        // (Was -0.42..-0.32, which made beaches and shores several hundred blocks wide
        // where continentalness changes slowly.)
        if (c < COAST_MIN_C) {
            for (var entry : dreamingOceans) {
                var cell = entry.getFirst();
                if (cell.temperature().distance(point.temperature()) == 0
                        && cell.humidity().distance(point.humidity()) == 0
                        && cell.continentalness().distance(c) == 0
                        && cell.erosion().distance(point.erosion()) == 0
                        && cell.depth().distance(depth) == 0
                        && cell.weirdness().distance(weirdness) == 0) return entry.getSecond();
            }
        }
        return surfaceBiome(point);
    }

    /** Continentalness where the coast gives way to inland biomes on the surface, for a temperature and humidity. */
    static long surfaceInlandMinC(long temperature, long humidity) {
        long heat = Math.clamp(temperature - VOLCANIC_COAST_MIN_T, 0, VOLCANIC_COAST_FADE);
        long dryness = Math.clamp(VOLCANIC_COAST_MAX_H - humidity, 0, VOLCANIC_COAST_FADE);
        return INLAND_MIN_C + VOLCANIC_COAST_EXTRA_C * heat * dryness / (VOLCANIC_COAST_FADE * VOLCANIC_COAST_FADE);
    }

    private Holder<Biome> pickSurface(Climate.TargetPoint point) {
        long c = point.continentalness();
        if (c < COAST_MIN_C) return oceans.findValue(point);
        if (c < surfaceInlandMinC(point.temperature(), point.humidity())) return coasts.findValue(point);
        Holder<Biome> selected = inland.findValue(point);
        // Multi-noise ranges are targets, so an extreme biome can otherwise win far
        // outside its own climate (e.g. Volcano in a temperate coastal transition).
        String path = selected.unwrapKey().orElseThrow().identifier().getPath();
        if (path.equals("volcano")
                && (point.temperature() < Climate.quantizeCoord(.48F)
                || point.humidity() > Climate.quantizeCoord(.25F)
                || c < Climate.quantizeCoord(-.12F)
                || point.erosion() > Climate.quantizeCoord(-.05F))) {
            return withinTemperature(inlandWithoutExtremeTerrain.findValue(point), point);
        }
        if (path.equals("canyon") && (point.temperature() < Climate.quantizeCoord(.18F)
                || point.humidity() > Climate.quantizeCoord(-.08F)
                || c < Climate.quantizeCoord(-.12F)
                || point.erosion() > Climate.quantizeCoord(-.32F)))
            return withinTemperature(inlandWithoutExtremeTerrain.findValue(point), point);
        // The blades stand only inside the biome's own climate (razor_mask in generate_terrain.py).
        if (path.equals("razor_cliffs") && (point.temperature() < Climate.quantizeCoord(-.41F)
                || point.temperature() > Climate.quantizeCoord(.06F)
                || point.humidity() > Climate.quantizeCoord(.11F)
                || c < Climate.quantizeCoord(.04F)
                || point.erosion() < Climate.quantizeCoord(-.55F)
                || point.erosion() > Climate.quantizeCoord(-.29F)))
            return withinTemperature(inlandWithoutExtremeTerrain.findValue(point), point);
        if (path.equals("jagged_peaks") && (c < Climate.quantizeCoord(.18F)
                || point.erosion() > Climate.quantizeCoord(-.55F)))
            return withinTemperature(inlandWithoutExtremeTerrain.findValue(point), point);
        if (path.equals("inland_jagged_peaks") && (c < Climate.quantizeCoord(.18F)
                || point.erosion() > Climate.quantizeCoord(-.55F)
                || point.temperature() < Climate.quantizeCoord(0.0F)
                || point.temperature() > Climate.quantizeCoord(.42F)))
            return withinTemperature(inlandWithoutExtremeTerrain.findValue(point), point);
        return withinTemperature(selected, point);
    }

    private Holder<Biome> withinTemperature(Holder<Biome> selected, Climate.TargetPoint point) {
        long t = point.temperature();
        long[] span = temperatureSpan.get(selected);
        if (span == null || (t >= span[0] - TEMPERATURE_SLACK && t <= span[1] + TEMPERATURE_SLACK)) return selected;
        int bucket = Math.clamp((int) Math.floor((t + 10000L) / (double) BUCKET_WIDTH), 0, fallbackBuckets.length - 1);
        var list = fallbackBuckets[bucket];
        return list == null ? selected : list.findValue(point);
    }
}
