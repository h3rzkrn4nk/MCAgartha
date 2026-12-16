package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Sparse stratovolcano landmarks as a 2D height offset (blocks above the local surface).
 *
 * <p>A seeded jittered grid proposes candidate centres; the first hosted by Volcano or a
 * volcanic coast (centre and flank probes) hosts a cone. Coastal cones are small cinder cones;
 * inland Volcano cones remain large landmarks. Volcano mostly wins by nearest-climate fallback
 * outside its declared ranges, so a hand-written climate mask cannot match it. The profile is
 * concave (pointed summit), with a bowl-shaped crater and radial gullies. Cones are terrain, so
 * they are seamless across chunks; {@link VolcanoCalderaFeature} only fills the crater.
 */
public final class VolcanoConeDensity implements DensityFunction {
    static final MapCodec<VolcanoConeDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Climate.CODEC.fieldOf("climate").forGetter(d -> d.climate),
            NoiseHolder.CODEC.fieldOf("jitter").forGetter(d -> d.jitter),
            Codec.intRange(128, 2048).optionalFieldOf("cell_size", 352).forGetter(d -> d.cellSize),
            Codec.doubleRange(16, 256).optionalFieldOf("radius", 104.0).forGetter(d -> d.radius),
            Codec.doubleRange(8, 200).optionalFieldOf("height", 92.0).forGetter(d -> d.height),
            Codec.doubleRange(2, 32).optionalFieldOf("crater_radius", 8.0).forGetter(d -> d.craterRadius),
            Codec.doubleRange(0, 60).optionalFieldOf("crater_depth", 15.0).forGetter(d -> d.craterDepth),
            Codec.doubleRange(0, 1).optionalFieldOf("flank_probe", 0.45).forGetter(d -> d.flankProbe)
    ).apply(i, VolcanoConeDensity::new));
    private static final KeyDispatchDataCodec<VolcanoConeDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    /** Profile exponent: >1 gives a broad base and a steep, pointed summit. */
    private static final double PROFILE = 1.75;
    private static final Map<NormalNoise, VolcanoConeDensity> WIRED = new WeakHashMap<>();

    /** A cone: centre, own radius/height/crater (blocks) and 1-3 breach directions, where
     *  the crater rim is notched to lake level and a lava channel runs down the flank. */
    public record Cone(double x, double z, double radius, double height, double craterRadius,
            int gullies, double phase, double[] breaches, double[] flowEnds) {}
    private static final Cone NONE = new Cone(0, 0, 0, 0, 0, 0, 0, new double[0], new double[0]);
    /** Channel depth below the flank at the rim, so the notch depth. Deeper than the crater
     *  bowl's lowest rim column (~4.4 below the peak), so the notch sets the lake level. */
    public static final double NOTCH_DEPTH = 5.5;
    /** Fraction of the radius where the channel (and its lava) ends. */
    public static final double FLOW_END = 0.95;

    private final Climate climate;
    private final NoiseHolder jitter;
    private final int cellSize;
    private final double radius, maxRadius, height, craterRadius, craterDepth, flankProbe;
    private static final double MAX_RADIUS_SCALE = 1.3, MAX_HEIGHT_SCALE = 1.35;
    /** Cones by grid cell. Shared by every instance mapped from one world's noises: a cone is fixed by
     *  the seed's noises alone, and each chunk (and each single-column height query) maps its own
     *  instance, which used to work out its nine cells again, five biome probes per candidate. */
    private Map<Long, Cone> cells = new ConcurrentHashMap<>();
    private static final Map<NormalNoise, Map<Long, Cone>> SHARED_CELLS = new WeakHashMap<>();
    /** The last 3x3 neighbourhood each thread asked for: neighbouring columns share it. */
    private static final ThreadLocal<Neighbourhood> RECENT = ThreadLocal.withInitial(Neighbourhood::new);

    private static final class Neighbourhood {
        Map<Long, Cone> cells;
        int cellSize, cx, cz;
        final Cone[] cones = new Cone[9];
    }

    public VolcanoConeDensity(Climate climate, NoiseHolder jitter, int cellSize, double radius,
            double height, double craterRadius, double craterDepth, double flankProbe) {
        this.climate = climate; this.jitter = jitter; this.cellSize = cellSize; this.radius = radius; this.maxRadius = Math.min(radius * MAX_RADIUS_SCALE, cellSize * 0.45);
        this.height = height; this.craterRadius = craterRadius; this.craterDepth = craterDepth; this.flankProbe = flankProbe;
    }

    /** The router's climate inputs as pure noise expressions (no column caches). */
    public record Climate(DensityFunction temperature, DensityFunction humidity, DensityFunction continentalness,
            DensityFunction erosion, DensityFunction weirdness) {
        static final Codec<Climate> CODEC = RecordCodecBuilder.create(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(Climate::temperature),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("humidity").forGetter(Climate::humidity),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continentalness").forGetter(Climate::continentalness),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(Climate::erosion),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("weirdness").forGetter(Climate::weirdness)
        ).apply(i, Climate::new));
        Climate mapAll(Visitor v) {
            return new Climate(temperature.mapAll(v), humidity.mapAll(v), continentalness.mapAll(v), erosion.mapAll(v), weirdness.mapAll(v));
        }
        /** Same selection as the dimension's biome source, at surface depth. */
        boolean isVolcano(double x, double z) {
            var biome = surfaceBiome(x, z);
            return biome != null && biome.is(VOLCANO);
        }
        /** Whether the lava feature runs here: Volcano, Ember Basin, a volcanic coast, or the sea
         *  (coastal cones stand partly in ocean biomes; lava stops at the water itself). */
        boolean hasLavaFeature(double x, double z) {
            String path = surfacePath(x, z);
            return path.equals("volcano") || path.equals("ember_basin") || VOLCANIC_COAST.contains(path)
                    || OCEANS.contains(path);
        }
        /** Cone host class at a point: 2 Volcano, 1 volcanic coast, 0 otherwise. */
        int coneHost(double x, double z) {
            String path = surfacePath(x, z);
            return path.equals("volcano") ? 2 : VOLCANIC_COAST.contains(path) ? 1 : 0;
        }
        /** A coastal cone's flanks may stand in the sea or neighbouring volcanic biomes. */
        boolean coastalFlank(double x, double z) {
            String path = surfacePath(x, z);
            return path.equals("volcano") || path.equals("ember_basin") || VOLCANIC_COAST.contains(path) || OCEANS.contains(path);
        }
        private String surfacePath(double x, double z) {
            var biome = surfaceBiome(x, z);
            return biome == null ? "" : biome.unwrapKey().map(k -> k.location().getPath()).orElse("");
        }
        private net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> surfaceBiome(double x, double z) {
            AgarthaBiomeSource source = AgarthaBiomeSource.latest();
            if (source == null) return null;
            var p = new SinglePointContext((int) x, 0, (int) z);
            var point = net.minecraft.world.level.biome.Climate.target((float) temperature.compute(p), (float) humidity.compute(p),
                    (float) continentalness.compute(p), (float) erosion.compute(p), SURFACE_DEPTH, (float) weirdness.compute(p));
            return source.biomeAtClimate(point);
        }
    }
    /** Router depth at a typical apron surface (Y~112): clamp(-1.5 + 0.015y). */
    private static final float SURFACE_DEPTH = 0.18F;
    private static final int CANDIDATES = 12;
    private static final java.util.Set<String> VOLCANIC_COAST = java.util.Set.of("volcanic_beach", "volcanic_cliffs");
    private static final java.util.Set<String> OCEANS = java.util.Set.of("deep_ocean", "warm_ocean", "kelp_forest",
            "ocean_shelf", "coral_reef", "icy_seas", "dreaming_ocean");
    private static final double[] SHRINK = {1.0, 0.75, 0.55};
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> VOLCANO =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "volcano"));
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> EMBER_BASIN =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "ember_basin"));

    /** The wired instance for a world's jitter noise, for the crater feature. */
    public static VolcanoConeDensity forNoise(NormalNoise noise) {
        synchronized (WIRED) { return WIRED.get(noise); }
    }

    public NoiseHolder jitter() { return jitter; }
    /** Largest footprint any cone can have. */
    public double maxRadius() { return maxRadius; }

    /** World-seeded uniform value in [0,1) from the jitter noise's fine digits. */
    private double hash(double a, double b, double c) {
        double v = jitter.noise().getValue(a, b, c);
        double f = Math.abs(v) * 7919.0;
        return f - Math.floor(f);
    }

    private boolean flankOk(boolean coastal, double x, double z) {
        return coastal ? climate.coastalFlank(x, z) : climate.isVolcano(x, z);
    }

    public Cone cell(int cx, int cz) {
        long key = ((long) cx << 32) ^ (cz & 0xffffffffL);
        Cone cached = cells.get(key);
        if (cached != null) return cached;
        Cone cone = NONE;
        if (jitter.noise() != null) {
            // Many candidates, and each shrinks until it fits: small or ragged Volcano
            // regions still get a (smaller) cone instead of staying a flat basalt plain.
            double bx = 0, bz = 0, px = 0, pz = 0, coneRadius = 0, full = 0;
            boolean coastal = false;
            int flank = 0;
            for (int k = 0; k < CANDIDATES && flank < 3; k++) {
                bx = cx * 1031.37 + k * 97.13; bz = cz * 1031.37 - k * 61.71;
                px = (cx + 0.2 + 0.6 * hash(bx, 11.0, bz)) * cellSize;
                pz = (cz + 0.2 + 0.6 * hash(bx, 23.0, bz)) * cellSize;
                int host = climate.coneHost(px, pz);
                // Volcanic coasts get calderas too, in about half of the cells they cross;
                // their flanks may stand in the sea.
                if (host == 0 || (host == 1 && hash(bx, 97.0, bz) > 0.5)) continue;
                coastal = host == 1;
                double size = hash(bx, 59.0, bz);
                full = Math.min(maxRadius, radius * (coastal ? 0.12 + 0.18 * size : inlandScale(size, hash(bx, 61.0, bz))));
                for (double scale : SHRINK) {
                    // The centre and at least three of four flank probes must select Volcano,
                    // so cones stand inside the biome rather than on its border.
                    coneRadius = full * scale;
                    double r = coneRadius * flankProbe;
                    flank = 0;
                    if (flankOk(coastal, px + r, pz)) flank++;
                    if (flankOk(coastal, px - r, pz)) flank++;
                    if (flankOk(coastal, px, pz + r)) flank++;
                    if (flankOk(coastal, px, pz - r)) flank++;
                    if (flank >= 3) break;
                }
            }
            {
                if (flank >= 3) {
                    // Shrunken cones keep their slope; coastal cones use cinder-cone dimensions.
                    double h = coastal
                            ? height * (0.18 + 0.12 * hash(bx, 37.0, bz)) * (coneRadius / full)
                            : inlandHeight(coneRadius, hash(bx, 37.0, bz), hash(bx, 43.0, bz));
                    // Some of the broadest cones collapsed into wide calderas.
                    double caldera = !coastal && coneRadius > radius * 0.95 && hash(bx, 47.0, bz) < 0.45 ? 1.8 : 1.0;
                    double crater = Math.max(coastal ? 3 : 5,
                            caldera * craterRadius * (0.8 + 0.5 * hash(bx, 67.0, bz)) * Math.sqrt(coneRadius / radius));
                    // Always at least one breach; some cones spill two or three ways.
                    double b = hash(bx, 71.0, bz);
                    int n = 1 + (b < 0.4 ? 1 : 0) + (b < 0.12 ? 1 : 0);
                    double[] breaches = new double[n];
                    double first = hash(bx, 79.0, bz) * Math.PI * 2;
                    for (int i = 0; i < n; i++)
                        breaches[i] = first + i * Math.PI * 2 / n + (hash(bx, 83.0 + i, bz) - 0.5) * 0.8;
                    cone = new Cone(px, pz, coneRadius, h, crater, 9 + (int) (hash(bx, 41.0, bz) * 6),
                            hash(bx, 53.0, bz) * Math.PI * 2, breaches, new double[n]);
                    // Lava only runs where the lava feature runs, so a flow ends cleanly near
                    // the first biome without it instead of leaving dry gaps in the stream.
                    // Chunks run the feature when any of their 3x3 neighbours has the biome,
                    // so lava is safe some way past the edge. Every breach carries lava at
                    // least well down from the rim.
                    for (int i = 0; i < n; i++) {
                        double end = FLOW_END * coneRadius;
                        for (double d = crater + 4; d < end; d += 4) {
                            double[] xz = breachPoint(cone, i, d);
                            if (!climate.hasLavaFeature(xz[0], xz[1])) { end = d + 6; break; }
                        }
                        cone.flowEnds()[i] = Math.max(Math.min(end, FLOW_END * coneRadius), crater + 0.35 * coneRadius);
                    }
                }
            }
        }
        if (cells.size() > 16384) cells.clear();
        cells.put(key, cone);
        return cone;
    }

    /** Inland cone radius as a fraction of the reference radius, in three size classes:
     *  cinder cones (30%), mid-sized cones (45%) and giants (25%). */
    static double inlandScale(double sizeClass, double within) {
        if (sizeClass < 0.30) return 0.28 + 0.20 * within;
        if (sizeClass < 0.75) return 0.55 + 0.35 * within;
        return 0.95 + 0.35 * within;
    }

    /** Inland cone height: grows with the radius (shrunken cones keep their slope), with a
     *  per-cone steepness; about one cone in six is a squat shield instead of a spire. */
    private double inlandHeight(double coneRadius, double steep, double shield) {
        double h = height * (0.3 + 0.9 * coneRadius / radius) * (0.8 + 0.4 * steep);
        if (shield < 0.17) h *= 0.6;
        return Math.min(h, height * MAX_HEIGHT_SCALE);
    }

    /** All cones whose grid cell lies within {@code cellRadius} cells of (x, z); for validation. */
    public java.util.List<Cone> conesAround(double x, double z, int cellRadius) {
        int cx = Math.floorDiv((int) Math.floor(x), cellSize), cz = Math.floorDiv((int) Math.floor(z), cellSize);
        java.util.List<Cone> out = new java.util.ArrayList<>();
        for (int dx = -cellRadius; dx <= cellRadius; dx++) for (int dz = -cellRadius; dz <= cellRadius; dz++) {
            Cone c = cell(cx + dx, cz + dz);
            if (c.radius() > 0) out.add(c);
        }
        return out;
    }

    /** Whether the biome source selects Volcano at a point; for validation. */
    public boolean volcanoAt(int x, int z) { return climate.isVolcano(x, z); }

    /** The cone whose footprint contains (x, z), or null. */
    public Cone coneNear(double x, double z) {
        int cx = Math.floorDiv((int) Math.floor(x), cellSize), cz = Math.floorDiv((int) Math.floor(z), cellSize);
        Neighbourhood near = RECENT.get();
        Map<Long, Cone> cells = this.cells;
        if (near.cells != cells || near.cellSize != cellSize || near.cx != cx || near.cz != cz) {
            int i = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) near.cones[i++] = cell(cx + dx, cz + dz);
            near.cx = cx;
            near.cz = cz;
            near.cellSize = cellSize;
            near.cells = cells;
        }
        Cone best = null; double bestD = Double.MAX_VALUE;
        for (Cone c : near.cones) {
            if (c.radius() <= 0) continue;
            double d = Math.hypot(x - c.x(), z - c.z());
            if (d < c.radius() && d < bestD) { bestD = d; best = c; }
        }
        return best;
    }

    /** Height offset of a cone at a point: pointed concave flank, crater bowl, radial
     *  gullies, and breach channels (rim notch + flank channel) carved below it. */
    public double heightAt(Cone c, double x, double z) {
        double d = Math.hypot(x - c.x(), z - c.z());
        double radius = c.radius(), crater = c.craterRadius();
        if (d >= radius) return 0;
        double peak = c.height();
        double h;
        if (d <= crater) {
            double t = d / crater;
            h = peak - craterDepth * (1 - t * t);
        } else {
            double t = (radius - d) / (radius - crater);
            h = peak * Math.pow(t, PROFILE);
            double angle = Math.atan2(z - c.z(), x - c.x());
            double rib = 0.5 + 0.5 * Math.sin(angle * c.gullies() + c.phase());
            // Gullies deepen downslope and vanish at the rim so the crater stays closed.
            h *= 1 - 0.14 * rib * rib * rib * Math.min(1, (d - crater) / (radius * 0.35));
        }
        double carve = channelDepth(c, x, z);
        if (carve <= 0) return h;
        // In the crater the notch caps the rim at lake level; on the flank the channel
        // is cut into the surface, so its bed falls steadily from the notch downhill.
        return d <= crater ? Math.min(h, peak - carve) : h - carve;
    }

    /** Point on breach {@code i}'s channel centreline at distance {@code d} from the centre. */
    public double[] breachPoint(Cone c, int i, double d) {
        double a = breachAngle(c, i, d);
        return new double[] {c.x() + Math.cos(a) * d, c.z() + Math.sin(a) * d};
    }

    private static double breachAngle(Cone c, int i, double d) {
        // A gentle meander that grows downslope; zero at the rim so the notch is radial.
        return c.breaches()[i] + 0.15 * Math.sin(d / 19.0 + c.phase() * 3 + i) * Math.min(1, d / (0.5 * c.radius()));
    }

    /** Channel depth where the channel carries lava (up to each breach's flow end); 0 elsewhere. */
    public double lavaDepth(Cone c, double x, double z) { return channel(c, x, z, true); }

    /** Channel depth below the natural surface at (x, z); 0 outside every breach channel.
     *  Full depth on the centreline, parabolic to 0 at the banks. */
    public double channelDepth(Cone c, double x, double z) { return channel(c, x, z, false); }

    private double channel(Cone c, double x, double z, boolean lavaOnly) {
        double d = Math.hypot(x - c.x(), z - c.z());
        double crater = c.craterRadius(), end = FLOW_END * c.radius() + 6;
        if (d < crater - 2.5 || d >= end) return 0;
        double angle = Math.atan2(z - c.z(), x - c.x());
        double best = 0;
        for (int i = 0; i < c.breaches().length; i++) {
            double diff = Math.IEEEremainder(angle - breachAngle(c, i, d), Math.PI * 2);
            double width = 1.8 + 2.4 * d / c.radius();
            double off = Math.abs(diff) * d;
            if (off >= width || (lavaOnly && d > c.flowEnds()[i])) continue;
            double along = Math.clamp((d - crater) / (end - crater), 0, 1);
            // NOTCH_DEPTH at the rim, 1.5 at the flow end, fading out over the last blocks.
            double depth = (NOTCH_DEPTH - (NOTCH_DEPTH - 1.5) * along) * Math.min(1, (end - d) / 6.0);
            double q = off / width;
            best = Math.max(best, depth * (1 - q * q));
        }
        return best;
    }

    @Override public double compute(FunctionContext context) {
        double x = context.blockX(), z = context.blockZ();
        Cone c = coneNear(x, z);
        return c == null ? 0 : heightAt(c, x, z);
    }

    @Override public void fillArray(double[] output, ContextProvider provider) { provider.fillAllDirectly(output, this); }

    @Override public DensityFunction mapAll(Visitor visitor) {
        VolcanoConeDensity mapped = new VolcanoConeDensity(climate.mapAll(visitor), visitor.visitNoise(jitter),
                cellSize, radius, height, craterRadius, craterDepth, flankProbe);
        if (mapped.jitter.noise() != null) {
            synchronized (WIRED) { WIRED.putIfAbsent(mapped.jitter.noise(), mapped); }
            synchronized (SHARED_CELLS) {
                mapped.cells = SHARED_CELLS.computeIfAbsent(mapped.jitter.noise(), n -> new ConcurrentHashMap<>());
            }
        }
        return visitor.apply(mapped);
    }

    @Override public double minValue() { return 0; }
    @Override public double maxValue() { return height * MAX_HEIGHT_SCALE; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
