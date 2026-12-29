package dev.agartha.client.biome;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BiomeAmbienceTest {
    private static final String WAVES = "ambient.cliffs.additions";

    @Test void openAirIsLoudAndCavesAreSilent() {
        assertEquals(1, BiomeAmbience.loudness(WAVES, 15, 106, false));
        assertEquals(0, BiomeAmbience.loudness(WAVES, 0, 40, false));
        assertTrue(BiomeAmbience.loudness("ambient.forest.additions", 5, 120, false) < 0.5F);
        assertTrue(BiomeAmbience.loudness("ambient.sea.additions", 15, 100, true) < 0.2F);
    }

    @Test void wavesFadeWithHeightButOtherAmbienceDoesNot() {
        float top = BiomeAmbience.loudness(WAVES, 15, 170, false);
        assertTrue(top < 0.7F && top > 0.4F, "" + top);
        assertEquals(0.15F, BiomeAmbience.loudness("ambient.shore.additions", 15, 100, true));
        assertEquals(1, BiomeAmbience.loudness("ambient.cold.additions", 15, 300, false));
    }

    @Test void caveBiomesKeepTheirSoundWithoutSky() {
        assertEquals(1, BiomeAmbience.loudness("ambient.cave.roots.additions", 0, 30, false));
    }
}
