package dev.agartha.client.compat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ShaderDreamFogTest {
    @Test void dreamFogReachesShaderPacksAtTheDreamsDistance() {
        assertEquals(0F, ShaderDreamFog.darknessFog(0F));
        // ~95% opaque at the fog end: exp(-(d * 0.075 * f)^4) = 0.05.
        float f = ShaderDreamFog.darknessFog(80F);
        assertEquals(0.05, Math.exp(-Math.pow(80 * 0.075 * f, 4)), 0.002);
        // Closer fog is thicker, but never past vanilla's full Darkness.
        assertTrue(ShaderDreamFog.darknessFog(22F) > f);
        assertEquals(1F, ShaderDreamFog.darknessFog(10F));
    }
}
