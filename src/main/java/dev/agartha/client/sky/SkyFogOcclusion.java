package dev.agartha.client.sky;

import dev.agartha.client.LeylineClearing;
import dev.agartha.client.biome.AgarthaBiomeVisuals;
import dev.agartha.config.AgarthaConfig;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * How much of Agartha's sky (far shore, clouds, islands, Black Sun) the biome's fog hides.
 * Hazy biomes' fog reaches the sky as it reaches terrain: in Mistwood the sky is fog, in
 * clear biomes it is untouched. The amount follows the biome's fog distance
 * ({@link AgarthaBiomeVisuals#fogFar}), not the render distance, lifts over leylines as the
 * fog does, and eases between biomes. The colour is the fog colour of the frame.
 */
public final class SkyFogOcclusion {
    /** Fog distance (share of the biome fog range) at and below which the sky is hidden. */
    private static final float FULL_AT = 0.30F;
    /** Fog distance at and above which the sky is clear. */
    private static final float NONE_AT = 0.80F;
    /** Easing rate per second towards the current biome's amount. */
    private static final float EASE = 2.5F;
    private static float red = 1.0F, green = 1.0F, blue = 1.0F, amount;
    private static long lastNanos;

    private SkyFogOcclusion() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SkyFogOcclusion::recordColor);
    }

    private static void recordColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        red = event.getRed();
        green = event.getGreen();
        blue = event.getBlue();
    }

    /** How hazy a biome with this fog distance is: 0 (open, the sky stays clear) to 1 (its fog is the biome). */
    public static float target(float fogFar) {
        float t = Math.clamp((fogFar - FULL_AT) / (NONE_AT - FULL_AT), 0.0F, 1.0F);
        return 1.0F - t * t * (3.0F - 2.0F * t);
    }

    /** This frame's eased amount, 0..1. */
    static float amount(AgarthaBiomeVisuals visuals, boolean mawInterior) {
        float goal = 0.0F;
        if (!mawInterior && AgarthaConfig.biomeFog() && visuals != null) {
            goal = target(visuals.fogFar()) * (1.0F - LeylineClearing.amount());
        }
        long now = System.nanoTime();
        float seconds = lastNanos == 0L ? 1.0F : Math.min(1.0F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;
        amount += (goal - amount) * (1.0F - (float) Math.exp(-EASE * seconds));
        return amount;
    }

    /** The eased amount of the last frame drawn. */
    public static float current() { return amount; }

    static float red() { return red; }
    static float green() { return green; }
    static float blue() { return blue; }
}
