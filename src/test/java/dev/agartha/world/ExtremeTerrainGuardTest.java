package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.select;
import static dev.agartha.world.BiomeTestData.unquantize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Volcano, Canyon, Jagged Peaks and Inland Jagged Peaks only appear inside their own
 *  climate: nearest-climate matching would otherwise let them win far outside it. */
class ExtremeTerrainGuardTest {
    private static final double INLAND_MIN = unquantize(AgarthaBiomeSource.INLAND_MIN_C);

    /** The climate each guarded biome needs (t, h, c, e). */
    static boolean allowed(String biome, double t, double h, double c, double e) {
        long qt = q(t), qh = q(h), qc = q(c), qe = q(e);
        return switch (biome) {
            case "volcano" -> qt >= q(0.64) && qh <= q(0.25) && qc >= q(0.0) && qe <= q(-0.05);
            case "canyon" -> qt >= q(0.32) && qh <= q(-0.08) && qc >= q(-0.12) && qe <= q(-0.32);
            case "jagged_peaks" -> qc >= q(0.18) && qe <= q(-0.55);
            case "inland_jagged_peaks" -> qc >= q(0.30) && qe <= q(-0.65) && qt >= q(0.0) && qt <= q(0.42);
            default -> true;
        };
    }

    private static long q(double value) { return BiomeTestData.q(value); }

    @Test void guardedBiomesNeverAppearOutsideTheirClimate() {
        var s = new BiomeTestData.Samples(31);
        List<String> wrong = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        for (int i = 0; i < 1_000_000; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(INLAND_MIN, 1.0), e = s.climate();
            String b = select(t, h, c, e, s.between(0, 1), s.climate());
            seen.merge(b, 1, Integer::sum);
            if (!allowed(b, t, h, c, e) && wrong.size() < 20)
                wrong.add(b + " at T " + t + " H " + h + " C " + c + " E " + e);
        }
        assertEquals(List.of(), wrong);
        for (String guarded : List.of("volcano", "canyon", "jagged_peaks", "inland_jagged_peaks"))
            assertTrue(seen.getOrDefault(guarded, 0) > 0, guarded + " never appears: its guard shuts it out entirely");
    }

    @Test void aVolcanoClimateJustTooColdFallsBackToAnotherBiome() {
        // Find a climate where Volcano wins, then cool it just past the guard.
        var s = new BiomeTestData.Samples(32);
        for (int i = 0; i < 200_000; i++) {
            double t = s.between(0.64, 1), h = s.between(-1, 0.25), c = s.between(0, 0.9), e = s.between(-1, -0.05), w = s.climate();
            if (!select(t, h, c, e, 0.5, w).equals("volcano")) continue;
            assertNotEquals("volcano", select(0.6395, h, c, e, 0.5, w));
            assertNotEquals("volcano", select(t, 0.2505, c, e, 0.5, w));
            assertNotEquals("volcano", select(t, h, c, -0.0495, 0.5, w));
            return;
        }
        throw new AssertionError("no Volcano climate found");
    }

    @Test void guardFallbacksAreNeverAnotherExtremeBiome() {
        // Outside their climates the guards re-pick from entries without extreme terrain.
        var s = new BiomeTestData.Samples(33);
        for (int i = 0; i < 200_000; i++) {
            double t = s.climate(), h = s.climate(), c = s.between(INLAND_MIN, 1), e = s.climate();
            String b = select(t, h, c, e, 0.5, s.climate());
            if (b.equals("volcano") || b.equals("canyon") || b.equals("jagged_peaks") || b.equals("inland_jagged_peaks"))
                assertTrue(allowed(b, t, h, c, e), b);
        }
    }
}
