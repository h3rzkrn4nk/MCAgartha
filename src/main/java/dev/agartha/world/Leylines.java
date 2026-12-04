package dev.agartha.world;

import java.util.ArrayList;
import java.util.List;

/**
 * Agartha's leyline network: deterministic and never saved. Seed-hashed nodes sit on a
 * jittered grid and link to neighbouring nodes (about 2.5 links on average). {@link #strength}
 * falls off from the line segments and peaks at nodes; worldgen, particles and (later)
 * regen, rituals and the compass hum all read it.
 */
public final class Leylines {
    /** Grid cell size in blocks: one node per cell. */
    public static final int CELL = 4000;
    /** Half-width of a line's influence, in blocks. */
    public static final double LINE_WIDTH = 40.0;
    /** Radius of a node's stronger pool, in blocks. */
    public static final double NODE_RADIUS = 48.0;
    /** Strength on a line's centre; nodes reach 1. */
    public static final double LINE_PEAK = 0.75;

    private static volatile Leylines last;
    private final long seed;

    private Leylines(long seed) { this.seed = seed; }

    public static Leylines forSeed(long seed) {
        Leylines l = last;
        if (l == null || l.seed != seed) last = l = new Leylines(seed);
        return l;
    }

    public record Node(int cx, int cz, double x, double z) {}

    /** The node of grid cell (cx, cz). */
    public Node node(int cx, int cz) {
        return new Node(cx, cz,
                (cx + 0.2 + 0.6 * hash(cx, cz, 1)) * CELL,
                (cz + 0.2 + 0.6 * hash(cx, cz, 2)) * CELL);
    }

    /** Nodes this cell's node links to (east, south, south-east): each link is stored once. */
    public List<Node> links(int cx, int cz) {
        List<Node> out = new ArrayList<>(3);
        if (hash(cx, cz, 3) < 0.55) out.add(node(cx + 1, cz));
        if (hash(cx, cz, 4) < 0.55) out.add(node(cx, cz + 1));
        if (hash(cx, cz, 5) < 0.15) out.add(node(cx + 1, cz + 1));
        return out;
    }

    /** Leyline strength at (x, z), 0..1. */
    public double strength(double x, double z) {
        int cx = Math.floorDiv((int) Math.floor(x), CELL), cz = Math.floorDiv((int) Math.floor(z), CELL);
        double best = 0;
        for (int dx = -2; dx <= 1; dx++) {
            for (int dz = -2; dz <= 1; dz++) {
                Node a = node(cx + dx, cz + dz);
                double dn = Math.hypot(x - a.x, z - a.z);
                if (dn < NODE_RADIUS) best = Math.max(best, LINE_PEAK + (1 - LINE_PEAK) * smooth(1 - dn / NODE_RADIUS));
                for (Node b : links(a.cx, a.cz)) {
                    double d = segmentDistance(x, z, a.x, a.z, b.x, b.z);
                    if (d < LINE_WIDTH) best = Math.max(best, LINE_PEAK * smooth(1 - d / LINE_WIDTH));
                }
            }
        }
        return best;
    }

    /** The node within {@code radius} blocks of (x, z), or null. */
    public Node nodeNear(double x, double z, double radius) {
        int cx = Math.floorDiv((int) Math.floor(x), CELL), cz = Math.floorDiv((int) Math.floor(z), CELL);
        // A node sits at least 0.2 cells inside its cell on both axes.
        if (radius < CELL * 0.2) {
            Node n = node(cx, cz);
            return Math.hypot(x - n.x, z - n.z) <= radius ? n : null;
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            Node n = node(cx + dx, cz + dz);
            if (Math.hypot(x - n.x, z - n.z) <= radius) return n;
        }
        return null;
    }

    /** The closest point on any leyline (segment or node) to (x, z), searching the
     *  surrounding grid cells; null when no line runs nearby. */
    public double[] nearestPoint(double x, double z) {
        int cx = Math.floorDiv((int) Math.floor(x), CELL), cz = Math.floorDiv((int) Math.floor(z), CELL);
        double[] best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -4; dx <= 3; dx++) {
            for (int dz = -4; dz <= 3; dz++) {
                Node a = node(cx + dx, cz + dz);
                for (Node b : links(a.cx, a.cz)) {
                    double vx = b.x - a.x, vz = b.z - a.z, len = vx * vx + vz * vz;
                    double t = len == 0 ? 0 : Math.clamp(((x - a.x) * vx + (z - a.z) * vz) / len, 0.0, 1.0);
                    double px = a.x + t * vx, pz = a.z + t * vz, d = Math.hypot(x - px, z - pz);
                    if (d < bestD) { bestD = d; best = new double[] {px, pz}; }
                }
            }
        }
        return best;
    }

    /**
     * The point within {@code radius} blocks of (x, z) that lies furthest from every line:
     * {px, pz, distance to the nearest line}. A coarse grid search, then a finer one around
     * the best coarse point (accurate to a few blocks).
     */
    public double[] farthestPoint(double x, double z, double radius) {
        double[] best = farthestOnGrid(x, z, radius, 50, null);
        return farthestOnGrid(best[0], best[1], 50, 5, best);
    }

    private double[] farthestOnGrid(double x, double z, double radius, double step, double[] best) {
        int n = (int) Math.ceil(radius / step);
        for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
            double px = x + i * step, pz = z + j * step;
            double[] p = nearestPoint(px, pz);
            double d = p == null ? CELL * 4.0 : Math.hypot(px - p[0], pz - p[1]);
            if (best == null || d > best[2]) best = new double[] {px, pz, d};
        }
        return best;
    }

    /** The nearest node to (x, z), searching the surrounding grid cells. */
    public Node nearestNode(double x, double z) {
        int cx = Math.floorDiv((int) Math.floor(x), CELL), cz = Math.floorDiv((int) Math.floor(z), CELL);
        Node best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            Node n = node(cx + dx, cz + dz);
            double d = Math.hypot(x - n.x, z - n.z);
            if (d < bestD) { bestD = d; best = n; }
        }
        return best;
    }

    private static double smooth(double t) { return t * t * (3 - 2 * t); }

    private static double segmentDistance(double px, double pz, double ax, double az, double bx, double bz) {
        double vx = bx - ax, vz = bz - az, len = vx * vx + vz * vz;
        double t = len == 0 ? 0 : Math.clamp(((px - ax) * vx + (pz - az) * vz) / len, 0.0, 1.0);
        return Math.hypot(px - (ax + t * vx), pz - (az + t * vz));
    }

    private double hash(int cx, int cz, int salt) {
        long h = seed ^ 0x9E3779B97F4A7C15L;
        h ^= cx * 0xC2B2AE3D27D4EB4FL; h = Long.rotateLeft(h, 31) * 0x165667B19E3779F9L;
        h ^= cz * 0x27D4EB2F165667C5L; h = Long.rotateLeft(h, 29) * 0x85EBCA77C2B2AE63L;
        h ^= salt * 0x94D049BB133111EBL; h ^= h >>> 32; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }
}
