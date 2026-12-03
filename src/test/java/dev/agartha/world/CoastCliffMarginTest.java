package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** coastCliffMargin drives the cliff terrain lift (CoastCliffMarginDensity): it must agree
 *  with the coast biome actually chosen, so cliffs rise exactly where cliff biomes are. */
class CoastCliffMarginTest {
    private static final double COAST_MIN = unquantize(AgarthaBiomeSource.COAST_MIN_C);
    private static final double INLAND_MIN = unquantize(AgarthaBiomeSource.INLAND_MIN_C);

    @Test void marginSignMatchesTheChosenCoastBiome() {
        var source = BiomeTestData.source();
        var s = new BiomeTestData.Samples(51);
        List<String> wrong = new ArrayList<>();
        int cliffs = 0, others = 0;
        for (int i = 0; i < 300_000; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(COAST_MIN, INLAND_MIN - 0.0001), e = s.climate(),
                    d = s.between(0, 1), w = s.climate();
            double margin = source.coastCliffMargin(t, h, e, d, w);
            if (Math.abs(margin) < 1e-3) continue; // quantization ties
            boolean cliff = AgarthaBiomeSource.CLIFFS.contains(select(t, h, c, e, d, w));
            if (cliff) cliffs++; else others++;
            if (cliff != margin > 0 && wrong.size() < 20) wrong.add(select(t, h, c, e, d, w) + " with margin " + margin);
        }
        assertEquals(List.of(), wrong);
        assertTrue(cliffs > 0 && others > 0, "both cliffs and beaches occur on the coast");
    }

    @Test void marginIsContinuous() {
        // The terrain takes a block-distance contour of the margin; jumps would tear cliffs.
        var source = BiomeTestData.source();
        var s = new BiomeTestData.Samples(52);
        double step = 1e-3, worst = 0;
        for (int i = 0; i < 100_000; i++) {
            double t = s.climate(), h = s.climate(), e = s.climate(), d = s.between(0, 1), w = s.climate();
            double a = source.coastCliffMargin(t, h, e, d, w), b = source.coastCliffMargin(t + step, h, e + step, d, w);
            worst = Math.max(worst, Math.abs(a - b));
        }
        // Distance functions are 1-Lipschitz per axis: two axes moved by `step` change it by at most 2 * step.
        assertTrue(worst <= 2 * step * 2 + 1e-9, "largest jump " + worst);
    }

    @Test void bothSidesOfTheCoastAreRoughlyHalf() {
        // Coast band: about half cliffs, half beach and shore (dev/generators/coast_band.py).
        var s = new BiomeTestData.Samples(53);
        int cliffs = 0, n = 200_000;
        for (int i = 0; i < n; i++)
            if (AgarthaBiomeSource.CLIFFS.contains(select(s.climate(), s.climate(), s.between(COAST_MIN, INLAND_MIN - 0.0001),
                    s.climate(), 0.5, s.climate()))) cliffs++;
        double share = cliffs / (double) n;
        assertTrue(share > 0.35 && share < 0.65, "cliff share of the uniform coast climate: " + share);
    }
}
