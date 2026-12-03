package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

/**
 * Ocean floors carry seabed relief (density_function/ocean_relief): noise shape times a
 * scale that grows with the water depth over the base floor. Its constants must keep every
 * bump under the sea surface and every trough clear of the world's bottom.
 */
class OceanReliefTest {
    private static final double SEA_SURFACE = 104;
    private static final double DEEPEST_BASE_FLOOR = 30; // ocean_bathymetry's open-ocean floor

    private static JsonObject density(String name) {
        return BiomeTestData.read(BiomeTestData.DATA.resolve("worldgen/density_function/" + name + ".json"));
    }

    @Test void coastalSurfaceAddsReliefToTheBaseFloor() {
        JsonObject sum = density("coastal_surface").getAsJsonObject("argument");
        assertEquals("minecraft:add", sum.get("type").getAsString());
        assertEquals("agartha:seabed_base", sum.get("argument1").getAsString());
        assertEquals("agartha:ocean_relief", sum.get("argument2").getAsString());
    }

    @Test void reliefStaysUnderwaterAndAboveTheBottom() {
        JsonObject product = density("ocean_relief").getAsJsonObject("argument");
        JsonObject scale = product.getAsJsonObject("argument1");
        JsonObject shape = product.getAsJsonObject("argument2");
        assertEquals("minecraft:clamp", scale.get("type").getAsString());
        assertEquals("minecraft:clamp", shape.get("type").getAsString());
        double perDepth = scale.getAsJsonObject("input").get("argument1").getAsDouble();
        JsonObject depth = scale.getAsJsonObject("input").getAsJsonObject("argument2");
        assertEquals(SEA_SURFACE, depth.get("argument1").getAsDouble(), "depth is measured from the sea surface");
        assertEquals(0, scale.get("min").getAsDouble(), "no relief where the base floor is above water");
        double maxScale = scale.get("max").getAsDouble();
        double up = shape.get("max").getAsDouble(), down = shape.get("min").getAsDouble();

        // A bump rises at most perDepth * up of the water depth: under half, never an island.
        assertTrue(perDepth * up <= 0.5, "bumps reach " + perDepth * up + " of the depth");
        // The deepest trough: the open-ocean floor less the full scale.
        double deepest = DEEPEST_BASE_FLOOR + Math.min(maxScale, perDepth * (SEA_SURFACE - DEEPEST_BASE_FLOOR)) * down;
        assertTrue(deepest >= 12, "troughs reach Y" + deepest);
        // And it is real relief: at least ten blocks either way in open ocean.
        assertTrue(maxScale * up >= 10 && -maxScale * down >= 10, "relief " + maxScale * down + ".." + maxScale * up);
    }

    @Test void seabedNoisesExist() {
        for (String noise : new String[]{"seabed", "seabed_ridges"}) {
            assertTrue(java.nio.file.Files.exists(BiomeTestData.DATA.resolve("worldgen/noise/" + noise + ".json")), noise);
        }
    }
}
