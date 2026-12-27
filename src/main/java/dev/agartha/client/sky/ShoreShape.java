package dev.agartha.client.sky;

/**
 * The shape of the hollow globe as the sky shows it, in the vertical plane through the camera. The
 * land beyond the loaded chunks starts out nearly flat, tilts up ever more as it goes and closes
 * overhead: a sphere of {@link #RADIUS} blocks whose floor and roof are flattened a little by
 * {@link #EASE}, with no edge anywhere. dev/asset-generators/far_shore.py paints the shore on this
 * same shape, seen from {@link #EYE} blocks up; here it is seen from the camera's real height, so
 * from the air the land spreads out below and from the ground it narrows toward the horizon.
 */
final class ShoreShape {
    static final double RADIUS = 9000.0;
    /** Distance along the ground from the camera to the point overhead. */
    static final double LENGTH = Math.PI * RADIUS;
    /** 0 is a perfect sphere; 1 starts dead flat and bends most at the walls. */
    static final double EASE = 0.6;
    /** Height above the land the shore is painted from. */
    static final double EYE = 110.0;
    /** Nearest land in the painting, as distance along the ground. */
    static final double NEAREST = 95.0;
    /** Tilt of the land, in radians, by which the loaded land's own rise has faded out. */
    private static final double RISE_GONE = 2.4;

    private static final int PIECES = 4096;
    private static final double[] ACROSS = new double[PIECES + 1], UP = new double[PIECES + 1];
    static {
        double piece = LENGTH / PIECES;
        for (int i = 0; i < PIECES; i++) {
            double bend = bend((i + 0.5) * piece);
            ACROSS[i + 1] = ACROSS[i] + Math.cos(bend) * piece;
            UP[i + 1] = UP[i] + Math.sin(bend) * piece;
        }
    }

    private ShoreShape() {}

    /** How far the land has tilted up at this distance along the ground: 0 flat, pi upside down. */
    static double bend(double along) {
        double part = along / LENGTH;
        return Math.PI * part - EASE * 0.5 * Math.sin(2.0 * Math.PI * part);
    }

    static double across(double along) {
        return Math.max(0.0, at(ACROSS, along));
    }

    static double up(double along) {
        return at(UP, along);
    }

    private static double at(double[] table, double along) {
        double place = Math.clamp(along / LENGTH, 0.0, 1.0) * PIECES;
        int i = Math.min((int) place, PIECES - 1);
        return table[i] + (table[i + 1] - table[i]) * (place - i);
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
