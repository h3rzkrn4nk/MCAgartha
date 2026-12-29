package dev.agartha.client.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.client.biome.FogDensity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SkyFogOcclusionTest {
    /** Each kind of fog closes the view in more than the one before, along the ground and up in the sky. */
    @Test void theThreeKindsOfFogGetDenser() {
        FogDensity[] kinds = {FogDensity.HAZE, FogDensity.MIST, FogDensity.MURK};
        for (int i = 0; i < kinds.length; i++) {
            assertTrue(kinds[i].near() < kinds[i].far(), kinds[i] + " starts before it ends");
            assertTrue(kinds[i].overhead() <= kinds[i].lowSky(), kinds[i] + " is thickest at the horizon");
            if (i == 0) continue;
            assertTrue(kinds[i].far() < kinds[i - 1].far() - 0.15F, kinds[i] + " hides more land");
            assertTrue(kinds[i].overhead() > kinds[i - 1].overhead() + 0.15F, kinds[i] + " hides more sky");
        }
    }

    @ParameterizedTest @CsvSource({"mistwood, MURK", "ominous_woods, MURK", "sadistic_swamp, MURK", "azure_caverns, MURK",
            "foggy_hills, MIST", "dreaming_expanse, MIST",
            "auroral_den, HAZE", "hot_springs, HAZE", "frostspire_ranges, HAZE",
            "alpine_meadows, CLEAR", "tropics, CLEAR", "desert, CLEAR",
            "volcano, CLEAR", "ember_basin, CLEAR", "volcanic_cliffs, CLEAR", "volcanic_beach, CLEAR"})
    void biomesHaveTheirKindOfFog(String biome, FogDensity density) {
        AgarthaBiomeVisuals visuals = AgarthaBiomeVisuals.forBiomeId("agartha:" + biome);
        assertEquals(density, visuals.density());
        if (density != FogDensity.CLEAR) assertEquals(density.far(), visuals.fogFar());
    }

    @Test void openBiomesKeepTheirSky() {
        assertEquals(0.0F, SkyFogOcclusion.target(AgarthaBiomeVisuals.forBiomeId("alpine_meadows")));
        assertEquals(1.0F, SkyFogOcclusion.target(AgarthaBiomeVisuals.forBiomeId("mistwood")));
    }
}
