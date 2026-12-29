package dev.agartha.client;

import com.mojang.math.Axis;
import dev.agartha.mill.MillPower;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;

/** How a mill's wheel, shafts and stone lie and turn. All that is on one axis turns the same way and stays in step. */
public final class MillTurning {
    /**
     * Counted on the client alone. The world's own clock is set anew by the server every second, a tick forward or back,
     * and the wheel would jerk each time.
     */
    private static long ticks;

    private MillTurning() {}

    /** Once each client tick; not while the game is paused or its ticks are frozen. */
    static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && !minecraft.isPaused() && minecraft.level.tickRateManager().runsNormally()) ticks++;
    }

    /** The angle of everything that turns, in degrees. */
    static float angle(float partialTick) {
        return MillPower.angle(ticks, partialTick);
    }

    /** Turns a shaft's model, which lies along X, onto its axis and by {@code angle}. */
    static Quaternionf shaft(Direction.Axis axis, float angle) {
        return lying(axis).mul(Axis.XP.rotationDegrees(angle));
    }

    /** Only the first half of {@link #shaft}: onto its axis, without turning. */
    static Quaternionf lying(Direction.Axis axis) {
        return Axis.YP.rotationDegrees(axis == Direction.Axis.Z ? -90 : 0);
    }

    /**
     * Turns the wheel's model, whose axle points east, to {@code facing} and by {@code angle}. Facing west or north, the
     * axle points the other way than the shafts on its axis lie, so it turns the other way round to go with them.
     */
    static Quaternionf wheel(Direction facing, float angle) {
        return Axis.YP.rotationDegrees(Direction.EAST.toYRot() - facing.toYRot())
                .mul(Axis.XP.rotationDegrees(facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? angle : -angle));
    }
}
