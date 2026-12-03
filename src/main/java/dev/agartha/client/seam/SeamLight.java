package dev.agartha.client.seam;

import java.util.Arrays;

/**
 * The far shaft's light, layer by layer. The far Maw is the near one mirrored, so its layer
 * L is lit as the near shaft's layer L: the near light is sampled at a few heights above the
 * seam and passed to the shader, which interpolates between them and looks the result up in
 * the lightmap, as terrain does.
 *
 * <p>Each sample is block light * 16 + sky light (0-255). Three samples share a float, which
 * holds integers up to 2^24 exactly: {@code s0 + 256 s1 + 65536 s2}. seam_portal.fsh decodes
 * them with the same layers ({@link #LAYERS}); SeamLightTest checks that the two agree.
 */
final class SeamLight {
    /** Layers above the seam the light is sampled at, from the return pad's top (where the
     *  view starts) to the far shaft's top: dense near the pad, where the far shaft fills
     *  most of the window, sparse higher up. */
    static final int[] LAYERS = {45, 46, 48, 51, 55, 60, 66, 73, 81, 89, 97, 105, 113, 121, 128};
    /** Floats the samples pack into. */
    static final int PACKED = LAYERS.length / 3;

    private SeamLight() {
    }

    static int sample(int blockLight, int skyLight) {
        return Math.clamp(blockLight, 0, 15) * 16 + Math.clamp(skyLight, 0, 15);
    }

    static float[] pack(int[] samples) {
        if (samples.length != LAYERS.length) throw new IllegalArgumentException("One sample per layer");
        float[] packed = new float[PACKED];
        for (int i = 0; i < PACKED; i++) {
            packed[i] = samples[3 * i] + 256.0F * samples[3 * i + 1] + 65536.0F * samples[3 * i + 2];
        }
        return packed;
    }

    /** As seam_portal.fsh decodes it. */
    static int unpack(float[] packed, int index) {
        return ((int) packed[index / 3] >> (8 * (index % 3))) & 255;
    }

    /** As seam_portal.fsh interpolates: (block light, sky light) at a far layer. */
    static float[] at(float[] packed, float layer) {
        int upper = 0;
        while (upper < LAYERS.length && LAYERS[upper] <= layer) upper++;
        int lower = Math.max(upper - 1, 0);
        upper = Math.min(upper, LAYERS.length - 1);
        float t = upper == lower ? 0.0F : Math.clamp((layer - LAYERS[lower]) / (LAYERS[upper] - LAYERS[lower]), 0.0F, 1.0F);
        int a = unpack(packed, lower), b = unpack(packed, upper);
        return new float[]{
                (a >> 4) + ((b >> 4) - (a >> 4)) * t,
                (a & 15) + ((b & 15) - (a & 15)) * t};
    }

    static boolean same(float[] a, float[] b) {
        return Arrays.equals(a, b);
    }
}
