package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Function;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class MillTurningTest {
    /** Where the point of a part that stands straight up goes when the part turns by {@code angle}. */
    private static Vector3f top(Function<Float, Quaternionf> part, float angle) {
        return new Vector3f(0, 1, 0).rotate(part.apply(0F).conjugate()).rotate(part.apply(angle));
    }

    @Test
    void theWheelTurnsTheSameWayAsItsShaftWhicheverWayItFaces() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (float angle : new float[] {-30, -90, -200}) {
                Vector3f shaft = top(a -> MillTurning.shaft(facing.getAxis(), a), angle);
                Vector3f wheel = top(a -> MillTurning.wheel(facing, a), angle);
                assertEquals(0, shaft.distance(wheel), 1e-4, facing + " at " + angle + ": shaft " + shaft + ", wheel " + wheel);
                assertTrue(shaft.distance(new Vector3f(0, 1, 0)) > 0.4, "it turns");
            }
        }
    }

    @Test
    void theWheelLiesAsItsBlockFaces() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Vector3f axle = new Vector3f(1, 0, 0).rotate(MillTurning.wheel(facing, -75));
            assertEquals(0, axle.distance(facing.step()), 1e-4, facing + ": " + axle);
        }
    }
}
