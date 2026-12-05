package dev.agartha.client.seam;

import dev.agartha.client.sky.AgarthaDayCycle;
import dev.agartha.world.AgarthaTimeline;
import net.minecraft.util.Mth;
import org.joml.Vector4f;

/**
 * How the sky beyond a seam looks at a given time of day. Both dimensions run on the
 * overworld clock, so the far side's day and night follow from the viewer's clock alone.
 *
 * <p>The overworld side uses vanilla 1.21.1's sky brightness (ClientLevel.getSkyColor's
 * multiplier on DimensionType.timeOfDay); the Agartha side uses the sky light that
 * LevelSkyDarkenMixin sets from {@link AgarthaTimeline}, as the Agartha sky renderer reads it.
 */
public final class SeamSky {
    static final int PERIOD_TICKS = 24_000;

    private SeamSky() {
    }

    /** Overworld night, 0 by day to 1 at night: one minus vanilla's sky colour multiplier,
     *  so the seam turns dark exactly when the overworld sky does. */
    public static float overworldNight(long ticks) {
        // DimensionType.timeOfDay for a dimension without fixed time (the overworld).
        double day = Mth.frac(ticks / 24_000.0 - 0.25);
        float celestial = (float) (day * 2.0 + (0.5 - Math.cos(day * Math.PI) / 2.0)) / 3.0F;
        float brightness = Mth.clamp(Mth.cos(celestial * (float) (Math.PI * 2)) * 2.0F + 0.5F, 0.0F, 1.0F);
        return 1.0F - brightness;
    }

    /** The Agartha sky renderer's light level (0.30 to 1) at this time: one minus the sky
     *  darkness over 11, as AgarthaSkyboxRenderer turns Level.getSkyDarken into light. */
    public static float agarthaLight(long ticks) {
        int skyDarken = AgarthaTimeline.skyDarken(ticks, 0.0F, 0.0F);
        return Math.max(0.30F, 1.0F - Math.clamp(skyDarken / 11.0F, 0.0F, 1.0F));
    }

    /** Colour modulator for the Agartha panorama: rgb is the sky renderer's light tint (its
     *  day cycle and night warmth), alpha the share of the starry night panorama (as the
     *  starry far shore fades in). */
    public static Vector4f agartha(long ticks, Vector4f out) {
        long timeOfDay = Math.floorMod(ticks, (long) PERIOD_TICKS);
        float light = agarthaLight(timeOfDay);
        float warmth = AgarthaDayCycle.nightProgress(timeOfDay);
        float starry = AgarthaDayCycle.smoothstep(warmth);
        return out.set(light + 0.04F * warmth, light - 0.02F * warmth, light - 0.08F * warmth, starry);
    }

    /** Colour modulator for the overworld panorama: the panoramas carry their own light, and
     *  alpha is the share of the night panorama. */
    public static Vector4f overworld(long ticks, Vector4f out) {
        return out.set(1.0F, 1.0F, 1.0F, overworldNight(ticks));
    }

}
