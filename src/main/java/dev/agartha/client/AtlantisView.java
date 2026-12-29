package dev.agartha.client;

import dev.agartha.network.AtlantisViewPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * A clearer underwater view inside Atlantis: the city is meant to be read across its streets, so its
 * water fog reaches much further than the open sea's (see {@code AgarthaClient#adjustBiomeFog}).
 * The server says when the player is inside, once a second; the view stays clear for a few seconds
 * after the last word, so leaving the city (or the level) lets the fog close in again.
 */
public final class AtlantisView {
    /** Where the fog starts and where it is full, in blocks, inside the city. */
    public static final float FOG_START = 96.0F, FOG_END = 320.0F;
    private static final int HOLD_TICKS = 50;
    private static long lastHeard = Long.MIN_VALUE;
    private static Object heardIn;

    private AtlantisView() {}

    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(AtlantisViewPayload.TYPE, (payload, context) -> context.enqueueWork(AtlantisView::heard));
        HeartClearing.register(event);
        event.register(dev.agartha.network.WeatherOrderPayload.TYPE, (payload, context) -> context.enqueueWork(() ->
                dev.agartha.world.weather.RegionalWeather.force(dev.agartha.world.weather.RegionalWeather.Kind.values()[payload.kind()],
                        payload.on(), payload.until())));
    }

    private static void heard() {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        heardIn = level;
        lastHeard = level.getGameTime();
    }

    /** Whether the camera's player is in Atlantis now. */
    public static boolean inside() {
        var level = Minecraft.getInstance().level;
        return level != null && level == heardIn && level.getGameTime() - lastHeard <= HOLD_TICKS;
    }
}
