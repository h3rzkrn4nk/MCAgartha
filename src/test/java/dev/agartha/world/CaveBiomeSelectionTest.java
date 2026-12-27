package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.depthAt;
import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The three cave biomes are chosen by depth and weirdness bands, not by nearest climate:
 *  Understory fills the deep layer at low weirdness, Azure Caverns the high layer at low
 *  weirdness, and Dreaming Deep the high-weirdness columns through both layers. */
class CaveBiomeSelectionTest {
    private static final double DEEP_MAX = unquantize(AgarthaBiomeSource.CAVE_DEEP_MAX_DEPTH);
    private static final double CAVE_MAX = unquantize(AgarthaBiomeSource.CAVE_MAX_DEPTH);
    private static final double UNDERSTORY_W = unquantize(AgarthaBiomeSource.UNDERSTORY_MAX_WEIRDNESS);
    private static final double AZURE_W = unquantize(AgarthaBiomeSource.AZURE_MAX_WEIRDNESS);
    private static final double COAST_MIN = unquantize(AgarthaBiomeSource.COAST_MIN_C);
    private static final double INLAND_MIN = unquantize(AgarthaBiomeSource.INLAND_MIN_C);

    /** The documented band table (docs/Biome Generation Tuning.md), or null for a surface,
     *  ocean or coast biome. */
    static String expected(double c, double d, double w) {
        long qc = BiomeTestData.q(c), qd = BiomeTestData.q(d), qw = BiomeTestData.q(w);
        if (qd <= AgarthaBiomeSource.CAVE_DEEP_MAX_DEPTH && qw <= AgarthaBiomeSource.UNDERSTORY_MAX_WEIRDNESS
                && qc >= AgarthaBiomeSource.COAST_MIN_C) return "understory";
        if (qc >= AgarthaBiomeSource.INLAND_MIN_C && qd <= AgarthaBiomeSource.CAVE_MAX_DEPTH)
            return qd > AgarthaBiomeSource.CAVE_DEEP_MAX_DEPTH && qw <= AgarthaBiomeSource.AZURE_MAX_WEIRDNESS
                    ? "azure_caverns" : "dreaming_deep";
        return null;
    }

    @Test void thresholdsMatchTheDocumentedTable() {
        assertEquals(-0.70, DEEP_MAX, 1e-4);
        assertEquals(-0.075, CAVE_MAX, 1e-4);
        assertEquals(0.075, UNDERSTORY_W, 1e-4);
        assertEquals(0.27, AZURE_W, 1e-4);
    }

    @Test void randomPointsFollowTheBandTable() {
        var s = new BiomeTestData.Samples(21);
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < 300_000; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(-1.2, 1.2), e = s.climate(), d = s.between(-1, 1), w = s.climate();
            String biome = select(t, h, c, e, d, w), want = expected(c, d, w);
            boolean ok = want != null ? biome.equals(want) : !AgarthaBiomeSource.CAVES.contains(biome);
            if (!ok && wrong.size() < 20) wrong.add(biome + " (expected " + (want == null ? "a non-cave biome" : want)
                    + ") at C " + c + " depth " + d + " W " + w);
        }
        assertEquals(List.of(), wrong);
    }

    /** Climate is independent of temperature, humidity and erosion inside the cave zone. */
    @Test void caveChoiceIgnoresSurfaceClimate() {
        var s = new BiomeTestData.Samples(22);
        for (int i = 0; i < 20_000; i++) {
            double c = s.between(INLAND_MIN, 1), d = s.between(-1, CAVE_MAX), w = s.climate();
            String first = select(s.climate(), s.climate(), c, s.climate(), d, w);
            for (int k = 0; k < 4; k++) assertEquals(first, select(s.climate(), s.climate(), c, s.climate(), d, w));
        }
    }

    /** Biomes are stored every 4 blocks; checks the documented layer heights at those cells
     *  under land: Understory up to Y 52, Azure Caverns Y 56-92, surface biomes from Y 96. */
    @ParameterizedTest(name = "Y {0}: low W -> {1}, high W -> {2}")
    @CsvSource({
            "0, understory, dreaming_deep", "20, understory, dreaming_deep", "40, understory, dreaming_deep",
            "52, understory, dreaming_deep", "56, azure_caverns, dreaming_deep", "72, azure_caverns, dreaming_deep",
            "92, azure_caverns, dreaming_deep"})
    void layerHeightsUnderLand(int y, String lowWeirdness, String highWeirdness) {
        double d = depthAt(y);
        assertEquals(lowWeirdness, select(0.2, 0.1, 0.3, 0, d, -0.2));
        assertEquals(highWeirdness, select(0.2, 0.1, 0.3, 0, d, 0.8));
    }

    @ParameterizedTest @CsvSource({"96", "100", "104", "120", "200"})
    void surfaceBiomesStartAboveTheCaveZone(int y) {
        for (double w : new double[]{-0.8, 0, 0.2, 0.8})
            assertFalse(AgarthaBiomeSource.CAVES.contains(select(0.2, 0.1, 0.3, 0, depthAt(y), w)), "Y " + y + " W " + w);
    }

    @Test void dreamingDeepColumnsRunThroughBothLayers() {
        for (double w = AZURE_W + 0.001; w <= 1; w += 0.05)
            for (int y = 0; y <= 92; y += 4)
                assertEquals("dreaming_deep", select(0.0, 0.0, 0.4, 0.0, depthAt(y), w), "Y " + y + " W " + w);
    }

    @Test void weirdnessEdgesAreExact() {
        double deep = depthAt(40), high = depthAt(72);
        assertEquals("understory", select(0, 0, 0.3, 0, deep, UNDERSTORY_W));
        assertEquals("dreaming_deep", select(0, 0, 0.3, 0, deep, UNDERSTORY_W + 0.0005));
        assertEquals("azure_caverns", select(0, 0, 0.3, 0, high, AZURE_W));
        assertEquals("dreaming_deep", select(0, 0, 0.3, 0, high, AZURE_W + 0.0005));
        assertEquals("azure_caverns", select(0, 0, 0.3, 0, DEEP_MAX + 0.0005, 0));
        assertEquals("understory", select(0, 0, 0.3, 0, DEEP_MAX, 0));
    }

    @Test void noCaveBiomeUnderTheOcean() {
        var s = new BiomeTestData.Samples(23);
        for (int i = 0; i < 100_000; i++) {
            double c = s.between(-1.2, COAST_MIN - 0.0005), d = s.between(-1, CAVE_MAX);
            String b = select(s.climate(), s.climate(), c, s.climate(), d, s.climate());
            assertFalse(AgarthaBiomeSource.CAVES.contains(b), b + " under the ocean at C " + c);
        }
    }

    @Test void understoryReachesUnderTheShoreButAzureAndDreamingDeepDoNot() {
        double c = (COAST_MIN + INLAND_MIN) / 2;
        assertEquals("understory", select(0, 0, c, 0, depthAt(30), -0.3));
        assertTrue(AgarthaBiomeSource.COASTS.contains(select(0, 0, c, 0, depthAt(30), 0.6)));
        assertTrue(AgarthaBiomeSource.COASTS.contains(select(0, 0, c, 0, depthAt(72), 0.0)));
    }

    /** Each cave biome's own entry in the dimension still lists it as a possible biome and
     *  keeps it at cave depth. */
    @Test void caveBiomesHaveEntriesAndCarvers() {
        for (String cave : AgarthaBiomeSource.CAVES) {
            assertTrue(BiomeTestData.entries().stream().anyMatch(e -> e.path().equals(cave)), cave);
            JsonObject biome = BiomeTestData.resolve("worldgen/biome", "agartha:" + cave);
            assertTrue(biome.getAsJsonObject("carvers").getAsJsonArray("air").size() > 0, cave + " lists no carver");
        }
    }

    /** Minecraft takes a chunk's carvers from the biome at Y0, which under land is always one of these two. */
    @Test void inlandCarversAreListedWhereLandLooksForThem() {
        for (String cave : new String[] {"understory", "dreaming_deep"}) {
            var carvers = BiomeTestData.resolve("worldgen/biome", "agartha:" + cave).getAsJsonObject("carvers").getAsJsonArray("air");
            for (String carver : new String[] {"cave_entrance", "azure_caverns", "surface_caves"}) {
                assertTrue(carvers.asList().stream().anyMatch(c -> c.getAsString().equals("agartha:" + carver)), cave + ": " + carver);
            }
        }
        var carver = BiomeTestData.resolve("worldgen/configured_carver", "agartha:cave_entrance");
        assertEquals("agartha:cave_entrance", carver.get("type").getAsString());
        assertTrue(carver.getAsJsonObject("config").get("probability").getAsFloat() < 0.01F, "entrances are occasional");
    }

    /** The depth thresholds expressed as the block heights they are documented at. */
    @Test void thresholdsSitAtTheDocumentedHeights() {
        assertEquals(53.3, (DEEP_MAX + 1.5) / 0.015, 0.1, "deep layer top");
        assertEquals(95.0, (CAVE_MAX + 1.5) / 0.015, 0.1, "cave zone top");
    }
}
