package dev.agartha.client.biome;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UndergroundTest {
    @Test void onlyDarkDeepDryPlacesAreCaves() {
        assertTrue(Underground.isDeep(0, 40, 130, false));
        assertTrue(Underground.isDeep(0, 118, 130, false));
        assertFalse(Underground.isDeep(0, 125, 130, false), "cellar");
        assertFalse(Underground.isDeep(4, 40, 130, false), "cave mouth");
        assertFalse(Underground.isDeep(0, 40, 105, true), "sea floor");
    }
}
