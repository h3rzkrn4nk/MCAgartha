package dev.agartha.client.seam;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class SeamLightTest {
    private static final Path FRAGMENT = Path.of(System.getProperty("agartha.resources"))
            .resolve("assets/agartha/shaders/core/seam_portal.fsh");

    @Test void everySampleSurvivesPacking() {
        Random random = new Random(5);
        for (int trial = 0; trial < 2_000; trial++) {
            int[] samples = new int[SeamLight.LAYERS.length];
            for (int i = 0; i < samples.length; i++) {
                samples[i] = trial == 0 ? 255 : SeamLight.sample(random.nextInt(16), random.nextInt(16));
            }
            float[] packed = SeamLight.pack(samples);
            assertEquals(SeamLight.PACKED, packed.length);
            for (int i = 0; i < samples.length; i++) assertEquals(samples[i], SeamLight.unpack(packed, i), "sample " + i);
        }
        assertEquals(15 * 16 + 7, SeamLight.sample(15, 7));
        assertEquals(0, SeamLight.sample(-3, -1));
        assertEquals(255, SeamLight.sample(99, 99));
    }

    @Test void interpolatesBetweenSampledLayers() {
        int[] samples = new int[SeamLight.LAYERS.length];
        for (int i = 0; i < samples.length; i++) samples[i] = SeamLight.sample(i, 15 - i);
        float[] packed = SeamLight.pack(samples);
        for (int i = 0; i < samples.length; i++) {
            assertArrayEquals(new float[]{i, 15 - i}, SeamLight.at(packed, SeamLight.LAYERS[i]), 1e-6F, "at layer " + SeamLight.LAYERS[i]);
        }
        // Halfway between the first two sampled layers (samples 0 and 1).
        assertArrayEquals(new float[]{0.5F, 14.5F},
                SeamLight.at(packed, (SeamLight.LAYERS[0] + SeamLight.LAYERS[1]) / 2.0F), 1e-6F);
        // Below the first and above the last sampled layer: held.
        assertArrayEquals(new float[]{0, 15}, SeamLight.at(packed, 0), 1e-6F);
        assertArrayEquals(new float[]{14, 1}, SeamLight.at(packed, 500), 1e-6F);
    }

    /** The shader decodes with the same layers, packing and interpolation. */
    @Test void shaderAgrees() throws IOException {
        String fragment = Files.readString(FRAGMENT);
        var match = Pattern.compile("LIGHT_LAYERS\\[LIGHT_SAMPLES\\] = float\\[LIGHT_SAMPLES\\]\\(([^)]*)\\)").matcher(fragment);
        assertTrue(match.find(), "light layers in seam_portal.fsh");
        int[] layers = Arrays.stream(match.group(1).split(",")).mapToInt(v -> (int) Float.parseFloat(v.trim())).toArray();
        assertArrayEquals(SeamLight.LAYERS, layers);
        assertTrue(fragment.contains("const int LIGHT_SAMPLES = " + SeamLight.LAYERS.length + ";"));
        assertTrue(fragment.contains("float bits = word == 0 ? ShaftParams[0].w : ShaftParams[3][word - 1];"));
        assertTrue(fragment.contains("return (int(bits) >> (8 * (index - 3 * word))) & 255;"));
        assertTrue(fragment.contains("vec2 levels = mix(vec2(a >> 4, a & 15), vec2(b >> 4, b & 15), t);"));
        assertEquals(3 * SeamLight.PACKED, SeamLight.LAYERS.length, "every float holds three samples");
        assertEquals(5, SeamLight.PACKED, "ShaftParams has room for five: [0].w and [3]");
    }

    @Test void layersCoverTheFarShaft() {
        for (int i = 1; i < SeamLight.LAYERS.length; i++) assertTrue(SeamLight.LAYERS[i] > SeamLight.LAYERS[i - 1]);
        assertEquals(SeamPortalRenderer.FAR_DEPTH, SeamLight.LAYERS[SeamLight.LAYERS.length - 1]);
        assertEquals(SeamPortalRenderer.VIEW_HEIGHT, SeamLight.LAYERS[0], "sampled from where the view starts");
    }
}
