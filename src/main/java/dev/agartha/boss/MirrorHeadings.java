package dev.agartha.boss;

import net.minecraft.core.Direction;

/** Headings of a Sun Temple Mirror's bright face, shared by the fights that turn mirrors (Sunwarden, Gale). */
public final class MirrorHeadings {
    private MirrorHeadings() {}

    /** Heading of a Sun Temple Mirror's bright face, in eighths clockwise from south (yaw / 45). */
    static int heading(Direction facing, boolean diagonal) {
        return Math.floorMod(Math.round(facing.toYRot() / 45F) + (diagonal ? 1 : 0), 8);
    }

    static Direction headingFacing(int heading) {
        return Direction.fromYRot(Math.floorMod(heading - Math.floorMod(heading, 2), 8) * 45);
    }

    static boolean headingDiagonal(int heading) { return Math.floorMod(heading, 2) == 1; }

    /** Unit vector of a heading (yaw convention: south is +z, west is -x). */
    static double[] headingVector(int heading) {
        double yaw = Math.toRadians(heading * 45);
        return new double[] {-Math.sin(yaw), Math.cos(yaw)};
    }
}
