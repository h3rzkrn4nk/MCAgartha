package dev.agartha.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.Agartha;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/** Where Polar Maws are, without generating chunks.
 *
 * <p>Maws used a {@code rarity_filter}, whose roll depends on the decoration random and can
 * only be known by generating the chunk. {@link MawChunkFilter} replaces it with a hash of
 * the world seed and chunk position at the same 1-in-{@code chance} rate, so the Polar
 * Compass can list candidate chunks and test each with {@link PolarMawFeature#predictSite}.
 *
 * <p>Predictions sample noise terrain (a few milliseconds per cold candidate), so they run on
 * a background thread, as chunk generation's own noise sampling does. The server thread only
 * hashes candidate chunks, reads cached results, and confirms candidates whose chunks are
 * loaded against the generated Maw (predictions are re-checked once their chunks load).
 */
public final class PolarMawLocator {
    /** Chunk search radius: 4,096 blocks. */
    public static final int SEARCH_RADIUS_CHUNKS = 256;
    /** Predictions queued per level at once; the rest are queued on later calls. */
    private static final int MAX_PENDING = 64;
    private static final long SALT = 0x6A09E667F3BCC909L;
    private static final int DEFAULT_CHANCE = 23040;
    /** Cache states: predicted from noise terrain, or confirmed against generated chunks. */
    private static final byte UNKNOWN = 0, PREDICTED_MAW = 1, PREDICTED_NONE = 2, MAW = 3, NONE = 4;
    /** Placement chance per dimension, set by each placed feature's polar_maw_chunk filter. */
    private static final Map<String, Integer> CHANCES = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, LevelCache> CACHES = new WeakHashMap<>();
    private static final ExecutorService PREDICTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Agartha Polar Compass");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> AGARTHA =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "agartha"));

    /** Per-level cache. {@code hub} holds Agartha's crossing hub Maw once located. */
    private record LevelCache(Map<Long, Byte> states, Set<Long> pending,
                              java.util.concurrent.atomic.AtomicReference<BlockPos> hub,
                              java.util.concurrent.atomic.AtomicBoolean hubRequested) {
        LevelCache() {
            this(new ConcurrentHashMap<>(), ConcurrentHashMap.newKeySet(),
                    new java.util.concurrent.atomic.AtomicReference<>(), new java.util.concurrent.atomic.AtomicBoolean());
        }
    }

    private PolarMawLocator() {}

    /** The rate set by the dimension's {@code polar_maw_chunk} filter (1 chunk in this many). */
    public static int chance(ServerLevel level) {
        return CHANCES.getOrDefault(level.dimension().location().toString(), DEFAULT_CHANCE);
    }

    /** The Overworld rate (structures placed beside Maws use it during generation, with no level at hand). */
    public static int overworldChance() {
        return CHANCES.getOrDefault("minecraft:overworld", DEFAULT_CHANCE);
    }

    /** The Agartha rate, for structures there. */
    public static int agarthaChance() {
        return CHANCES.getOrDefault("agartha:agartha", DEFAULT_CHANCE);
    }

    public static boolean isMawChunk(long seed, int chunkX, int chunkZ, int chance) {
        long h = seed ^ SALT;
        h += chunkX * 0x9E3779B97F4A7C15L;
        h ^= Long.rotateLeft(chunkZ * 0xC2B2AE3D27D4EB4FL, 31);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return Long.remainderUnsigned(h, chance) == 0;
    }

    /** Outcome of a search. {@code done} is false while candidates nearer than the current
     *  answer are still being predicted in the background. */
    public record Result(Optional<BlockPos> maw, boolean done) {}

    /** Nearest Maw centre to {@code from} in {@code level}, from what is known so far. Queues
     *  background predictions for unknown candidates; call again later while {@code done} is
     *  false. Server thread only. */
    public static Result nearest(ServerLevel level, BlockPos from) {
        LevelCache cache;
        synchronized (CACHES) {
            cache = CACHES.computeIfAbsent(level, l -> new LevelCache());
            if (cache.states().size() > 200_000) cache.states().clear();
        }
        long seed = level.getSeed();
        int rate = chance(level);
        // Earlier placement rates: Maws already generated in older worlds are still found.
        int[] previousRates = level.dimension().equals(AGARTHA) ? new int[] {1400, 350, 312} : new int[] {1260, 315, 280};
        int originX = from.getX() >> 4, originZ = from.getZ() >> 4;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE, nearestUnknown = Long.MAX_VALUE;
        if (level.dimension().equals(AGARTHA)) {
            // Agartha's natural Maws are rare; every crossing arrives at its hub Maw, so it
            // is always a target there.
            BlockPos hub = cache.hub().get();
            if (hub == null) {
                nearestUnknown = 0;
                if (cache.hubRequested().compareAndSet(false, true)) {
                    PREDICTOR.execute(() -> {
                        try {
                            BlockPos found = dev.agartha.crossing.AgarthaCrossing.agarthaHubMaw(level);
                            cache.hub().set(new BlockPos(found.getX(), level.getSeaLevel(), found.getZ()));
                        } catch (RuntimeException e) {
                            Agartha.LOGGER.warn("Polar Compass could not locate the Agartha hub Maw", e);
                            cache.hubRequested().set(false);
                        }
                    });
                }
            } else {
                long hx = hub.getX() - from.getX(), hz = hub.getZ() - from.getZ();
                best = hub;
                bestDistance = hx * hx + hz * hz;
            }
        }
        for (int ring = 0; ring <= SEARCH_RADIUS_CHUNKS; ring++) {
            // Candidates on this ring are at least (ring - 1) chunks away from the holder.
            long ringInner = (long) Math.max(0, ring - 1) * 16;
            if (ringInner * ringInner > bestDistance) break;
            int side = Math.max(1, 2 * ring);
            for (int i = 0; i < (ring == 0 ? 1 : 4 * side); i++) {
                // Walk the ring's perimeter: four edges of length 2*ring.
                int edge = ring == 0 ? 0 : i / side, step = ring == 0 ? 0 : i % side;
                int dx = switch (edge) { case 0 -> -ring + step; case 1 -> ring; case 2 -> ring - step; default -> -ring; };
                int dz = switch (edge) { case 0 -> -ring; case 1 -> -ring + step; case 2 -> ring; default -> ring - step; };
                int chunkX = originX + dx, chunkZ = originZ + dz;
                boolean candidate = isMawChunk(seed, chunkX, chunkZ, rate);
                if (!candidate) {
                    boolean previous = false;
                    for (int previousRate : previousRates) previous |= isMawChunk(seed, chunkX, chunkZ, previousRate);
                    // Existing Maws (including /place feature and older placement rules)
                    // need not pass any of today's seed hashes. Recognize their markers
                    // in already loaded chunks without generating terrain.
                    if (!previous && !knownOrLoadedMaw(level, cache, chunkX, chunkZ)) continue;
                }
                int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
                long ddx = x - from.getX(), ddz = z - from.getZ(), distance = ddx * ddx + ddz * ddz;
                if (distance >= bestDistance) continue;
                byte state = lookup(level, cache, chunkX, chunkZ, x, z, candidate);
                if (state == UNKNOWN) {
                    nearestUnknown = Math.min(nearestUnknown, distance);
                } else if (state == MAW || state == PREDICTED_MAW) {
                    best = new BlockPos(x, level.getSeaLevel(), z);
                    bestDistance = distance;
                }
            }
        }
        return new Result(Optional.ofNullable(best), nearestUnknown >= bestDistance);
    }

    /**
     * The nearest Maw centre within {@code radiusChunks} of {@code from}, worked out now on the
     * calling thread (for loot: a chest cannot wait for background predictions). Generated Maws
     * are read where their area is loaded; other candidates are predicted from the terrain, and
     * every answer joins the Polar Compass's cache. Null when there is none in reach.
     */
    public static BlockPos nearestNow(ServerLevel level, BlockPos from, int radiusChunks) {
        LevelCache cache;
        synchronized (CACHES) {
            cache = CACHES.computeIfAbsent(level, l -> new LevelCache());
            if (cache.states().size() > 200_000) cache.states().clear();
        }
        long seed = level.getSeed();
        int rate = chance(level);
        int originX = from.getX() >> 4, originZ = from.getZ() >> 4;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= radiusChunks; ring++) {
            long ringInner = (long) Math.max(0, ring - 1) * 16;
            if (ringInner * ringInner > bestDistance) break;
            int side = Math.max(1, 2 * ring);
            for (int i = 0; i < (ring == 0 ? 1 : 4 * side); i++) {
                int edge = ring == 0 ? 0 : i / side, step = ring == 0 ? 0 : i % side;
                int dx = switch (edge) { case 0 -> -ring + step; case 1 -> ring; case 2 -> ring - step; default -> -ring; };
                int dz = switch (edge) { case 0 -> -ring; case 1 -> -ring + step; case 2 -> ring; default -> ring - step; };
                int chunkX = originX + dx, chunkZ = originZ + dz;
                if (!isMawChunk(seed, chunkX, chunkZ, rate)) continue;
                int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
                long ddx = x - from.getX(), ddz = z - from.getZ(), distance = ddx * ddx + ddz * ddz;
                if (distance >= bestDistance) continue;
                long key = ChunkPos.asLong(chunkX, chunkZ);
                byte state = cache.states().getOrDefault(key, UNKNOWN);
                if (state == UNKNOWN || state == PREDICTED_MAW || state == PREDICTED_NONE) {
                    if (areaLoaded(level, x, z)) {
                        state = PolarMawFeature.hasGeneratedMaw(level, x, z) ? MAW : NONE;
                        cache.states().put(key, state);
                    } else if (state == UNKNOWN) {
                        state = PolarMawFeature.predictSite(level, x, z) ? PREDICTED_MAW : PREDICTED_NONE;
                        cache.states().putIfAbsent(key, state);
                    }
                }
                if (state == MAW || state == PREDICTED_MAW) {
                    best = new BlockPos(x, level.getSeaLevel(), z);
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    private static boolean knownOrLoadedMaw(ServerLevel level, LevelCache cache, int chunkX, int chunkZ) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (cache.states().getOrDefault(key, UNKNOWN) == MAW) return true;
        var chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) return false;
        int x = (chunkX << 4) + 8, z = (chunkZ << 4) + 8;
        // The seam centre is unambiguous. Large Maws place their marker pillars
        // in neighbouring chunks, where a single pillar can resemble another Maw.
        if (PolarMawFeature.mawViewCentreRadius(chunk.getBlockState(new BlockPos(x, level.getMinBuildHeight(), z))) == 0
                || !areaLoaded(level, x, z)
                || !PolarMawFeature.hasGeneratedMaw(level, x, z)) return false;
        cache.states().put(key, MAW);
        return true;
    }

    /** Cached state of a candidate, confirming it if its area has loaded and queueing a
     *  background prediction if it is unknown. */
    private static byte lookup(ServerLevel level, LevelCache cache, int chunkX, int chunkZ, int x, int z, boolean candidate) {
        long key = ChunkPos.asLong(chunkX, chunkZ);
        byte state = cache.states().getOrDefault(key, UNKNOWN);
        if (state == MAW || state == NONE) return state;
        if (areaLoaded(level, x, z)) {
            state = PolarMawFeature.hasGeneratedMaw(level, x, z) ? MAW : NONE;
            cache.states().put(key, state);
            return state;
        }
        // Old placement candidates can still contain a generated Maw in a loaded area.
        if (!candidate) return NONE;
        if (state == UNKNOWN && cache.pending().size() < MAX_PENDING && cache.pending().add(key)) {
            PREDICTOR.execute(() -> {
                try {
                    byte predicted = PolarMawFeature.predictSite(level, x, z) ? PREDICTED_MAW : PREDICTED_NONE;
                    cache.states().putIfAbsent(key, predicted);
                } catch (RuntimeException e) {
                    Agartha.LOGGER.warn("Polar Compass could not predict the Maw site at {}, {}", x, z, e);
                    cache.states().putIfAbsent(key, PREDICTED_NONE);
                } finally {
                    cache.pending().remove(key);
                }
            });
        }
        return state;
    }

    private static boolean areaLoaded(ServerLevel level, int x, int z) {
        int reach = PolarMawFeature.MAW_CHECK_REACH;
        for (int cx = (x - reach) >> 4; cx <= (x + reach) >> 4; cx++)
            for (int cz = (z - reach) >> 4; cz <= (z + reach) >> 4; cz++)
                if (level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false) == null) return false;
        return true;
    }

    /** Placement filter: passes one chunk in {@code chance}, chosen by seed and chunk position.
     *  {@code dimension} names the dimension whose Maws this placement makes, so the Polar
     *  Compass predicts with the same rate there. */
    public static final class MawChunkFilter extends PlacementFilter {
        public static final MapCodec<MawChunkFilter> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 1 << 20).fieldOf("chance").forGetter(f -> f.chance),
                Codec.STRING.optionalFieldOf("dimension", "minecraft:overworld").forGetter(f -> f.dimension)
        ).apply(i, MawChunkFilter::new));
        private final int chance;
        private final String dimension;

        public MawChunkFilter(int chance, String dimension) {
            this.chance = chance;
            this.dimension = dimension;
            CHANCES.put(dimension, chance);
        }

        @Override protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos origin) {
            return isMawChunk(context.getLevel().getSeed(), origin.getX() >> 4, origin.getZ() >> 4, chance);
        }

        @Override public PlacementModifierType<?> type() { return AgarthaPlacements.POLAR_MAW_CHUNK.get(); }
    }
}
