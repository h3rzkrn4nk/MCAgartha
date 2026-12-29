package dev.agartha.client;

import dev.agartha.network.LeylineStatePayload;
import net.minecraft.client.Minecraft;

/**
 * Leylines are clear air: on and near a line, Agartha's biome fog and atmosphere particles
 * fade out. {@link #amount()} eases toward the server-sent strength over about a second.
 */
public final class LeylineClearing {
    /** Strength from which the air starts to clear, and from which it is fully clear. */
    private static final float START = 0.08F, FULL = 0.3F;
    private static float target, current;
    /** The last server-sent leyline strength under the player, unsmoothed. */
    private static float strength;
    private static long lastFrame = -1L;

    private LeylineClearing() {}

    public static void onPayload(LeylineStatePayload payload) {
        float s = payload.strength();
        strength = s;
        target = Math.clamp((s - START) / (FULL - START), 0.0F, 1.0F);
    }

    /** The leyline field under the player (0..1) as the server last sent it. Wayshrines stand on
     *  nodes, so this also covers their field. */
    public static float strength() {
        return Minecraft.getInstance().level == null ? 0F : strength;
    }

    /** How far the fog has lifted at the camera, 0 to 1: over a leyline or around a Heart of the Sun. */
    public static float fogLift() {
        return Math.max(amount(), HeartClearing.amount());
    }

    /** 0 away from leylines, 1 on one; eased per frame. */
    public static float amount() {
        if (Minecraft.getInstance().level == null) {
            target = current = 0.0F;
            return 0.0F;
        }
        long now = System.nanoTime();
        if (lastFrame < 0L) lastFrame = now;
        float dt = Math.min((now - lastFrame) / 1.0E9F, 0.25F);
        if (dt > 0.0F) {
            lastFrame = now;
            current += (target - current) * Math.min(1.0F, dt * 2.5F);
            if (Math.abs(target - current) < 0.002F) current = target;
        }
        return current;
    }
}
