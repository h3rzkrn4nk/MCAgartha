package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.C;
import static dev.agartha.world.BiomeTestData.D;
import static dev.agartha.world.BiomeTestData.entries;
import static dev.agartha.world.BiomeTestData.path;
import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.target;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Whole-source properties: deterministic, every biome reachable, every entry effective. */
class SelectionPropertiesTest {
    @Test void repeatedLookupsAgree() {
        var source = BiomeTestData.source();
        var s = new BiomeTestData.Samples(61);
        for (int i = 0; i < 100_000; i++) {
            var point = target(s.climate(), s.climate(), s.between(-1.2, 1.2), s.climate(), s.between(-1, 1), s.climate());
            assertEquals(path(source.biomeAtClimate(point)), path(source.biomeAtClimate(point)));
        }
    }

    /** The biome at a point must not depend on what the thread looked up before. Minecraft's
     *  climate search starts from the thread's previous result and keeps it on exact ties, so
     *  chunk generation order (which worker thread, which neighbour first) would change the
     *  world. Two sources with different query histories must agree everywhere except on an
     *  exact shared edge of two entries (a 1/10000-wide slab, as in vanilla). */
    @Test void selectionDoesNotDependOnQueryHistory() {
        var first = new AgarthaBiomeSource(BiomeTestData.parameterList());
        var second = new AgarthaBiomeSource(BiomeTestData.parameterList());
        var s = new BiomeTestData.Samples(65);
        var other = new BiomeTestData.Samples(66);
        Map<String, Integer> differences = new java.util.TreeMap<>();
        int n = 300_000;
        for (int i = 0; i < n; i++) {
            second.biomeAtClimate(target(other.climate(), other.climate(), other.between(-1.2, 1), other.climate(),
                    other.between(-1, 1), other.climate()));
            var point = target(s.climate(), s.climate(), s.between(-1.2, 1.0), s.climate(), s.between(-1, 1), s.climate());
            if (onEntryEdge(point)) continue;
            String a = path(first.biomeAtClimate(point)), b = path(second.biomeAtClimate(point));
            if (!a.equals(b)) differences.merge(a.compareTo(b) < 0 ? a + " / " + b : b + " / " + a, 1, Integer::sum);
        }
        int total = differences.values().stream().mapToInt(Integer::intValue).sum();
        assertEquals(Map.of(), differences, total + " of " + n + " sampled climates depend on query history");
    }

    /** Whether any coordinate of the point lies exactly on some entry's range edge. */
    private static boolean onEntryEdge(net.minecraft.world.level.biome.Climate.TargetPoint point) {
        long[] values = {point.temperature(), point.humidity(), point.continentalness(), point.erosion(),
                point.depth(), point.weirdness()};
        for (var e : entries())
            for (int axis = 0; axis < BiomeTestData.AXES.size(); axis++) {
                long value = values[axis];
                if (value == BiomeTestData.q(e.min(axis)) || value == BiomeTestData.q(e.max(axis))) return true;
            }
        return false;
    }

    @Test void possibleBiomesAreExactlyTheDimensionEntries() {
        Set<String> possible = BiomeTestData.source().possibleBiomes().stream().map(BiomeTestData::path).collect(Collectors.toSet());
        Set<String> listed = entries().stream().map(BiomeTestData.Entry::path).collect(Collectors.toSet());
        assertEquals(listed, possible);
    }

    @Test void everyBiomeIsReachable() {
        var s = new BiomeTestData.Samples(62);
        Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 2_000_000; i++)
            seen.add(select(s.climate(), s.climate(), s.between(-1.2, 1.0), s.climate(), s.between(-1, 1), s.climate()));
        Set<String> unreached = new TreeSet<>();
        entries().forEach(e -> unreached.add(e.path()));
        unreached.removeAll(seen);
        assertEquals(Set.of(), unreached);
    }

    /** An entry that never wins inside its own ranges is dead data: other entries or the
     *  band rules always beat it. */
    @Test void everySurfaceEntryWinsSomewhereInItsOwnRanges() {
        var s = new BiomeTestData.Samples(63);
        List<String> dead = new ArrayList<>();
        for (var e : entries()) {
            if (AgarthaBiomeSource.CAVES.contains(e.path())) continue;
            int hits = 0;
            for (int i = 0; i < 100_000 && hits == 0; i++) {
                double[] v = new double[6];
                for (int a = 0; a < 6; a++) v[a] = s.between(Math.max(e.min(a), a == C ? -1.2 : -1), Math.min(e.max(a), 1));
                v[D] = s.between(Math.max(e.min(D), 0), Math.min(e.max(D), 1));
                if (select(v[0], v[1], v[2], v[3], v[4], v[5]).equals(e.path())) hits++;
            }
            if (hits == 0) dead.add(DimensionClimateDataTest.describe(e));
        }
        assertEquals(List.of(), dead);
    }

    @Test void surfaceShareIsNotDominatedByOneBiome() {
        // Uniform climate is not the real noise distribution, but no single inland biome
        // should take most of the inland climate space.
        var s = new BiomeTestData.Samples(64);
        Map<String, Integer> counts = new HashMap<>();
        int n = 500_000;
        double inland = BiomeTestData.unquantize(AgarthaBiomeSource.INLAND_MIN_C);
        for (int i = 0; i < n; i++)
            counts.merge(select(s.climate(), s.climate(), s.between(inland, 1), s.climate(), 0.5, s.climate()), 1, Integer::sum);
        var top = counts.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
        assertTrue(top.getValue() < 0.25 * n, top.getKey() + " takes " + top.getValue() * 100.0 / n + "% of inland climate");
        assertTrue(counts.size() >= 30, "only " + counts.size() + " inland biomes reached");
    }
}
