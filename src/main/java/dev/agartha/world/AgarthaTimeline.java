package dev.agartha.world;

/**
 * Agartha's day/dusk cycle (data/agartha/timeline/day_dusk.json), sampled the way 26.1's
 * timelines are: keyframes on the overworld clock, wrapping every 24000 ticks, eased with
 * the timeline's cubic bezier (0.42, 0, 0.58, 1). 1.21.1 has no timelines, so the tracks
 * the port needs are rebuilt here and read by the sky darkening mixins, the lightmap and the
 * sky renderer. Pure functions of the time of day: safe on the server and in tests.
 */
public final class AgarthaTimeline {
    public static final int PERIOD_TICKS = 24_000;

    /** Smooth dusk and dawn, with full darkness from midnight through the late night. */
    public static float nightDarkness(long ticks) {
        long time = Math.floorMod(ticks, PERIOD_TICKS);
        float dusk = Math.clamp((time - 10000F) / 8000F, 0F, 1F);
        float dawn = Math.clamp((24000F - time) / 3000F, 0F, 1F);
        return dusk * dusk * (3F - 2F * dusk) * dawn * dawn * (3F - 2F * dawn);
    }

    private static final int[] LIGHT_TICKS = {0, 10_000, 16_000, 19_000};
    /** gameplay/sky_light_level: the share of full sky light (15) the sun gives. */
    private static final float[] SKY_LIGHT_LEVEL = {1.0F, 1.0F, 0.2F, 0.0F};
    /** visual/sky_light_factor: how bright sky light looks in the lightmap. */
    private static final int[] VISUAL_LIGHT_TICKS = {0, 10_000, 16_000, 19_000, 23_000};
    private static final float[] SKY_LIGHT_FACTOR = {1.0F, 1.0F, 0.06F, 0.015F, 0.10F};
    /** visual/sky_light_color: the lightmap's sky tint (warm at dusk and night). */
    private static final int[] SKY_LIGHT_COLOR = {0xFFFFFF, 0xFFFFFF, 0xFFD0BB, 0xFFD0BB};
    /** visual/fog_color: multiplier on the dimension's fog colour. */
    private static final int[] FOG_COLOR = {0xFFFFFF, 0xFFFFFF, 0x6E5560, 0x130F18};

    private static final int[] STAR_ANGLE_TICKS = {0, 6_000, 10_000, 16_000, 19_000};
    /** visual/star_angle in degrees. */
    private static final float[] STAR_ANGLE = {35.0F, 25.0F, 35.0F, 84.0F, 84.0F};
    private static final int[] STAR_BRIGHTNESS_TICKS = {0, 12_000, 16_000, 19_000};
    private static final float[] STAR_BRIGHTNESS = {0.0F, 0.0F, 0.18F, 0.18F};

    private AgarthaTimeline() {
    }

    public static float skyLightLevel(long ticks) {
        return sample(ticks, LIGHT_TICKS, SKY_LIGHT_LEVEL);
    }

    public static float skyLightFactor(long ticks) {
        return sample(ticks, VISUAL_LIGHT_TICKS, SKY_LIGHT_FACTOR);
    }

    /** The lightmap's sky tint as r, g, b in 0-1. */
    public static float[] skyLightColor(long ticks) {
        return sampleColor(ticks, LIGHT_TICKS, SKY_LIGHT_COLOR);
    }

    /** The fog colour multiplier as r, g, b in 0-1. */
    public static float[] fogColor(long ticks) {
        return sampleColor(ticks, LIGHT_TICKS, FOG_COLOR);
    }

    /** The star field's rotation, in radians as 26.1's sky state carries it. */
    public static float starAngle(long ticks) {
        return sample(ticks, STAR_ANGLE_TICKS, STAR_ANGLE) * (float) (Math.PI / 180.0);
    }

    public static float starBrightness(long ticks) {
        return sample(ticks, STAR_BRIGHTNESS_TICKS, STAR_BRIGHTNESS);
    }

    /**
     * Level.skyDarken as 26.1 computes it from the sky light level (15 minus the light, so
     * nights reach full darkness), with vanilla 1.21.1's rain and thunder dimming on top.
     */
    public static int skyDarken(long ticks, float rain, float thunder) {
        float weather = (1.0F - rain * 5.0F / 16.0F) * (1.0F - thunder * 5.0F / 16.0F);
        return (int) (15.0F - 15.0F * skyLightLevel(ticks) * weather);
    }

    public static float sample(long ticks, int[] keyTicks, float[] values) {
        long time = Math.floorMod(ticks, (long) PERIOD_TICKS);
        int previous = keyTicks.length - 1;
        long sampleTime = time;
        if (time < keyTicks[0]) sampleTime += PERIOD_TICKS;

        for (int next = 0; next < keyTicks.length; next++) {
            long nextTime = keyTicks[next];
            if (nextTime <= sampleTime) {
                previous = next;
                continue;
            }
            long previousTime = keyTicks[previous];
            if (previousTime > sampleTime) previousTime -= PERIOD_TICKS;
            float amount = (float) (sampleTime - previousTime) / (nextTime - previousTime);
            return lerp(values[previous], values[next], ease(amount));
        }

        long previousTime = keyTicks[previous];
        long nextTime = (long) keyTicks[0] + PERIOD_TICKS;
        float amount = (float) (sampleTime - previousTime) / (nextTime - previousTime);
        return lerp(values[previous], values[0], ease(amount));
    }

    private static float[] sampleColor(long ticks, int[] keyTicks, int[] colors) {
        float[] out = new float[3];
        float[] channel = new float[colors.length];
        for (int c = 0; c < 3; c++) {
            int shift = 16 - 8 * c;
            for (int i = 0; i < colors.length; i++) channel[i] = ((colors[i] >> shift) & 0xFF) / 255.0F;
            out[c] = sample(ticks, keyTicks, channel);
        }
        return out;
    }

    /** The timeline's cubic bezier easing (0.42, 0, 0.58, 1), solved for x by bisection. */
    public static float ease(float amount) {
        float low = 0.0F;
        float high = 1.0F;
        for (int i = 0; i < 16; i++) {
            float t = (low + high) * 0.5F;
            float x = 3.0F * 0.42F * (1.0F - t) * (1.0F - t) * t
                    + 3.0F * 0.58F * (1.0F - t) * t * t + t * t * t;
            if (x < amount) low = t;
            else high = t;
        }
        float t = (low + high) * 0.5F;
        return 3.0F * (1.0F - t) * t * t + t * t * t;
    }

    private static float lerp(float start, float end, float amount) {
        return start + (end - start) * amount;
    }
}
