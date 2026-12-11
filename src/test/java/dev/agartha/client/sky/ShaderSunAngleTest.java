package dev.agartha.client.sky;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ShaderSunAngleTest {
    @Test void shaderLightingUsesTheClockOrbitThatPacksReconstruct() {
        assertEquals(90F, AgarthaSkyboxRenderer.shaderSunAngle(6000L), .0001F);
        assertEquals(270F, AgarthaSkyboxRenderer.shaderSunAngle(18000L), .0001F);
        assertTrue(AgarthaSkyboxRenderer.shaderSunAngle(12000L) < 180F);
        assertTrue(AgarthaSkyboxRenderer.shaderSunAngle(13000L) > 180F);
        assertEquals(AgarthaSkyboxRenderer.shaderSunAngle(18000L),
                AgarthaSkyboxRenderer.shaderSunAngle(42000L));
        assertEquals(AgarthaSkyboxRenderer.shaderSunAngle(23999L),
                AgarthaSkyboxRenderer.shaderSunAngle(-1L));
    }
}
