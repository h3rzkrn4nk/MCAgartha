package dev.agartha.client.sky;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AstralSkyRendererTest {
    @Test void shaderPacksGetTheAstralSkyAndVanillaKeepsItsOwn() {
        assertTrue(AstralSkyRenderer.afterShaders(true, true));
        assertFalse(AstralSkyRenderer.afterShaders(false, true));
        assertFalse(AstralSkyRenderer.afterShaders(true, false));
        assertEquals(1F, AstralSkyRenderer.skyBrightness(false));
        assertEquals(0F, AstralSkyRenderer.skyBrightness(true), "the Guardian's void stays black");
        assertEquals(0xFF282828, AstralSkyRenderer.END_SKY_COLOR);
    }

    @Test void astralDimensionUsesTheAstralSkybox() throws Exception {
        var json = JsonParser.parseString(Files.readString(
                Path.of(System.getProperty("agartha.resources", "src/main/resources"))
                        .resolve("data/agartha/dimension_type/agartha_astral_real.json"))).getAsJsonObject();
        assertEquals(AstralSkyRenderer.ID.toString(),
                json.getAsJsonObject("attributes").get("neoforge:custom_skybox").getAsString());
        assertEquals("end", json.get("skybox").getAsString());
    }
}
