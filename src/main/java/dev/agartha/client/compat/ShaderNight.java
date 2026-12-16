package dev.agartha.client.compat;

import dev.agartha.Agartha;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;

/**
 * Atmospheric night uniforms for shader packs in Agartha. Keep distant terrain and
 * volumetric light in balance with the custom sky while the pack lights nearby blocks.
 */
public final class ShaderNight {
    private static final Identifier AGARTHA = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "agartha");

    private ShaderNight() {}

    public static float fogFactor() {
        Minecraft minecraft = Minecraft.getInstance();
        float night = night(minecraft);
        if (night <= 0.0F) return 0.0F;
        // Match the dark sky before the pack's bright horizon fog dominates the terrain.
        // Scale to the normal view distance even when Distant Horizons extends the view.
        float blackAt = Math.max(72F, minecraft.options.getEffectiveRenderDistance() * 16F * 0.30F);
        // Complementary uses exp(-x^4), with x = distance * 0.075 * darknessFactor.
        return night * 1.316F / (0.075F * blackAt);
    }

    /** Complementary's moon shafts otherwise add a pale band after terrain fog is applied. */
    public static float volumetricDarkness() {
        return night(Minecraft.getInstance());
    }

    /** Dims moonlight and ambient lighting as Agartha approaches midnight. */
    public static double skyDimming() {
        long time = timeInAgartha();
        return 0.79 * ease((time - 15_000.0) / 3_000.0) * ease((24_000.0 - time) / 5_800.0);
    }

    /** Reduces the shader pack's block-light gain while keeping the emitters visible. */
    public static double blockDimming() {
        long time = timeInAgartha();
        return 0.49 * ease((time - 10_000.0) / 7_000.0) * ease((24_000.0 - time) / 3_600.0);
    }

    private static long timeInAgartha() {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().identifier().equals(AGARTHA)) return 0L;
        return Math.floorMod(level.getOverworldClockTime(), 24_000L);
    }

    private static double ease(double value) {
        double t = Math.clamp(value, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static float night(Minecraft minecraft) {
        var level = minecraft.level;
        if (level == null || !level.dimension().identifier().equals(AGARTHA)) return 0.0F;
        var camera = minecraft.gameRenderer.getMainCamera();
        float daylight = camera.attributeProbe().getValue(EnvironmentAttributes.SKY_LIGHT_FACTOR, 1.0F);
        return Math.clamp((1F - daylight) / 0.98F, 0F, 1F);
    }
}
