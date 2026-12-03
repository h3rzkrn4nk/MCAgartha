package dev.agartha.client.seam;

import dev.agartha.client.sky.AgarthaDayCycle;
import java.util.Optional;
import net.minecraft.util.ARGB;
import net.minecraft.util.EasingType;
import net.minecraft.util.KeyframeTrack;
import net.minecraft.util.KeyframeTrackSampler;
import net.minecraft.world.attribute.LerpFunction;
import org.joml.Vector4f;

/**
 * How the sky beyond a seam looks at a given time of day. Both dimensions run on the
 * overworld clock, so the far side's day and night follow from the viewer's clock alone.
 *
 * <p>The curves rebuild the two timelines' tracks with vanilla's own keyframe sampler and
 * easing. SeamSkyTest decodes the real timeline files and checks that they still agree.
 */
public final class SeamSky {
    static final int PERIOD_TICKS = 24_000;

    /** Vanilla data/minecraft/timeline/day.json, visual/sky_color: white by day, black at night. */
    static final KeyframeTrack<Integer> OVERWORLD_SKY_COLOR = new KeyframeTrack.Builder<Integer>()
            .addKeyframe(133, 0xFFFFFFFF)
            .addKeyframe(11_867, 0xFFFFFFFF)
            .addKeyframe(13_670, 0xFF000000)
            .addKeyframe(22_330, 0xFF000000)
            .build();
    /** data/agartha/timeline/day_dusk.json, gameplay/sky_light_level (a multiplier of 15). */
    static final KeyframeTrack<Float> AGARTHA_SKY_LIGHT = new KeyframeTrack.Builder<Float>()
            .addKeyframe(0, 1.0F)
            .addKeyframe(10_000, 1.0F)
            .addKeyframe(16_000, 0.2F)
            .addKeyframe(19_000, 0.0F)
            .setEasing(EasingType.cubicBezier(0.42F, 0.0F, 0.58F, 1.0F))
            .build();

    private static final KeyframeTrackSampler<Integer> OVERWORLD_SKY_COLOR_SAMPLER =
            OVERWORLD_SKY_COLOR.bakeSampler(Optional.of(PERIOD_TICKS), LerpFunction.ofColor());
    private static final KeyframeTrackSampler<Float> AGARTHA_SKY_LIGHT_SAMPLER =
            AGARTHA_SKY_LIGHT.bakeSampler(Optional.of(PERIOD_TICKS), LerpFunction.ofFloat());

    private SeamSky() {
    }

    /** Overworld night, 0 by day to 1 at night: one minus vanilla's sky colour multiplier,
     *  so the seam turns dark exactly when the overworld sky does. */
    public static float overworldNight(long ticks) {
        return 1.0F - ARGB.red(OVERWORLD_SKY_COLOR_SAMPLER.sample(ticks)) / 255.0F;
    }

    /** The Agartha sky renderer's light level (0.30 to 1) at this time: the timeline's sky
     *  light, turned into sky darkness as Level.updateSkyBrightness does. */
    public static float agarthaLight(long ticks) {
        float skyLight = 15.0F * AGARTHA_SKY_LIGHT_SAMPLER.sample(ticks);
        int skyDarken = (int) (15.0F - skyLight);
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
