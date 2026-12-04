package dev.agartha.effect;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class HealingWaterTest {
    @Test void dosesOnlyWhenBathingInHealingWater() {
        assertTrue(HealingWater.shouldDose(true, true, false, 0, 0));
        assertFalse(HealingWater.shouldDose(false, true, false, 0, 0), "dry land");
        assertFalse(HealingWater.shouldDose(true, false, false, 0, 0), "ordinary water");
        assertFalse(HealingWater.shouldDose(true, true, true, 0, 0), "spectator");
    }

    @Test void topsUpWithoutStackingOrWeakening() {
        assertTrue(HealingWater.shouldDose(true, true, false, HealingWater.TOP_UP_BELOW - 1, 0));
        assertFalse(HealingWater.shouldDose(true, true, false, HealingWater.TOP_UP_BELOW, 0));
        assertFalse(HealingWater.shouldDose(true, true, false, 0, 1), "a stronger Regeneration stays");
        // Regeneration I heals at multiples of 50 remaining ticks: each dose must reach one.
        assertTrue(HealingWater.DURATION >= 50 && HealingWater.TOP_UP_BELOW <= 50);
    }

    @Test void hotSpringsAreHealingWater() throws Exception {
        Path tag = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
                .resolve("data/agartha/tags/worldgen/biome/healing_water.json");
        assertTrue(Files.readString(tag).contains("\"agartha:hot_springs\""));
    }
}
