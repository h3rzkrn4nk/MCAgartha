package dev.agartha.client.sky;

/**
 * The shape of the hollow as the sky shows it, in the vertical plane through the camera: a tall egg.
 * The land beyond the loaded chunks bends up into long walls and closes far overhead, an ellipse
 * {@link #TALL} times as tall as it is wide, with no edge anywhere. dev/asset-generators/far_shore.py paints the shore on this
 * same shape, seen from {@link #EYE} blocks up; here it is seen from the camera's real height, so
 * from the air the land spreads out below and from the ground it narrows toward the horizon.
 */
final class ShoreShape {
    /** Blocks; a sphere of this radius would be as far around. */
    static final double RADIUS = 16000.0;
    /** Distance along the ground from the camera to the point overhead. */
    static final double LENGTH = Math.PI * RADIUS;
    /** 1 is a sphere. The taller, the sooner the land bends up and the farther off it closes. */
    static final double TALL = 1.6;
    /** Height above the land the shore is painted from. */
    static final double EYE = 110.0;
    /** Nearest land in the painting, as distance along the ground. */
    static final double NEAREST = 95.0;
    /** Tilt of the land, in radians, by which the loaded land's own rise has faded out. */
    private static final double RISE_GONE = 2.4;

    private static final int PIECES = 4096;
    /** Distance along the ground at even steps of the ellipse's own angle. */
    private static final double[] WALKED = new double[PIECES + 1];
    /** Half the width of the hollow. */
    private static final double WIDE;
    static {
        double piece = Math.PI / PIECES;
        for (int i = 0; i < PIECES; i++) {
            double turn = (i + 0.5) * piece;
            WALKED[i + 1] = WALKED[i] + Math.hypot(Math.cos(turn), TALL * Math.sin(turn)) * piece;
        }
        WIDE = LENGTH / WALKED[PIECES];
        for (int i = 0; i <= PIECES; i++) WALKED[i] *= WIDE;
    }

    private ShoreShape() {}

    /** How far the land has tilted up at this distance along the ground: 0 flat, pi upside down. */
    static double bend(double along) {
        double turn = turn(along);
        return Math.atan2(TALL * Math.sin(turn), Math.cos(turn));
    }

    static double across(double along) {
        return Math.max(0.0, WIDE * Math.sin(turn(along)));
    }

    static double up(double along) {
        return WIDE * TALL * (1.0 - Math.cos(turn(along)));
    }

    /** The ellipse's own angle at this distance along the ground: 0 at the camera, pi overhead. */
    private static double turn(double along) {
        int i = java.util.Arrays.binarySearch(WALKED, along);
        if (i < 0) i = -i - 2;
        if (i < 0) return 0.0;
        if (i >= PIECES) return Math.PI;
        return (i + (along - WALKED[i]) / (WALKED[i + 1] - WALKED[i])) * Math.PI / PIECES;
    }

    /** Elevation in radians at which this land is painted. */
    static double painted(double along) {
        return Math.atan2(up(along) - EYE, across(along));
    }

    /**
     * Elevation in radians at which this land is drawn for a camera {@code height} above it.
     * {@code rise} is the slope the loaded land's curve reaches at its rim: the land goes on from
     * there, and higher up it no longer matters.
     */
    static double drawn(double along, double height, double rise) {
        double across = across(along), t = Math.min(1.0, bend(along) / RISE_GONE);
        return Math.atan2(up(along) - height + rise * across * (1.0 - t * t), across);
    }

    /** Distances along the ground of the mesh rows, from the point overhead down to the nearest land. */
    static double row(int row, int rows) {
        double joint = LENGTH * 0.12;
        int near = rows / 3, over = rows - near;
        if (row <= over) return LENGTH - (LENGTH - joint) * row / over;
        // Ever shorter steps toward the camera, which are about even ones in the view.
        return joint * Math.pow(NEAREST / joint, (row - over) / (double) near);
    }
}
