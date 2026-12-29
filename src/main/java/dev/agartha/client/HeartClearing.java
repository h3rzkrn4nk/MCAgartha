package dev.agartha.client;

import dev.agartha.network.HeartSitePayload;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * The Heart of the Sun stands in clear air: near it no biome fog, fog bank or volcano ash closes the
 * view in. The server names a site's centre along with its chunks.
 */
public final class HeartClearing {
    /** Blocks from the centre (the site's walls stand 96 out) within which the air is fully clear, and
     *  from which the fog is whole again. */
    private static final double FULL = 160, END = 256;
    /** Share of the way to the goal covered per second. */
    private static final float EASE = 2.5F;

    private record Centre(int x, int z) {}

    private static final Set<Centre> CENTRES = new HashSet<>();
    private static ClientLevel level;
    private static float current;
    private static long lastFrame = -1L;

    private HeartClearing() {}

    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(HeartSitePayload.TYPE, (payload, context) -> context.enqueueWork(() -> {
            sync();
            if (level != null) CENTRES.add(new Centre(payload.x(), payload.z()));
        }));
    }

    /** Forgets the sites of a level the player has left. */
    private static void sync() {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == level) return;
        level = now;
        CENTRES.clear();
        current = 0;
    }

    /** How clear the air is at a point: 1 near a Heart, 0 away from any. */
    static float at(double x, double z) {
        sync();
        double nearest = Double.MAX_VALUE;
        for (Centre c : CENTRES) nearest = Math.min(nearest, Math.hypot(x - c.x(), z - c.z()));
        float t = (float) Math.clamp((END - nearest) / (END - FULL), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    /** How clear the Heart keeps the air at the camera, 0 to 1; eased, so a site that has just loaded doesn't pop. */
    static float amount() {
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        float goal = at(eye.x, eye.z);
        long now = System.nanoTime();
        float dt = lastFrame < 0L ? 0.0F : Math.min((now - lastFrame) / 1.0E9F, 0.25F);
        lastFrame = now;
        current += (goal - current) * Math.min(1.0F, dt * EASE);
        if (Math.abs(goal - current) < 0.002F) current = goal;
        return current;
    }
}
