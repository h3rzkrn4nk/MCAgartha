package dev.agartha.client.compat;

import dev.agartha.client.dream.DreamClient;

/**
 * The dream trials' and the Guardian fight's fog under shader packs. Packs ignore vanilla fog
 * (and draw the Astral realm as the End), so the dreams looked clear and far. The same two
 * channels as {@link ShaderBiomeFog} carry it: the Darkness fog uniform fades terrain at the
 * dream's fog distance, and the fogColor uniform takes the dream's colour.
 */
public final class ShaderDreamFog {
    private ShaderDreamFog() {}

    /** Darkness fog value (Complementary: exp(-(d * 0.075 * f)^4)), ~95% opaque at the dream's fog end. */
    public static float darknessFog() {
        return darknessFog(DreamClient.shaderFogEnd());
    }

    static float darknessFog(float fogEnd) {
        // Vanilla's Darkness never passes 1; packs can over-darken beyond it, so very close fog stops there.
        return fogEnd <= 0.0F ? 0.0F : Math.min(1.0F, 1.316F / (0.075F * fogEnd));
    }

    /** Darkness light factor: dims the pack's lighting where the dream fog alone is too weak to. */
    public static float lightFactor() {
        return DreamClient.shaderLightDim();
    }

    /** In the dark lesson labyrinths the pack's brightness-scaled minimum light is turned off. */
    public static boolean zeroBrightness() {
        return DreamClient.darkLessonWorld();
    }

    /** The dream's fog colour, or null outside a dream. */
    public static float[] color() {
        return DreamClient.dreamFogColor();
    }
}
