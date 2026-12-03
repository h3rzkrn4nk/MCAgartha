package dev.agartha.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ToxicWaterTest {
    private static final Path DATA = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
            .resolve("data/agartha");

    @Test void dosesOnlyInToxicWater() {
        assertTrue(ToxicWater.shouldDose(true, true, false, false, 0));
        assertFalse(ToxicWater.shouldDose(false, true, false, false, 0), "dry land");
        assertFalse(ToxicWater.shouldDose(true, false, false, false, 0), "ordinary water");
        assertFalse(ToxicWater.shouldDose(true, true, true, false, 0), "spectator");
        assertFalse(ToxicWater.shouldDose(true, true, false, true, 0), "creative");
    }

    @Test void topsUpWithoutStacking() {
        assertTrue(ToxicWater.shouldDose(true, true, false, false, ToxicWater.TOP_UP_BELOW - 1));
        assertFalse(ToxicWater.shouldDose(true, true, false, false, ToxicWater.TOP_UP_BELOW));
        assertFalse(ToxicWater.shouldDose(true, true, false, false, ToxicWater.DURATION));
        // Checked often enough that a stay in the water never lets the poison lapse.
        assertTrue(ToxicWater.TOP_UP_BELOW > ToxicWater.INTERVAL);
        assertTrue(ToxicWater.DURATION > ToxicWater.TOP_UP_BELOW);
    }

    @Test void bothSadisticSwampsAreToxic() throws IOException {
        var json = JsonParser.parseString(Files.readString(DATA.resolve("tags/worldgen/biome/toxic_water.json"))).getAsJsonObject();
        List<String> values = new ArrayList<>();
        json.getAsJsonArray("values").forEach(v -> values.add(v.getAsString()));
        assertEquals(List.of("agartha:sadistic_swamp", "agartha:sadistic_swamp_hills"), values);
        for (String biome : values) {
            assertTrue(Files.exists(DATA.resolve("worldgen/biome/" + biome.substring("agartha:".length()) + ".json")), biome);
        }
    }
}
