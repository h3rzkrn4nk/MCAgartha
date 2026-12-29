package dev.agartha.client.biome;

import dev.agartha.world.weather.RegionalWeather;
import dev.agartha.world.weather.RegionalWeather.Kind;
import net.minecraft.client.multiplayer.ClientLevel;

/** How {@link RegionalWeather} looks from where the camera is, eased so that biome borders never pop. */
public final class RegionalWeatherView {
    private static final float EASE = 0.02F;
    private static float ash, fog, aurora;

    private RegionalWeatherView() {
    }

    /** Once a client tick in Agartha. */
    public static void tick(ClientLevel level, String biome) {
        long time = level.getGameTime(), day = level.getOverworldClockTime();
        ash = ease(ash, RegionalWeather.strengthIn(Kind.ASH_FALL, biome, time, day));
        fog = ease(fog, RegionalWeather.strengthIn(Kind.FOG_BANK, biome, time, day));
        aurora = ease(aurora, RegionalWeather.strengthIn(Kind.AURORA, biome, time, day));
    }

    private static float ease(float now, float goal) {
        return Math.abs(goal - now) < EASE ? goal : now + Math.signum(goal - now) * EASE;
    }

    public static float ash() {
        return ash;
    }

    public static float fog() {
        return fog;
    }

    public static float aurora() {
        return aurora;
    }

    /** How far the view closes in, 0 to 1. Ash fall doesn't: volcanic country is clear but for {@code VolcanoFog}. */
    public static float haze() {
        return fog;
    }
}
