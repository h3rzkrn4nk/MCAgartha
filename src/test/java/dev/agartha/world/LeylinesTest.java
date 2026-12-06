package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The /agartha find|tp leyline searches agree with a brute-force search over a wide area. */
class LeylinesTest {
    private static final int WIDE = 6;

    @Test void nearestPointIsOnTheNearestLine() {
        Random random = new Random(7);
        for (int i = 0; i < 300; i++) {
            long seed = random.nextLong();
            Leylines lines = Leylines.forSeed(seed);
            double x = (random.nextDouble() - 0.5) * 200_000, z = (random.nextDouble() - 0.5) * 200_000;
            double[] p = lines.nearestPoint(x, z);
            assertTrue(lines.strength(p[0], p[1]) >= 0.7, "nearest point lies on a line");
            assertEquals(bruteLineDistance(lines, x, z), Math.hypot(x - p[0], z - p[1]), 1e-6);
        }
    }

    @Test void nearestNodeIsTheNearestNode() {
        Random random = new Random(11);
        for (int i = 0; i < 300; i++) {
            Leylines lines = Leylines.forSeed(random.nextLong());
            double x = (random.nextDouble() - 0.5) * 200_000, z = (random.nextDouble() - 0.5) * 200_000;
            Leylines.Node n = lines.nearestNode(x, z);
            int cx = Math.floorDiv((int) Math.floor(x), Leylines.CELL), cz = Math.floorDiv((int) Math.floor(z), Leylines.CELL);
            double best = Double.MAX_VALUE;
            for (int dx = -WIDE; dx <= WIDE; dx++) for (int dz = -WIDE; dz <= WIDE; dz++) {
                Leylines.Node m = lines.node(cx + dx, cz + dz);
                best = Math.min(best, Math.hypot(x - m.x(), z - m.z()));
            }
            assertEquals(best, Math.hypot(x - n.x(), z - n.z()), 1e-6);
        }
    }

    @Test void vegetationThinsWithDistanceFromLines() {
        Random random = new Random(3);
        double nearSum = 0, farSum = 0;
        int near = 0, far = 0;
        for (int i = 0; i < 4000; i++) {
            long seed = random.nextLong();
            double x = (random.nextDouble() - 0.5) * 100_000, z = (random.nextDouble() - 0.5) * 100_000;
            double keep = LeylineGrowth.keepAt(seed, x, z);
            assertTrue(keep >= 0.05 && keep <= 1.0, "keep " + keep);
            double[] p = Leylines.forSeed(seed).nearestPoint(x, z);
            double d = Math.hypot(x - p[0], z - p[1]);
            if (d < 50) { nearSum += keep; near++; }
            if (d > 1300) { farSum += keep; far++; }
        }
        assertTrue(near > 50 && far > 50, near + " near, " + far + " far");
        double nearMean = nearSum / near;
        assertTrue(nearMean > 0.4 && nearMean < 0.65, "near mean " + nearMean);
        assertTrue(farSum / far < 0.2, "far mean " + farSum / far);
    }

    @Test void farthestPointIsFarFromEveryLine() {
        Random random = new Random(5);
        for (int i = 0; i < 20; i++) {
            Leylines lines = Leylines.forSeed(random.nextLong());
            double x = (random.nextDouble() - 0.5) * 200_000, z = (random.nextDouble() - 0.5) * 200_000;
            double[] far = lines.farthestPoint(x, z, Leylines.CELL);
            assertEquals(bruteLineDistance(lines, far[0], far[1]), far[2], 1e-6);
            for (int k = 0; k < 200; k++) {
                double sx = x + (random.nextDouble() * 2 - 1) * Leylines.CELL, sz = z + (random.nextDouble() * 2 - 1) * Leylines.CELL;
                assertTrue(far[2] >= bruteLineDistance(lines, sx, sz) - 40, "a sampled point is further from the lines");
            }
        }
    }

    @Test void lacedChanceFallsWithDistanceFromLines() {
        assertEquals(LeylineGrowth.LACED_EDGE, LeylineGrowth.lacedFor(0), 1e-9);
        assertEquals(LeylineGrowth.LACED_FAR, LeylineGrowth.lacedFor(5_000), 1e-9);
        assertEquals(LeylineGrowth.LACED_FAR, LeylineGrowth.lacedFor(Double.MAX_VALUE), 1e-9);
        double last = LeylineGrowth.LACED_EDGE;
        for (int d = 0; d <= 1000; d += 10) {
            double c = LeylineGrowth.lacedFor(d);
            assertTrue(c <= last, "laced chance rises at " + d);
            last = c;
        }
    }

    private static double bruteLineDistance(Leylines lines, double x, double z) {
        int cx = Math.floorDiv((int) Math.floor(x), Leylines.CELL), cz = Math.floorDiv((int) Math.floor(z), Leylines.CELL);
        double best = Double.MAX_VALUE;
        for (int dx = -WIDE; dx <= WIDE; dx++) for (int dz = -WIDE; dz <= WIDE; dz++) {
            Leylines.Node a = lines.node(cx + dx, cz + dz);
            for (Leylines.Node b : lines.links(a.cx(), a.cz())) {
                double vx = b.x() - a.x(), vz = b.z() - a.z(), len = vx * vx + vz * vz;
                double t = len == 0 ? 0 : Math.clamp(((x - a.x()) * vx + (z - a.z()) * vz) / len, 0.0, 1.0);
                best = Math.min(best, Math.hypot(x - (a.x() + t * vx), z - (a.z() + t * vz)));
            }
        }
        return best;
    }
}
