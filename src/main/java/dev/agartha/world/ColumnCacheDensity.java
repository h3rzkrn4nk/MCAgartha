package dev.agartha.world;

import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exact, bounded memoization for deterministic density functions independent of Y.
 * Vanilla cache_2d retains only the last column and bypasses its cache in fillArray.
 * A cell sweep revisits columns at every Y, so an expensive surface graph needs
 * all 256 columns. Never use this for Y-dependent or blending-dependent inputs.
 *
 * <p>Columns on the 4-block grid are also kept in a store shared by every chunk of one world's
 * noise: NoiseChunk asks for the preliminary surface there (aquifers sample about 57×57 blocks
 * around each chunk, surface rules the cell corners), and without the store each chunk computed
 * those columns again, as often as it computed its own 256. The store is handed on only through
 * NoiseChunk's own mappings, which keep values unchanged for these inputs; any other mapping
 * (a world's noise wiring above all) starts an empty one.
 */
public final class ColumnCacheDensity implements DensityFunction {
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, "agartha");
    private static final MapCodec<ColumnCacheDensity> MAP_CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter((ColumnCacheDensity value) -> value.input),
            com.mojang.serialization.Codec.STRING.optionalFieldOf("name", "").forGetter((ColumnCacheDensity value) -> value.name)
    ).apply(i, ColumnCacheDensity::new));
    private static final KeyDispatchDataCodec<ColumnCacheDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    static {
        TYPES.register("cache_column", () -> MAP_CODEC);
        TYPES.register("terrain_blend", () -> TerrainBlendDensity.MAP_CODEC);
        TYPES.register("guarded_cave", () -> GuardedCaveDensity.MAP_CODEC);
        TYPES.register("volcano_cone", () -> VolcanoConeDensity.MAP_CODEC);
        TYPES.register("contour_distance", () -> ContourDistanceDensity.MAP_CODEC);
        TYPES.register("coast_cliff_margin", () -> CoastCliffMarginDensity.MAP_CODEC);
        TYPES.register("smooth_band", () -> SmoothBandDensity.MAP_CODEC);
        TYPES.register("staged_noise", () -> StagedNoiseDensity.MAP_CODEC);
    }

    private final DensityFunction input;
    // Label for the optional column-cost profile (AGARTHA_PROFILE_COLUMNS=<output file>).
    private final String name;
    // One tile per worker for the instances a whole world shares; those of a chunk have none (see tile()).
    private final ThreadLocal<Tile> tiles;
    // Both sides must be weak: a chunk-mapped result can itself retain its
    // visitor/NoiseChunk. Strong values here would retain old chunks/worlds.
    private Map<Visitor, WeakReference<DensityFunction>> mappings;

    /** Grid columns shared across chunks and threads; see the class comment. */
    private final GridStore grid;

    public ColumnCacheDensity(DensityFunction input) { this(input, ""); }
    public ColumnCacheDensity(DensityFunction input, String name) { this(input, name, new GridStore(), false); }
    private ColumnCacheDensity(DensityFunction input, String name, GridStore grid, boolean ofChunk) {
        this.input = input;
        this.ofChunk = ofChunk;
        this.tiles = ofChunk ? null : ThreadLocal.withInitial(Tile::new);
        this.name = name;
        this.grid = grid;
    }

    /** A direct-mapped cache of grid columns. Entries are immutable, so a racing reader sees either
     *  a complete entry or none; a lost write only costs a recomputation. */
    private static final class GridStore {
        private static final int BITS = 14;
        private volatile Entry[] slots;

        private Entry[] slots() {
            Entry[] s = slots;
            if (s == null) {
                synchronized (this) {
                    if (slots == null) slots = new Entry[1 << BITS];
                    s = slots;
                }
            }
            return s;
        }

        private static int slot(int x, int z) {
            int h = (x >> 2) * 0x9E3779B1 ^ (z >> 2) * 0x85EBCA77;
            return (h ^ (h >>> 15)) & ((1 << BITS) - 1);
        }
    }

    private record Entry(long key, double value) {}

    /** NoiseChunk wraps its router through method references on itself; nothing else qualifies. */
    private static boolean noiseChunkMapping(Visitor visitor) {
        return visitor.getClass().getName().startsWith("net.minecraft.world.level.levelgen.NoiseChunk$$");
    }

    /** Dev profiling only: exclusive nanoseconds and misses per named cache, written at exit. */
    private static final String PROFILE_OUT = System.getenv("AGARTHA_PROFILE_COLUMNS");
    private static final boolean PROFILE = PROFILE_OUT != null && !PROFILE_OUT.isEmpty();
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.LongAdder[]> COSTS =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final ThreadLocal<long[]> CHILD_NANOS = ThreadLocal.withInitial(() -> new long[1]);
    /** Writes the column-cost profile when enabled; called before the benchmark halts. */
    public static void dumpProfile() {
        if (!PROFILE) return;
        StringBuilder out = new StringBuilder("name\tmisses\texclusive_ms\n");
        COSTS.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[1].sum(), a.getValue()[1].sum()))
                .forEach(e -> out.append(e.getKey()).append('\t').append(e.getValue()[0].sum()).append('\t')
                        .append(e.getValue()[1].sum() / 1_000_000L).append('\n'));
        try { java.nio.file.Files.writeString(java.nio.file.Path.of(PROFILE_OUT), out); } catch (java.io.IOException ignored) { }
    }

    private double computeProfiled(FunctionContext context) {
        long[] child = CHILD_NANOS.get();
        long outerChild = child[0];
        child[0] = 0;
        long start = System.nanoTime();
        double value = input.compute(context);
        long total = System.nanoTime() - start;
        long exclusive = total - child[0];
        child[0] = outerChild + total;
        var cost = COSTS.computeIfAbsent(name.isEmpty() ? "?" : name, k -> new java.util.concurrent.atomic.LongAdder[]{
                new java.util.concurrent.atomic.LongAdder(), new java.util.concurrent.atomic.LongAdder()});
        cost[0].increment();
        cost[1].add(exclusive);
        return value;
    }

    private static final class Tile {
        final Thread thread = Thread.currentThread();
        int chunkX;
        int chunkZ;
        boolean initialized;
        final double[] values = new double[256];
        final boolean[] valid = new boolean[256];
    }

    // Each chunk maps its own instances, and one thread at a time works on a chunk, though not
    // always the same one. Such an instance keeps a single tile, made on first use, and a thread
    // that finds another's tile replaces it. It never writes to a tile it didn't make, so even
    // two threads at once only lose cached values. A tile per thread (in a ThreadLocal) would
    // outlive the chunk in every worker that touched it: hundreds of megabytes at a high render
    // distance, and long garbage collection pauses.
    private final boolean ofChunk;
    private Tile chunkTile;

    private Tile tile() {
        if (!ofChunk) return tiles.get();
        Tile tile = chunkTile;
        if (tile == null || tile.thread != Thread.currentThread()) chunkTile = tile = new Tile();
        return tile;
    }

    @Override public double compute(FunctionContext context) {
        Tile tile = tile();
        int x = context.blockX();
        int z = context.blockZ();
        if (!tile.initialized || tile.chunkX != (x >> 4) || tile.chunkZ != (z >> 4)) {
            tile.chunkX = x >> 4;
            tile.chunkZ = z >> 4;
            tile.initialized = true;
            Arrays.fill(tile.valid, false);
        }
        int index = ((x & 15) << 4) | (z & 15);
        if (!tile.valid[index]) {
            double value;
            if (((x | z) & 3) == 0) {
                Entry[] slots = grid.slots();
                int slot = GridStore.slot(x, z);
                long key = ((long) x << 32) | (z & 0xFFFFFFFFL);
                Entry entry = slots[slot];
                if (entry != null && entry.key == key) {
                    value = entry.value;
                } else {
                    value = PROFILE ? computeProfiled(context) : input.compute(context);
                    slots[slot] = new Entry(key, value);
                }
            } else {
                value = PROFILE ? computeProfiled(context) : input.compute(context);
            }
            tile.values[index] = value;
            tile.valid[index] = true;
        }
        return tile.values[index];
    }

    @Override public void fillArray(double[] output, ContextProvider provider) {
        provider.fillAllDirectly(output, this);
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        synchronized (this) {
            if (mappings == null) mappings = new WeakHashMap<>();
            WeakReference<DensityFunction> reference = mappings.get(visitor);
            DensityFunction existing = reference == null ? null : reference.get();
            if (existing != null) return existing;
            // Map a shared input once for this visitor, BEFORE recursively
            // expanding it again through another holder. Each seed/chunk visitor
            // still gets a fresh cache; sharing never crosses mapping contexts.
            boolean chunk = noiseChunkMapping(visitor);
            GridStore store = chunk ? grid : new GridStore();
            DensityFunction mapped = visitor.apply(new ColumnCacheDensity(input.mapAll(visitor), name, store, chunk));
            mappings.put(visitor, new WeakReference<>(mapped));
            return mapped;
        }
    }

    @Override public double minValue() { return input.minValue(); }
    @Override public double maxValue() { return input.maxValue(); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
