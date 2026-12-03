package dev.agartha.client.sky;

/** Agartha's day cycle as the sky shows it. Pure functions of the time of day, so they can be
 *  used (and tested) without the renderer. */
public final class AgarthaDayCycle {
    private AgarthaDayCycle() {
    }

    /** Agartha's night: fades in over ticks 16000-19000, holds, and fades out over 23000-24000. */
    public static float nightProgress(long timeOfDay) {
        if (timeOfDay < 16_000L) return 0.0F;
        if (timeOfDay < 19_000L) return smoothstep((timeOfDay - 16_000L) / 3_000.0F);
        if (timeOfDay < 23_000L) return 1.0F;
        return 1.0F - smoothstep((timeOfDay - 23_000L) / 1_000.0F);
    }

    public static float smoothstep(float value) {
        float t = Math.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
