package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** Laced tree variants take about 40% of the trees wherever they are allowed, and only there. */
class LacedTreeSelectionTest {
    private static final List<String> FAMILIES = List.of("spiritwood", "great_tree", "pale", "dreambloom", "duskwood", "mire");
    private static final List<String> BIOMES = List.of("mistwood", "mystic_grove", "dreaming_expanse", "ominous_woods",
            "lush_forest", "woodland_edge", "tropics", "frostspire_ranges");
    private static final int N = 20_000;
    private static final double TARGET = 0.4, TOLERANCE = 0.02;

    private static Map<String, Integer> sample(String family, String biome, boolean marker, long seed) {
        RandomSource random = RandomSource.create(seed);
        Map<String, Integer> counts = new TreeMap<>();
        for (int i = 0; i < N; i++) counts.merge(LacedTreeFeature.select(family, biome, random, () -> marker), 1, Integer::sum);
        return counts;
    }

    private static double lacedShare(Map<String, Integer> counts) {
        return counts.entrySet().stream().filter(e -> e.getKey().contains("_laced_")).mapToInt(Map.Entry::getValue).sum() / (double) N;
    }

    /** Whether the old rules allowed any laced variant for this family here. */
    private static boolean allowed(String family, String biome, boolean marker) {
        boolean violetBiome = List.of("mistwood", "mystic_grove", "dreaming_expanse", "ominous_woods").contains(biome);
        boolean amberBiome = List.of("mistwood", "lush_forest", "woodland_edge", "ominous_woods").contains(biome);
        boolean vael = List.of("spiritwood", "great_tree", "pale", "dreambloom", "duskwood").contains(family) && (violetBiome || marker);
        boolean amber = List.of("spiritwood", "great_tree", "pale", "duskwood", "dreambloom").contains(family)
                && (amberBiome || (family.equals("dreambloom") && biome.equals("mystic_grove"))
                    || (family.equals("great_tree") && marker));
        return vael || amber;
    }

    @Test void aboutSixtyPercentAreLacedWhereAllowedAndNoneElsewhere() {
        List<String> problems = new ArrayList<>();
        long seed = 1;
        for (String family : FAMILIES) for (String biome : BIOMES) for (boolean marker : new boolean[]{false, true}) {
            double share = lacedShare(sample(family, biome, marker, seed++));
            double expected = allowed(family, biome, marker) ? TARGET : 0;
            if (Math.abs(share - expected) > TOLERANCE)
                problems.add(family + " in " + biome + (marker ? " near a marker" : "") + ": " + share + " laced, expected " + expected);
        }
        assertEquals(List.of(), problems);
    }

    /** Where both variants are allowed they share the laced trees about evenly. */
    @Test void vaelAndAmberSplitEvenlyWhereBothAreAllowed() {
        for (String family : List.of("spiritwood", "great_tree", "pale", "duskwood")) {
            var counts = sample(family, "mistwood", false, 99);
            double vael = counts.getOrDefault("vael_laced_" + family, 0) / (double) N;
            double amber = counts.getOrDefault("amber_laced_" + family, 0) / (double) N;
            assertEquals(TARGET / 2, vael, TOLERANCE, family + " vael");
            assertEquals(TARGET / 2, amber, TOLERANCE, family + " amber");
        }
    }

    /** Groves still replace the plain tree in the trees that are not laced. */
    @Test void unlacedTreesKeepTheirGroveForms() {
        var spiritwood = sample("spiritwood", "lush_forest", false, 7);
        assertEquals(java.util.Set.of("amber_laced_spiritwood", "spiritwood_grove"), spiritwood.keySet());
        assertEquals(1 - TARGET, sample("dreambloom", "mystic_grove", false, 8).get("dreambloom_grove") / (double) N, TOLERANCE);
    }

    /** The marker scan reads up to 243 blocks, so it runs only when the roll could make the
     *  tree laced and the biome alone does not decide it. */
    @Test void markerScanRunsOnlyWhenItCanChangeTheResult() {
        RandomSource random = RandomSource.create(5);
        AtomicInteger scans = new AtomicInteger();
        for (int i = 0; i < N; i++) LacedTreeFeature.select("duskwood", "mistwood", random, () -> { scans.incrementAndGet(); return true; });
        for (int i = 0; i < N; i++) LacedTreeFeature.select("mire", "frostspire_ranges", random, () -> { scans.incrementAndGet(); return true; });
        assertEquals(0, scans.get(), "biome already decides, or the family has no laced variant");
        for (int i = 0; i < N; i++) LacedTreeFeature.select("pale", "frostspire_ranges", random, () -> { scans.incrementAndGet(); return false; });
        assertEquals(TARGET, scans.get() / (double) N, TOLERANCE, "scan only after a laced roll");
    }

    @Test void naturalPalmsAreLacedFortyPercentInEitherColour() {
        RandomSource random = RandomSource.create(11);
        Map<String, Integer> counts = new TreeMap<>();
        for (int i = 0; i < N; i++) counts.merge(TropicalPalmFeature.naturalFamily(random), 1, Integer::sum);
        assertEquals(java.util.Set.of("palm", "amber_laced_palm", "vael_laced_palm"), counts.keySet());
        assertEquals(TARGET / 2, counts.get("amber_laced_palm") / (double) N, TOLERANCE);
        assertEquals(TARGET / 2, counts.get("vael_laced_palm") / (double) N, TOLERANCE);
    }

    /** Dreambloom's amber form shares Mystic Grove with its violet one; Dreaming Expanse stays violet. */
    @Test void amberDreambloomGrowsInMysticGrove() {
        var grove = sample("dreambloom", "mystic_grove", false, 21);
        assertEquals(TARGET / 2, grove.getOrDefault("amber_laced_dreambloom", 0) / (double) N, TOLERANCE);
        assertEquals(TARGET / 2, grove.getOrDefault("vael_laced_dreambloom", 0) / (double) N, TOLERANCE);
        var expanse = sample("dreambloom", "dreaming_expanse", false, 22);
        assertEquals(0, expanse.getOrDefault("amber_laced_dreambloom", 0));
    }

    /** Every tree the selection can return has a configured feature to place. */
    @Test void everySelectableTreeHasAConfiguredFeature() {
        RandomSource random = RandomSource.create(3);
        List<String> missing = new ArrayList<>();
        for (String family : FAMILIES) for (String biome : BIOMES) for (boolean marker : new boolean[]{false, true})
            for (int i = 0; i < 200; i++) {
                String tree = LacedTreeFeature.select(family, biome, random, () -> marker) + "_tree";
                if (!Files.exists(BiomeTestData.DATA.resolve("worldgen/configured_feature/" + tree + ".json")) && !missing.contains(tree))
                    missing.add(tree);
            }
        assertTrue(missing.isEmpty(), "missing configured features: " + missing);
    }
}
