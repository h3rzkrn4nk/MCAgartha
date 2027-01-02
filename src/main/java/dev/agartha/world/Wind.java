package dev.agartha.world;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The wind over the open land, which only light things feel. It follows from the time alone, so server and clients agree. */
public final class Wind {
    private Wind() {}

    /** Blocks per tick: it veers over many minutes, comes in gusts of some seconds, and rises with rain and thunder. */
    public static Vec3 at(Level level) {
        return at(level.getGameTime(), level.getRainLevel(1), level.getThunderLevel(1));
    }

    static Vec3 at(long time, float rain, float thunder) {
        double angle = 0.6 + 1.9 * Math.sin(time * Mth.TWO_PI / 37_000) + 0.35 * Math.sin(time * Mth.TWO_PI / 2_300);
        double gust = 0.5 + 0.3 * Math.sin(time * Mth.TWO_PI / 290) + 0.2 * Math.sin(time * Mth.TWO_PI / 113);
        double speed = (0.09 + 0.09 * gust) * (1 + 0.5 * rain + 0.5 * thunder);
        return new Vec3(Math.cos(angle) * speed, 0, Math.sin(angle) * speed);
    }
}
