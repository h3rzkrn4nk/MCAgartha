package dev.agartha.world;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/**
 * How leylines shape vegetation. On and near a line (strength at least {@link #NEAR}) every
 * tree with a laced form grows laced and in its larger "_large" shape, and surface
 * vegetation grows two to three times as dense. Just past a line's edge it drops to
 * {@link #EDGE_KEEP} with no extra placements, so the band itself stands out; further away it
 * thins on with distance from the nearest line ({@link #offLineKeep}), down to {@link #FAR_KEEP}.
 * The Verdant Canopy only thins to {@link #OFF_LINE_KEEP}.
 */
public final class LeylineGrowth {
    /** Strength from which vegetation counts as on or near a leyline (~10 blocks from a line). */
    public static final double NEAR = 0.15;
    /** Share of surface vegetation kept off the lines in the Verdant Canopy, which stays lush. */
    public static final double OFF_LINE_KEEP = 0.55;
    /**
     * A line's influence beyond its edge: 1 at {@link #FADE_START} blocks from the centre,
     * easing to 0 at {@link #FAR_DISTANCE}. Vegetation density, the laced chance and the
     * chance of the larger leyline tree shapes all follow it, so a line is found by following
     * the land as it grows lusher rather than seen from afar.
     */
    private static final double FADE_START = 30, FAR_DISTANCE = 1200;
    /** Share of surface vegetation kept just past a line's edge: a clear step down from the
     *  line itself, which keeps everything and adds one or two placements. */
    public static final double EDGE_KEEP = 0.5;
    /** Share of surface vegetation kept from {@link #FAR_DISTANCE} blocks away. */
    public static final double FAR_KEEP = 0.15;
    /** Chance a natural tree of a laced family is laced just past a line's edge (every one on it). */
    public static final double LACED_EDGE = 0.3;
    /** Chance a natural tree of a laced family is laced far from any line. */
    public static final double LACED_FAR = 0.05;
    /** Chance a natural tree grows in its larger leyline shape just past a line's edge (always on it). */
    public static final double BIG_EDGE = 0.2;
    /** Grid of the soft noise that varies the kept share by up to a quarter either way. */
    private static final int NOISE_GRID = 96;
    private static final double NOISE_AMPLITUDE = 0.25;
    private static final ResourceKey<net.minecraft.world.level.biome.Biome> VERDANT_CANOPY = ResourceKey.create(
            Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", "verdant_canopy"));
    private static final class ChunkInfluence {
        long seed;
        int chunkX = Integer.MIN_VALUE, chunkZ;
        double distance;
        boolean mayHaveStrength;
    }
    private static final ThreadLocal<ChunkInfluence> CHUNK = ThreadLocal.withInitial(ChunkInfluence::new);
    /** Strength from which a second extra placement is added (line centre and nodes). */
    private static final double CORE = 0.5;
    private static final int SPREAD = 4;
    /** Vegetal-step features that are terrain or set pieces, never thinned or multiplied. */
    /** Trees and giant mushrooms never start within this many blocks of a node: the
     *  standing-stone ring (radius 7) and its well stay open. */
    public static final double RING_CLEARING = 18.0;
    /** Radius around a node kept free of all vegetation: the well and its sun-inlay rim. */
    public static final double WELL_CLEARING = 3.5;
    private static final List<String> TREE_FEATURES = List.of("tree", "palm", "great_tree", "mushroom", "bush");
    private static final List<String> NOT_VEGETATION = List.of("geyser", "hot_spring", "obsidian", "vent",
            "islands", "crystal", "deposit", "pile_", "dreaming_deep", "cave", "lichen",
            // Few of a cane patch's tries land beside water; thinned, shorelines would have none.
            "sugar_cane");

    private LeylineGrowth() {}

    /** The chunk centre is less than 12 blocks from every column. Include isolated nodes,
     * which contribute strength even when the nearest linked segment is far away. */
    static boolean mayHaveStrength(WorldGenLevel level, BlockPos pos) {
        return chunkInfluence(level, pos).mayHaveStrength;
    }

    public static double strength(WorldGenLevel level, BlockPos pos) {
        if (!mayHaveStrength(level, pos)) return 0;
        return Leylines.forSeed(level.getSeed()).strength(pos.getX() + 0.5, pos.getZ() + 0.5);
    }

    public static boolean near(WorldGenLevel level, BlockPos pos) {
        return strength(level, pos) >= NEAR;
    }

    /** The larger leyline shape of a configured tree, when one exists. */
    public static ResourceKey<ConfiguredFeature<?, ?>> large(WorldGenLevel level, ResourceKey<ConfiguredFeature<?, ?>> key) {
        ResourceLocation id = key.location();
        var large = ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_large"));
        return level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).get(large).isPresent() ? large : key;
    }

    /** Whether a vegetal-step placed feature is vegetation that leylines thin or multiply. */
    public static boolean isVegetation(Holder<ConfiguredFeature<?, ?>> feature) {
        String path = path(feature);
        for (String part : NOT_VEGETATION) if (path.contains(part)) return false;
        return true;
    }

    /**
     * Final placement positions for one surface-vegetation position: none (thinned off a line),
     * itself, or itself plus one or two nearby surface positions on a line. Positions away from
     * the surface (caves, sea floor) pass through unchanged.
     */
    public static boolean isTree(Holder<ConfiguredFeature<?, ?>> feature) {
        String path = path(feature);
        for (String part : TREE_FEATURES) if (path.contains(part)) return true;
        return false;
    }

    private static String path(Holder<ConfiguredFeature<?, ?>> feature) {
        return feature.unwrapKey().map(k -> k.location().getPath()).orElse("");
    }

    /**
     * Share of surface vegetation kept at an off-line position: all of it at a line's edge,
     * thinning smoothly to {@link #FAR_KEEP} far from any line, varied by a soft noise so the
     * thinning is not uniform. The Verdant Canopy keeps {@link #OFF_LINE_KEEP} throughout.
     */
    public static double offLineKeep(WorldGenLevel level, BlockPos pos) {
        if (level.getBiome(pos).is(VERDANT_CANOPY)) return OFF_LINE_KEEP;
        int x = ((pos.getX() >> 4) << 4) + 8, z = ((pos.getZ() >> 4) << 4) + 8;
        return keepFor(level.getSeed(), chunkInfluence(level, pos).distance, x, z);
    }

    /**
     * Chance that a natural tree of a laced family is laced: 1 on or near a line ({@link #near}),
     * falling smoothly to {@link #LACED_FAR} far from any line (one value per chunk).
     */
    public static double lacedChance(WorldGenLevel level, BlockPos pos) {
        return near(level, pos) ? 1 : lacedFor(chunkInfluence(level, pos).distance);
    }

    /** Whether a natural tree here grows in its larger leyline shape: always on or near a line,
     *  else at {@link #BIG_EDGE} times the square of the line's influence, so trees shrink back
     *  sharply at the line's edge and further with distance. */
    public static boolean big(WorldGenLevel level, BlockPos pos, RandomSource random) {
        if (near(level, pos)) return true;
        double i = influence(chunkInfluence(level, pos).distance);
        return i > 0 && random.nextDouble() < BIG_EDGE * i * i;
    }

    /** A line's influence at distance d from its centre, 0..1 (see {@link #FAR_DISTANCE}). */
    static double influence(double d) {
        return 1 - fade(d, FADE_START, FAR_DISTANCE);
    }

    /** Reuse one chunk's geometry per worker, scoped to the exact world seed. */
    private static ChunkInfluence chunkInfluence(WorldGenLevel level, BlockPos pos) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        ChunkInfluence cache = CHUNK.get();
        long seed = level.getSeed();
        if (cache.seed != seed || cache.chunkX != cx || cache.chunkZ != cz) {
            int x = (cx << 4) + 8, z = (cz << 4) + 8;
            cache.distance = distance(seed, x, z);
            cache.mayHaveStrength = cache.distance <= Leylines.LINE_WIDTH + 12
                    || Leylines.forSeed(seed).nodeNear(x, z, Leylines.NODE_RADIUS + 12) != null;
            cache.seed = seed;
            cache.chunkX = cx;
            cache.chunkZ = cz;
        }
        return cache;
    }

    /** Distance from (x, z) to the nearest line's centre; "far" when none runs nearby. */
    static double distance(long seed, double x, double z) {
        double[] p = Leylines.forSeed(seed).nearestPoint(x, z);
        return p == null ? Double.MAX_VALUE : Math.hypot(x - p[0], z - p[1]);
    }

    /** The kept share at (x, z), outside the Verdant Canopy (one value per chunk in worldgen). */
    static double keepAt(long seed, double x, double z) {
        return keepFor(seed, distance(seed, x, z), x, z);
    }

    private static double keepFor(long seed, double d, double x, double z) {
        double keep = FAR_KEEP + (EDGE_KEEP - FAR_KEEP) * influence(d);
        return Math.clamp(keep * (1 + NOISE_AMPLITUDE * noise(seed, x, z)), 0.05, 1.0);
    }

    /** The laced chance at a distance d from the nearest line. */
    static double lacedFor(double d) {
        return LACED_FAR + (LACED_EDGE - LACED_FAR) * influence(d);
    }

    /** Smoothstep from 0 at {@code start} to 1 at {@code end}. */
    private static double fade(double d, double start, double end) {
        double t = Math.clamp((d - start) / (end - start), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** Smooth value noise in -1..1 on a {@link #NOISE_GRID}-block grid. */
    private static double noise(long seed, double x, double z) {
        double gx = x / NOISE_GRID, gz = z / NOISE_GRID;
        int x0 = (int) Math.floor(gx), z0 = (int) Math.floor(gz);
        double fx = gx - x0, fz = gz - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = corner(seed, x0, z0), b = corner(seed, x0 + 1, z0);
        double c = corner(seed, x0, z0 + 1), d = corner(seed, x0 + 1, z0 + 1);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    private static double corner(long seed, int x, int z) {
        long h = seed ^ 0x5DEECE66DL;
        h ^= x * 0x9E3779B97F4A7C15L; h = Long.rotateLeft(h, 27) * 0xBF58476D1CE4E5B9L;
        h ^= z * 0x94D049BB133111EBL; h ^= h >>> 31; h *= 0xD6E8FEB86659FD93L; h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-52 - 1.0;
    }

    /** Whether (x, z) lies on a node's well or its inlay rim, where no vegetation grows. */
    public static boolean inWell(WorldGenLevel level, int x, int z) {
        return Leylines.forSeed(level.getSeed()).nodeNear(x + 0.5, z + 0.5, WELL_CLEARING) != null;
    }

    /** Radius around a node's Wayshrine that no vegetation starts in, so nothing grows over it. */
    public static final double SHRINE_CLEARING = 6.0;

    /** Whether (x, z) lies within {@link #SHRINE_CLEARING} of a node's Wayshrine. */
    public static boolean nearShrine(WorldGenLevel level, int x, int z) {
        return Leylines.forSeed(level.getSeed())
                .nodeNear(x + 0.5 - LeylineFeature.SHRINE_OFFSET, z + 0.5, SHRINE_CLEARING) != null;
    }

    /** Whether (x, z) lies in the clearing around a leyline node. */
    public static boolean inRingClearing(WorldGenLevel level, int x, int z) {
        return Leylines.forSeed(level.getSeed()).nodeNear(x + 0.5, z + 0.5, RING_CLEARING) != null;
    }

    public static void positions(WorldGenLevel level, RandomSource random, BlockPos pos, List<BlockPos> out, boolean tree) {
        if (inWell(level, pos.getX(), pos.getZ()) || nearShrine(level, pos.getX(), pos.getZ())) return;
        if (tree && inRingClearing(level, pos.getX(), pos.getZ())) return;
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ());
        if (Math.abs(pos.getY() - surface) > 1) { out.add(pos); return; }
        double s = strength(level, pos);
        if (s < NEAR) {
            // Off the line: thinned, never multiplied, so the line's band reads as a clear edge.
            if (random.nextDouble() < offLineKeep(level, pos)) out.add(pos);
            return;
        }
        out.add(pos);
        int extra = s >= CORE ? 2 : 1;
        for (int i = 0; i < extra; i++) {
            int x = pos.getX() + random.nextInt(SPREAD * 2 + 1) - SPREAD;
            int z = pos.getZ() + random.nextInt(SPREAD * 2 + 1) - SPREAD;
            if (inWell(level, x, z) || nearShrine(level, x, z) || (tree && inRingClearing(level, x, z))) continue;
            out.add(new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z));
        }
    }
}
