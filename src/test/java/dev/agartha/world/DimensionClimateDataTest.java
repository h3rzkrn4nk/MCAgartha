package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.C;
import static dev.agartha.world.BiomeTestData.D;
import static dev.agartha.world.BiomeTestData.T;
import static dev.agartha.world.BiomeTestData.entries;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The climate entries in dimension/agartha.json: well-formed, pointing at real biomes,
 *  and consistent with the partitions AgarthaBiomeSource applies by biome name. */
class DimensionClimateDataTest {
    private static final double OCEAN_MAX_C = unquantize(AgarthaBiomeSource.COAST_MIN_C);
    private static final double INLAND_MIN_C = unquantize(AgarthaBiomeSource.INLAND_MIN_C);

    @Test void dimensionUsesTheAgarthaBiomeSource() {
        assertEquals("agartha:coastal_multi_noise", BiomeTestData.biomeSourceType());
    }

    @Test void everyEntryHasAllSixAxesAndAnOffset() {
        List<String> problems = new ArrayList<>();
        for (var e : entries()) {
            for (int axis = 0; axis < BiomeTestData.AXES.size(); axis++)
                if (e.ranges()[axis] == null) problems.add(describe(e) + " has no " + BiomeTestData.AXES.get(axis));
            if (Float.isNaN(e.offset())) problems.add(describe(e) + " has no offset");
        }
        assertEquals(List.of(), problems);
    }

    @Test void rangesAreOrderedAndWithinTheCodecBounds() {
        List<String> problems = new ArrayList<>();
        for (var e : entries()) {
            for (int axis = 0; axis < BiomeTestData.AXES.size(); axis++) {
                float[] r = e.ranges()[axis];
                if (r[0] > r[1]) problems.add(describe(e) + " " + BiomeTestData.AXES.get(axis) + " min > max: " + Arrays.toString(r));
                if (r[0] < -2 || r[1] > 2) problems.add(describe(e) + " " + BiomeTestData.AXES.get(axis) + " outside [-2, 2]: " + Arrays.toString(r));
            }
            if (e.offset() < 0 || e.offset() > 1) problems.add(describe(e) + " offset outside [0, 1]: " + e.offset());
        }
        assertEquals(List.of(), problems);
    }

    @Test void everyReferencedBiomeExists() {
        List<String> missing = entries().stream().map(BiomeTestData.Entry::biome).distinct()
                .filter(id -> BiomeTestData.resolve("worldgen/biome", id) == null).toList();
        assertEquals(List.of(), missing, "biomes in dimension/agartha.json without a biome file");
    }

    @Test void everyAgarthaBiomeFileIsUsedByTheDimension() {
        Set<String> used = entries().stream().map(BiomeTestData.Entry::biome).collect(Collectors.toSet());
        List<String> unused = BiomeTestData.biomeFiles().stream().filter(name -> !used.contains("agartha:" + name)).toList();
        assertEquals(List.of(), unused, "biome files never selected by the dimension");
    }

    @Test void biomePathsAreUniqueAcrossNamespaces() {
        // AgarthaBiomeSource partitions by path, so agartha:x and minecraft:x would be conflated.
        Map<String, Set<String>> namespaces = new HashMap<>();
        for (var e : entries()) {
            ResourceLocation id = ResourceLocation.parse(e.biome());
            namespaces.computeIfAbsent(id.getPath(), p -> new TreeSet<>()).add(id.getNamespace());
        }
        var conflicts = namespaces.entrySet().stream().filter(x -> x.getValue().size() > 1).map(Map.Entry::getKey).toList();
        assertEquals(List.of(), conflicts);
    }

    @Test void noEntryIsAnExactDuplicate() {
        Set<String> seen = new HashSet<>();
        List<String> duplicates = new ArrayList<>();
        for (var e : entries()) {
            String key = e.biome() + Arrays.deepToString(e.ranges()) + e.offset();
            if (!seen.add(key)) duplicates.add(describe(e));
        }
        assertEquals(List.of(), duplicates);
    }

    /** Inside the overlap of two entries with the same offset, both are at distance zero.
     *  Minecraft's climate search then keeps whichever leaf the thread found last
     *  (Climate.RTree's lastResult), so the biome depends on the order chunks were
     *  generated in: worlds with the same seed differ, and tie regions get speckled.
     *  Entries in one partition must therefore not overlap at equal offsets. */
    @Test
    void noTwoBiomesTieInsideAnOverlap() {
        List<String> ties = new ArrayList<>();
        var list = entries();
        for (int i = 0; i < list.size(); i++)
            for (int j = i + 1; j < list.size(); j++) {
                var a = list.get(i);
                var b = list.get(j);
                if (a.biome().equals(b.biome()) || quantize(a.offset()) != quantize(b.offset())) continue;
                String partition = BiomeTestData.partition(a.path());
                if (partition.equals("cave") || !partition.equals(BiomeTestData.partition(b.path()))) continue;
                StringBuilder overlap = new StringBuilder();
                boolean overlaps = true;
                for (int axis = 0; axis < BiomeTestData.AXES.size() && overlaps; axis++) {
                    long lo = Math.max(quantize(a.min(axis)), quantize(b.min(axis)));
                    long hi = Math.min(quantize(a.max(axis)), quantize(b.max(axis)));
                    overlaps = lo < hi;
                    if (axis != D && axis != BiomeTestData.E || lo > -10000 || hi < 10000)
                        overlap.append(String.format(java.util.Locale.ROOT, " %s %.2f..%.2f",
                                BiomeTestData.AXES.get(axis).charAt(0), unquantize(lo), unquantize(hi)));
                }
                if (overlaps) ties.add(describe(a) + " and " + describe(b) + " (offset " + a.offset() + "):" + overlap);
            }
        assertEquals(List.of(), ties);
    }

    @Test void partitionNamesInTheSourceAllExistInTheData() {
        Set<String> paths = entries().stream().map(BiomeTestData.Entry::path).collect(Collectors.toSet());
        for (var set : List.of(AgarthaBiomeSource.OCEANS, AgarthaBiomeSource.COASTS, AgarthaBiomeSource.CAVES))
            for (String name : set) assertTrue(paths.contains(name), name + " is partitioned by AgarthaBiomeSource but has no entry");
        assertTrue(AgarthaBiomeSource.COASTS.containsAll(AgarthaBiomeSource.CLIFFS), "every cliff biome is a coast biome");
        assertTrue(paths.containsAll(Set.of("volcano", "canyon", "jagged_peaks", "inland_jagged_peaks")),
                "the extreme-terrain guards name biomes that exist");
    }

    @Test void partitionsAreDisjoint() {
        var oceans = AgarthaBiomeSource.OCEANS;
        var coasts = AgarthaBiomeSource.COASTS;
        var caves = AgarthaBiomeSource.CAVES;
        assertTrue(oceans.stream().noneMatch(coasts::contains), "ocean and coast overlap");
        assertTrue(oceans.stream().noneMatch(caves::contains), "ocean and cave overlap");
        assertTrue(coasts.stream().noneMatch(caves::contains), "coast and cave overlap");
    }

    /** An entry whose continentalness range misses its own band can only win by distance,
     *  which usually means it was put in the wrong partition. */
    @Test void entriesOverlapTheContinentalnessBandOfTheirPartition() {
        List<String> problems = new ArrayList<>();
        for (var e : entries()) {
            String path = e.path();
            if (AgarthaBiomeSource.CAVES.contains(path)) continue;
            double lo = e.min(C), hi = e.max(C);
            if (AgarthaBiomeSource.OCEANS.contains(path)) {
                if (lo >= OCEAN_MAX_C) problems.add(describe(e) + " is an ocean entry entirely above C " + OCEAN_MAX_C);
            } else if (AgarthaBiomeSource.COASTS.contains(path)) {
                if (hi < OCEAN_MAX_C || lo >= INLAND_MIN_C) problems.add(describe(e) + " is a coast entry outside C " + OCEAN_MAX_C + ".." + INLAND_MIN_C);
            } else if (hi < INLAND_MIN_C) {
                problems.add(describe(e) + " is an inland entry entirely below C " + INLAND_MIN_C);
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test void surfaceEntriesCoverSurfaceDepth() {
        // Surface biomes are picked at positive depth (Y > 100); an entry that cannot reach
        // depth 0 would only win by distance penalty.
        List<String> problems = entries().stream().filter(e -> !AgarthaBiomeSource.CAVES.contains(e.path()))
                .filter(e -> e.max(D) < 0).map(DimensionClimateDataTest::describe).toList();
        assertEquals(List.of(), problems);
    }

    @Test void everyTemperatureBandHasAnInlandFallback() {
        // withinTemperature falls back to the band's entries; a band without any would keep a
        // biome far outside its temperature range.
        long width = AgarthaBiomeSource.BUCKET_WIDTH, slack = AgarthaBiomeSource.TEMPERATURE_SLACK;
        List<String> empty = new ArrayList<>();
        for (long lo = -10000; lo < 10000; lo += width) {
            long bandLo = lo, bandHi = lo + width;
            boolean covered = entries().stream()
                    .filter(e -> !AgarthaBiomeSource.OCEANS.contains(e.path()) && !AgarthaBiomeSource.COASTS.contains(e.path())
                            && !AgarthaBiomeSource.CAVES.contains(e.path()))
                    .filter(e -> !Set.of("volcano", "canyon", "jagged_peaks", "inland_jagged_peaks").contains(e.path()))
                    .anyMatch(e -> quantize(e.min(T)) - slack <= bandHi && quantize(e.max(T)) + slack >= bandLo);
            if (!covered && bandHi > -10000 && bandLo < 10000) empty.add(unquantize(bandLo) + ".." + unquantize(bandHi));
        }
        assertEquals(List.of(), empty, "temperature bands without fallback entries");
    }

    @Test void caveEntriesStayBelowSurfaceDepth() {
        // Cave biomes are chosen by band in code; their entries only feed the possible-biome
        // list and should not claim surface depth.
        List<String> problems = entries().stream().filter(e -> AgarthaBiomeSource.CAVES.contains(e.path()))
                .filter(e -> e.min(D) >= 0).map(DimensionClimateDataTest::describe).toList();
        assertEquals(List.of(), problems);
    }

    private static long quantize(float value) {
        return net.minecraft.world.level.biome.Climate.quantizeCoord(value);
    }

    static String describe(BiomeTestData.Entry e) {
        return "entry #" + e.index() + " (" + e.biome() + ")";
    }
}
