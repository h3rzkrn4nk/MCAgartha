package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Floating islands stay in the 3×3 chunks a feature may build in ("setBlock in a far chunk"). */
class DreamingExpanseIslandReachTest {
    @Test
    void everyIslandFitsFromEveryStart() {
        for (int chunk = -3; chunk <= 3; chunk++) {
            int start = chunk * 16;
            for (int origin = start; origin < start + 16; origin++) {
                for (int radius = 5; radius <= 21; radius++) {
                    int centre = DreamingExpanseFeature.fitCentre(origin, radius);
                    assertEquals(chunk, centre >> 4, "centre leaves its chunk");
                    assertTrue(centre - radius - 2 >= start - 16 && centre + radius + 2 <= start + 31,
                            "radius " + radius + " from " + origin);
                    if (radius <= 14) assertEquals(origin, centre, "an island that fits is not moved");
                }
            }
        }
    }
}
