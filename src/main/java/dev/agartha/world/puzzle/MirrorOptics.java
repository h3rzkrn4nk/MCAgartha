package dev.agartha.world.puzzle;

import net.minecraft.core.Direction;

/**
 * How a Sun Temple Mirror turns light. The mirror's pane turns in eighth steps, as its model shows:
 * <ul>
 *   <li><b>Diagonal</b>: the bright face looks out between the facing and the next direction
 *       clockwise (facing north: north-east). Light reaching it turns a right angle.</li>
 *   <li><b>Square</b>: the bright face looks straight along the facing. Light reaching it head-on is
 *       thrown straight back (0&deg;); light along the pane's edge passes straight by (180&deg;).</li>
 * </ul>
 * Light reaching the back of the pane is stopped.
 */
public final class MirrorOptics {
    private MirrorOptics() {}

    /** Where a diagonal mirror facing {@code facing} sends light travelling {@code travel}, or null. */
    public static Direction reflect(Direction facing, Direction travel) {
        return reflect(facing, true, travel);
    }

    /** Where a mirror sends light travelling {@code travel}, or null if the light meets its back. */
    public static Direction reflect(Direction facing, boolean diagonal, Direction travel) {
        if (diagonal) {
            if (travel == facing.getOpposite()) return facing.getClockWise();
            if (travel == facing.getClockWise().getOpposite()) return facing;
            return null;
        }
        if (travel == facing.getOpposite()) return facing;
        if (travel.getAxis() != facing.getAxis()) return travel;
        return null;
    }

    /** The diagonal mirror facing that turns light travelling {@code in} to leave along {@code out}. */
    public static Direction facingFor(Direction in, Direction out) {
        if (in.getOpposite().getClockWise() == out) return in.getOpposite();
        if (out.getClockWise() == in.getOpposite()) return out;
        throw new IllegalArgumentException("a mirror cannot turn " + in + " into " + out);
    }
}
