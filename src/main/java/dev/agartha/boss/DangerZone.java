package dev.agartha.boss;

/**
 * The ground an attack is about to strike, as the server hits it and the client paints it
 * ({@code client.DangerZoneRenderer}). Angles are in radians, 0 along +x and growing toward +z.
 *
 * @param x the shape's origin (a fan's or ball's centre, a lane's start); {@code y} is the walking level
 * @param inner a fan's inner radius, or a lane's length
 * @param outer a fan's or ball's radius, or a lane's half width
 * @param yaw the middle of a fan's sector, the first edge of its rays, or a lane's direction
 * @param spread half the angle of a fan's sector (π for a whole disc); unused with rays
 * @param rays when above 0, the fan is this many equal rays with gaps as wide as themselves
 * @param grow blocks per tick a fan's edges move outward once it has struck (a rolling shockwave)
 * @param ticks the warning: the fill reaches the far edge exactly when the blow lands
 * @param hold how long the blow then stays deadly (a dive passing, a burning floor)
 */
public record DangerZone(Shape shape, Kind kind, double x, double y, double z, float inner, float outer,
        float yaw, float spread, int rays, float grow, int ticks, int hold) {
    public enum Shape { FAN, LANE, BALL }

    /** What the marking asks of a player; each has its own colour and outline. */
    public enum Kind {
        /** Leave: the blow hurts everyone standing in it. */
        DANGER,
        /** Stand here: the only shelter from a blow that hits everywhere else. */
        SAFE,
        /** Be in the air when it lands. */
        JUMP,
        /** Something is being called up here. */
        SUMMON
    }

    static final float FULL = (float) Math.PI;

    public static DangerZone disc(Kind kind, double x, double y, double z, double radius, int ticks) {
        return ring(kind, x, y, z, 0, radius, ticks);
    }

    public static DangerZone ring(Kind kind, double x, double y, double z, double inner, double outer, int ticks) {
        return new DangerZone(Shape.FAN, kind, x, y, z, (float) inner, (float) outer, 0, FULL, 0, 0, ticks, 0);
    }

    /** A slice of a ring, {@code spread} to each side of {@code yaw}. */
    public static DangerZone sector(Kind kind, double x, double y, double z, double inner, double outer, double yaw,
            double spread, int ticks) {
        return new DangerZone(Shape.FAN, kind, x, y, z, (float) inner, (float) outer, (float) yaw, (float) spread, 0, 0, ticks, 0);
    }

    public static DangerZone rays(double x, double y, double z, double inner, double outer, double yaw, int rays, int ticks) {
        return new DangerZone(Shape.FAN, Kind.DANGER, x, y, z, (float) inner, (float) outer, (float) yaw, FULL, rays, 0, ticks, 0);
    }

    /** Everything within {@code halfWidth} of a line of this length. */
    public static DangerZone lane(Kind kind, double x, double y, double z, double yaw, double length, double halfWidth, int ticks) {
        return new DangerZone(Shape.LANE, kind, x, y, z, (float) length, (float) halfWidth, (float) yaw, 0, 0, 0, ticks, 0);
    }

    public static DangerZone ball(double x, double y, double z, double radius, int ticks) {
        return new DangerZone(Shape.BALL, Kind.DANGER, x, y, z, 0, (float) radius, 0, FULL, 0, 0, ticks, 0);
    }

    public DangerZone holding(int hold) {
        return new DangerZone(shape, kind, x, y, z, inner, outer, yaw, spread, rays, grow, ticks, hold);
    }

    /** Strikes at once and then rolls outward. */
    public DangerZone rolling(double grow, int hold) {
        return new DangerZone(shape, kind, x, y, z, inner, outer, yaw, spread, rays, (float) grow, 0, hold);
    }

    /** The zone {@code age} ticks after it struck. */
    public DangerZone grown(double age) {
        if (grow == 0 || age <= 0) return this;
        float by = (float) (grow * age);
        return new DangerZone(shape, kind, x, y, z, inner + by, outer + by, yaw, spread, rays, grow, ticks, hold);
    }

    public DangerZone movedTo(double x, double z) {
        return new DangerZone(shape, kind, x, y, z, inner, outer, yaw, spread, rays, grow, ticks, hold);
    }

    /** Whether a point on the ground is in it. */
    public boolean contains(double px, double pz) { return depth(px, pz) >= 0; }

    /** How far inside the zone a point lies, in blocks to the nearest edge; negative outside. */
    public double depth(double px, double pz) {
        double dx = px - x, dz = pz - z;
        if (shape == Shape.LANE)
            return outer - ArenaBossFight.segmentDistance(px, pz, x, z, Math.cos(yaw), Math.sin(yaw), inner);
        double r = Math.hypot(dx, dz), depth = outer - r;
        if (inner > 0) depth = Math.min(depth, r - inner);
        if (rays > 0) {
            double period = Math.PI * 2 / rays, a = positive(Math.atan2(dz, dx) - yaw, period);
            depth = Math.min(depth, r * (a < period / 2 ? Math.min(a, period / 2 - a) : -Math.min(a - period / 2, period - a)));
        } else if (spread < FULL) {
            double a = positive(Math.atan2(dz, dx) - yaw + Math.PI, Math.PI * 2) - Math.PI;
            depth = Math.min(depth, r * (spread - Math.abs(a)));
        }
        return depth;
    }

    /** Where in the warning the fill reaches a point: 0 at the origin, 1 at the far edge. */
    public double front(double px, double pz) {
        double dx = px - x, dz = pz - z;
        double at = shape == Shape.LANE ? (dx * Math.cos(yaw) + dz * Math.sin(yaw)) / Math.max(.01, inner)
                : (Math.hypot(dx, dz) - inner) / Math.max(.01, outer - inner);
        return Math.clamp(at, 0, 1);
    }

    /** How far from the origin the zone can reach. */
    public double reach() { return shape == Shape.LANE ? inner + outer : outer; }

    private static double positive(double value, double period) {
        double m = value % period;
        return m < 0 ? m + period : m;
    }
}
