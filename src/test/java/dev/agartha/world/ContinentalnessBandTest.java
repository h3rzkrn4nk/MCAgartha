package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.partition;
import static dev.agartha.world.BiomeTestData.q;
import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** AgarthaBiomeSource enforces hard continentalness bands before nearest-climate matching:
 *  ocean below C -0.40, coast from -0.40 to -0.35, inland above. Volcanic coasts (hot and dry)
 *  reach further inland on the surface. Bands are decided on the
 *  quantized climate value, as in the game. */
class ContinentalnessBandTest {
    private static final double COAST_MIN = unquantize(AgarthaBiomeSource.COAST_MIN_C);
    private static final double INLAND_MIN = unquantize(AgarthaBiomeSource.INLAND_MIN_C);
    private static final int SAMPLES = 300_000;

    static String band(double c) {
        long qc = q(c);
        return qc < AgarthaBiomeSource.COAST_MIN_C ? "ocean" : qc < AgarthaBiomeSource.INLAND_MIN_C ? "coast" : "inland";
    }

    /** The band of a surface point: volcanic coasts end further inland than the others. */
    static String surfaceBand(double t, double h, double c) {
        long qc = q(c);
        return qc >= AgarthaBiomeSource.INLAND_MIN_C && qc < AgarthaBiomeSource.surfaceInlandMinC(q(t), q(h)) ? "coast" : band(c);
    }

    static boolean surface(double d) {
        return q(d) > AgarthaBiomeSource.CAVE_MAX_DEPTH;
    }

    @Test void cutoffsMatchTheDocumentedCoastBand() {
        assertEquals(-0.40, COAST_MIN, 1e-4);
        assertEquals(-0.35, INLAND_MIN, 1e-4);
    }

    /** At surface depth, the chosen biome's partition is exactly the band of its C. */
    @Test void surfaceBiomesBelongToTheBandOfTheirContinentalness() {
        var s = new BiomeTestData.Samples(11);
        Set<String> wrong = new TreeSet<>();
        for (int i = 0; i < SAMPLES; i++) {
            // Half the samples near the band edges, where mistakes would be.
            double c = i % 2 == 0 ? s.between(-1.2, 1.2) : s.between(COAST_MIN - 0.03, INLAND_MIN + 0.03);
            double d = s.between(-0.07, 1);
            if (!surface(d)) continue;
            double t = s.climate(), h = s.climate();
            String b = select(t, h, c, s.climate(), d, s.climate()), band = surfaceBand(t, h, c);
            if (!partition(b).equals(band)) wrong.add(b + " (" + partition(b) + ") in the " + band + " band");
        }
        assertEquals(Set.of(), wrong);
    }

    @Test void underTheOceanEveryDepthKeepsTheOceanBiome() {
        var s = new BiomeTestData.Samples(12);
        Set<String> wrong = new TreeSet<>();
        for (int i = 0; i < SAMPLES; i++) {
            double c = s.between(-1.2, COAST_MIN + 0.01);
            if (!band(c).equals("ocean")) continue;
            String b = select(s.climate(), s.climate(), c, s.climate(), s.between(-1, 1), s.climate());
            if (!partition(b).equals("ocean")) wrong.add(b);
        }
        assertEquals(Set.of(), wrong);
    }

    @Test void underTheShoreOnlyUnderstoryReplacesTheCoastBiome() {
        var s = new BiomeTestData.Samples(13);
        Set<String> wrong = new TreeSet<>();
        for (int i = 0; i < SAMPLES; i++) {
            double c = s.between(COAST_MIN - 0.01, INLAND_MIN + 0.01);
            if (!band(c).equals("coast")) continue;
            String b = select(s.climate(), s.climate(), c, s.climate(), s.between(-1, 0), s.climate());
            if (!partition(b).equals("coast") && !b.equals("understory")) wrong.add(b);
        }
        assertEquals(Set.of(), wrong);
    }

    @Test void inlandSurfaceIsNeverOceanCoastOrCave() {
        var s = new BiomeTestData.Samples(14);
        Set<String> wrong = new TreeSet<>();
        for (int i = 0; i < SAMPLES; i++) {
            double c = s.between(INLAND_MIN - 0.01, 1.2), d = s.between(-0.07, 1);
            double t = s.climate(), h = s.climate();
            if (!surfaceBand(t, h, c).equals("inland") || !surface(d)) continue;
            String b = select(t, h, c, s.climate(), d, s.climate());
            if (!partition(b).equals("inland")) wrong.add(b);
        }
        assertEquals(Set.of(), wrong);
    }

    /** Exactly at the quantized cutoffs: the lower bound of a band belongs to that band. */
    @ParameterizedTest @ValueSource(doubles = {0.6, 0.3, 0.0, -0.3, -0.6})
    void bandEdgesAreExact(double t) {
        for (double h : new double[]{-0.5, 0, 0.5})
            for (double e : new double[]{-0.7, 0, 0.7}) {
                assertEquals("ocean", partition(select(t, h, COAST_MIN - 0.0005, e, 0.5, 0)), "just below the coast band");
                assertEquals("coast", partition(select(t, h, COAST_MIN, e, 0.5, 0)), "at the coast band's lower edge");
                double inland = unquantize(AgarthaBiomeSource.surfaceInlandMinC(q(t), q(h)));
                assertEquals("coast", partition(select(t, h, inland - 0.0005, e, 0.5, 0)), "just below inland");
                assertEquals("inland", partition(select(t, h, inland + 0.0001, e, 0.5, 0)), "at the inland edge");
            }
    }

    /** The extra width belongs to Volcanic Beach and Volcanic Cliffs alone, and leaves the caves below it alone. */
    @Test void onlyVolcanicCoastsReachFurtherInland() {
        var s = new BiomeTestData.Samples(16);
        Set<String> onTop = new TreeSet<>(), below = new TreeSet<>();
        double end = INLAND_MIN + unquantize(AgarthaBiomeSource.VOLCANIC_COAST_EXTRA_C);
        for (int i = 0; i < SAMPLES; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(INLAND_MIN, end + 0.01), e = s.climate(), w = s.climate();
            if (!surfaceBand(t, h, c).equals("coast") || q(c) < AgarthaBiomeSource.INLAND_MIN_C) continue;
            onTop.add(select(t, h, c, e, 0.5, w));
            below.add(partition(select(t, h, c, e, -0.5, w)));
        }
        assertEquals(Set.of("volcanic_beach", "volcanic_cliffs"), onTop);
        assertEquals(Set.of("cave"), below);
        assertEquals("coast", partition(select(0.7, -0.4, end - 0.001, 0.3, 0.5, 0)), "just below the far edge");
        assertEquals("inland", partition(select(0.7, -0.4, end + 0.001, 0.3, 0.5, 0)), "just past the far edge");
    }

    @Test void everyOceanAndCoastBiomeCanBeChosenInItsBand() {
        var s = new BiomeTestData.Samples(15);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < SAMPLES; i++) {
            seen.add(select(s.climate(), s.climate(), s.between(-1.2, COAST_MIN - 0.0005), s.climate(), 0.5, s.climate()));
            seen.add(select(s.climate(), s.climate(), s.between(COAST_MIN, INLAND_MIN - 0.0005), s.climate(), 0.5, s.climate()));
        }
        Set<String> missing = new TreeSet<>(AgarthaBiomeSource.OCEANS);
        missing.addAll(AgarthaBiomeSource.COASTS);
        missing.removeAll(seen);
        assertEquals(Set.of(), missing);
    }
}
