package dev.agartha.world;

import net.minecraft.util.RandomSource;

/**
 * The outline of a hot spring: a union of overlapping lobes, each an ellipse whose edge
 * wobbles with angle, around the origin column. The water cells are those inside the union
 * and connected to the centre; the rim is every other cell touching water (8-neighbourhood),
 * so the shell always seals the pool. Depth grows by a block per step from the shore, up
 * to the spring's greatest depth, giving a terraced floor.
 */
public final class HotSpringShape {
    /** Half the side of the square grid the shape is laid out in (origin at the middle). */
    final int extent;
    /** Farthest a lobe's outline may sit from the origin; extent stays within 16 blocks. */
    static final double MAX_REACH = 13.0;
    private final boolean[] water;
    private final boolean[] rim;
    private final int[] depth;
    public final int maxDepth;

    private HotSpringShape(int extent, boolean[] water, boolean[] rim, int[] depth, int maxDepth) {
        this.extent = extent;
        this.water = water;
        this.rim = rim;
        this.depth = depth;
        this.maxDepth = maxDepth;
    }

    private record Lobe(double x, double z, double rx, double rz, double angle, double[] wobble, double[] phase) {
        /** Below 1 inside the lobe. */
        double field(double px, double pz) {
            double dx = px - x, dz = pz - z;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            double u = dx * cos + dz * sin, v = -dx * sin + dz * cos;
            double theta = Math.atan2(v, u);
            double edge = 1.0;
            for (int k = 0; k < wobble.length; k++) edge += wobble[k] * Math.sin((k + 2) * theta + phase[k]);
            double r = Math.sqrt(u * u / (rx * rx) + v * v / (rz * rz));
            return r / edge;
        }
    }

    /**
     * A new spring. {@code basin} springs are long, deeper sinter basins; {@code extra}
     * widens every lobe (geysers sit in wider basins).
     */
    public static HotSpringShape create(RandomSource random, boolean basin, int extra) {
        return create(random, basin, extra, MAX_REACH);
    }

    /** A spring that reaches at most {@code maxReach} blocks from its origin (satellite pools stay small). */
    public static HotSpringShape create(RandomSource random, boolean basin, int extra, double maxReach) {
        int lobeCount = basin ? 3 + random.nextInt(3) : 2 + random.nextInt(3);
        double base = (basin ? 4.5 + random.nextDouble() * 2.5 : 2.5 + random.nextDouble() * 2.5) + extra;
        double heading = random.nextDouble() * Math.PI * 2;
        Lobe[] lobes = new Lobe[lobeCount];
        for (int i = 0; i < lobeCount; i++) {
            double reach = i == 0 ? 0 : base * (0.6 + random.nextDouble() * (basin ? 0.9 : 0.6));
            // Basins string their lobes along one heading; small pools scatter them.
            double direction = basin ? heading + (i % 2 == 0 ? Math.PI : 0) + (random.nextDouble() - 0.5) * 0.9
                    : random.nextDouble() * Math.PI * 2;
            double scale = i == 0 ? 1.0 : 0.55 + random.nextDouble() * 0.4;
            double rx = base * scale * (0.8 + random.nextDouble() * 0.5);
            double rz = base * scale * (0.55 + random.nextDouble() * 0.45);
            double[] wobble = new double[3], phase = new double[3];
            for (int k = 0; k < 3; k++) {
                wobble[k] = random.nextDouble() * (0.16 - 0.04 * k);
                phase[k] = random.nextDouble() * Math.PI * 2;
            }
            double along = basin && i > 1 ? reach * 1.6 : reach;
            lobes[i] = new Lobe(Math.cos(direction) * along, Math.sin(direction) * along, Math.max(rx, 1.6),
                    Math.max(rz, 1.3), random.nextDouble() * Math.PI, wobble, phase);
        }
        // Shallow warm terraces to deep blue basins.
        int maxDepth = basin ? 4 + random.nextInt(3) : 2 + random.nextInt(3);

        double far = 0;
        for (Lobe lobe : lobes) far = Math.max(far, Math.hypot(lobe.x, lobe.z) + Math.max(lobe.rx, lobe.rz) * 1.5);
        if (far > maxReach) {
            // A feature writes at most a chunk beyond its own: shrink the whole spring to fit.
            double s = maxReach / far;
            for (int i = 0; i < lobes.length; i++) {
                Lobe l = lobes[i];
                lobes[i] = new Lobe(l.x * s, l.z * s, Math.max(l.rx * s, 1.6), Math.max(l.rz * s, 1.3), l.angle, l.wobble, l.phase);
            }
            far = 0;
            for (Lobe lobe : lobes) far = Math.max(far, Math.hypot(lobe.x, lobe.z) + Math.max(lobe.rx, lobe.rz) * 1.5);
        }
        int extent = (int) Math.ceil(far) + 2;
        int side = extent * 2 + 1;
        double[] field = new double[side * side];
        boolean[] inside = new boolean[side * side];
        for (int dz = -extent; dz <= extent; dz++) {
            for (int dx = -extent; dx <= extent; dx++) {
                double f = Double.MAX_VALUE;
                for (Lobe lobe : lobes) f = Math.min(f, lobe.field(dx, dz));
                int i = (dz + extent) * side + dx + extent;
                field[i] = f;
                // The outermost ring stays dry: room for the rim.
                inside[i] = f < 1 && Math.abs(dx) < extent && Math.abs(dz) < extent;
            }
        }
        inside[extent * side + extent] = true;
        // Keep only water connected to the centre: no stray single-cell puddles.
        boolean[] water = new boolean[side * side];
        int[] queue = new int[side * side];
        int head = 0, tail = 0;
        queue[tail++] = extent * side + extent;
        water[extent * side + extent] = true;
        while (head < tail) {
            int i = queue[head++];
            int x = i % side, z = i / side;
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] s : steps) {
                int nx = x + s[0], nz = z + s[1];
                if (nx < 0 || nz < 0 || nx >= side || nz >= side) continue;
                int n = nz * side + nx;
                if (inside[n] && !water[n]) {
                    water[n] = true;
                    queue[tail++] = n;
                }
            }
        }
        boolean[] rim = new boolean[side * side];
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                int i = z * side + x;
                if (water[i]) continue;
                for (int oz = -1; oz <= 1 && !rim[i]; oz++) {
                    for (int ox = -1; ox <= 1; ox++) {
                        int nx = x + ox, nz = z + oz;
                        if (nx >= 0 && nz >= 0 && nx < side && nz < side && water[nz * side + nx]) {
                            rim[i] = true;
                            break;
                        }
                    }
                }
            }
        }
        // Depth is the distance from the shore (steps through water to a dry cell), capped:
        // edge water is one block deep and the floor terraces down towards the middle.
        int[] depth = new int[side * side];
        head = 0;
        tail = 0;
        for (int i = 0; i < side * side; i++) {
            if (!water[i]) continue;
            int x = i % side, z = i / side;
            if (!water[z * side + x - 1] || !water[z * side + x + 1] || !water[(z - 1) * side + x] || !water[(z + 1) * side + x]) {
                depth[i] = 1;
                queue[tail++] = i;
            }
        }
        while (head < tail) {
            int i = queue[head++];
            int x = i % side, z = i / side;
            for (int n : new int[]{z * side + x - 1, z * side + x + 1, (z - 1) * side + x, (z + 1) * side + x}) {
                if (water[n] && depth[n] == 0) {
                    depth[n] = depth[i] + 1;
                    queue[tail++] = n;
                }
            }
        }
        for (int i = 0; i < side * side; i++) depth[i] = Math.min(depth[i], maxDepth);
        return new HotSpringShape(extent, water, rim, depth, maxDepth);
    }

    private int index(int dx, int dz) {
        if (Math.abs(dx) > extent || Math.abs(dz) > extent) return -1;
        return (dz + extent) * (extent * 2 + 1) + dx + extent;
    }

    public boolean water(int dx, int dz) {
        int i = index(dx, dz);
        return i >= 0 && water[i];
    }

    public boolean rim(int dx, int dz) {
        int i = index(dx, dz);
        return i >= 0 && rim[i];
    }

    /** Whether the column is part of the spring at all: water or its shell. */
    public boolean footprint(int dx, int dz) {
        return water(dx, dz) || rim(dx, dz);
    }

    /** Water depth of a water column (0 elsewhere). */
    public int depth(int dx, int dz) {
        int i = index(dx, dz);
        return i >= 0 && water[i] ? depth[i] : 0;
    }

    /** The water cells' bounds, for fluid activation: {minX, minZ, maxX, maxZ} offsets. */
    public int[] waterBounds() {
        int minX = 0, minZ = 0, maxX = 0, maxZ = 0;
        for (int dz = -extent; dz <= extent; dz++) {
            for (int dx = -extent; dx <= extent; dx++) {
                if (!water(dx, dz)) continue;
                minX = Math.min(minX, dx);
                maxX = Math.max(maxX, dx);
                minZ = Math.min(minZ, dz);
                maxZ = Math.max(maxZ, dz);
            }
        }
        return new int[]{minX, minZ, maxX, maxZ};
    }
}
