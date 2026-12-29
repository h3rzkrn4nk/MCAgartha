package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.T;
import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Where no entry covers a climate, nearest matching can pick a biome far outside its
 *  temperature range (snowy biomes beside tropical ones). Inland picks are re-chosen among
 *  entries within TEMPERATURE_SLACK of their temperature range. */
class TemperatureFallbackTest {
    private static final double SLACK = unquantize(AgarthaBiomeSource.TEMPERATURE_SLACK);
    private static final double BAND = unquantize(AgarthaBiomeSource.BUCKET_WIDTH);
    private static final double INLAND_MIN = unquantize(AgarthaBiomeSource.INLAND_MIN_C);

    /** Each inland biome's temperature range over all its entries. */
    static Map<String, double[]> spans() {
        Map<String, double[]> spans = new HashMap<>();
        for (var e : BiomeTestData.entries()) {
            String p = e.path();
            if (AgarthaBiomeSource.OCEANS.contains(p) || AgarthaBiomeSource.COASTS.contains(p) || AgarthaBiomeSource.CAVES.contains(p)) continue;
            spans.merge(p, new double[]{e.min(T), e.max(T)}, (a, b) -> new double[]{Math.min(a[0], b[0]), Math.max(a[1], b[1])});
        }
        return spans;
    }

    @Test void inlandBiomesStayNearTheirTemperatureRange() {
        Map<String, double[]> spans = spans();
        // A band-fallback pick may be up to one band beyond the slack.
        double tolerance = SLACK + BAND + 1e-3;
        var s = new BiomeTestData.Samples(41);
        List<String> wrong = new ArrayList<>();
        for (int i = 0; i < 1_000_000; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(INLAND_MIN, 1.0);
            // Volcanic coasts reach past the usual inland edge.
            if (BiomeTestData.q(c) < AgarthaBiomeSource.surfaceInlandMinC(BiomeTestData.q(t), BiomeTestData.q(h))) continue;
            String b = select(t, h, c, s.climate(), s.between(0, 1), s.climate());
            double[] span = spans.get(b);
            assertTrue(span != null, b + " chosen inland but has no inland entry");
            if ((t < span[0] - tolerance || t > span[1] + tolerance) && wrong.size() < 20)
                wrong.add(b + " (T " + span[0] + ".." + span[1] + ") at T " + t);
        }
        assertEquals(List.of(), wrong);
    }

    @Test void frozenAndTropicalBiomesNeverMeet() {
        // At the coldest climates no tropical biome, at the hottest no frozen one.
        var s = new BiomeTestData.Samples(42);
        Map<String, double[]> spans = spans();
        double inland = INLAND_MIN + unquantize(AgarthaBiomeSource.VOLCANIC_COAST_EXTRA_C) + 1e-3;
        for (int i = 0; i < 200_000; i++) {
            double c = s.between(inland, 1.0);
            String cold = select(s.between(-1, -0.8), s.climate(), c, s.climate(), 0.5, s.climate());
            String hot = select(s.between(0.8, 1), s.climate(), c, s.climate(), 0.5, s.climate());
            assertTrue(spans.get(cold)[0] < -0.8 + SLACK + BAND + 1e-3, cold + " at the coldest climate");
            assertTrue(spans.get(hot)[1] > 0.8 - SLACK - BAND - 1e-3, hot + " at the hottest climate");
        }
    }
}
