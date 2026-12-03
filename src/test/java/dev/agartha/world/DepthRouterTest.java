package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

/** Cave layers are defined in depth; their block heights rely on the noise router's depth
 *  being the pure Y function clamp(-1.5 + 0.015 y, -1, 1). */
class DepthRouterTest {
    private static JsonObject settings() {
        return BiomeTestData.read(BiomeTestData.DATA.resolve("worldgen/noise_settings/agartha.json"));
    }

    @Test void depthIsAPureFunctionOfY() {
        JsonObject depth = settings().getAsJsonObject("noise_router").getAsJsonObject("depth");
        assertEquals("minecraft:clamp", depth.get("type").getAsString());
        assertEquals(-1.0, depth.get("min").getAsDouble());
        assertEquals(1.0, depth.get("max").getAsDouble());
        JsonObject add = depth.getAsJsonObject("input");
        assertEquals("minecraft:add", add.get("type").getAsString());
        assertEquals(-1.5, add.get("argument1").getAsDouble());
        JsonObject mul = add.getAsJsonObject("argument2");
        assertEquals("minecraft:mul", mul.get("type").getAsString());
        assertEquals(0.015, mul.get("argument1").getAsDouble());
        assertEquals("minecraft:y", mul.get("argument2").getAsString());
    }

    @Test void worldHeightAndSeaLevelMatchTheLayerDesign() {
        JsonObject settings = settings();
        assertEquals(105, settings.get("sea_level").getAsInt());
        JsonObject noise = settings.getAsJsonObject("noise");
        assertEquals(0, noise.get("min_y").getAsInt());
        assertEquals(384, noise.get("height").getAsInt());
    }

    @Test void depthSpansTheWorld() {
        assertEquals(-1.0, BiomeTestData.depthAt(0), 1e-9);
        assertEquals(0.0, BiomeTestData.depthAt(100), 1e-9);
        assertEquals(1.0, BiomeTestData.depthAt(383), 1e-9);
    }
}
