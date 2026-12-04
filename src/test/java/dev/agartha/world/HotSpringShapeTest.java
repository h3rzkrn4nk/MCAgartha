package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class HotSpringShapeTest {
    private static final int SAMPLES = 400;

    private static HotSpringShape shape(long seed, boolean basin, int extra) {
        return HotSpringShape.create(RandomSource.create(seed), basin, extra);
    }

    @Test void everyWaterCellIsSealedByRimOrWater() {
        for (long seed = 0; seed < SAMPLES; seed++) {
            for (boolean basin : new boolean[]{false, true}) {
                HotSpringShape s = shape(seed, basin, (int) (seed % 3));
                int e = s.extent;
                for (int dz = -e; dz <= e; dz++) {
                    for (int dx = -e; dx <= e; dx++) {
                        if (!s.water(dx, dz)) continue;
                        // Never on the grid's edge, so the rim around it exists.
                        assertTrue(Math.abs(dx) < e && Math.abs(dz) < e, "seed " + seed);
                        for (int oz = -1; oz <= 1; oz++) {
                            for (int ox = -1; ox <= 1; ox++) {
                                assertTrue(s.footprint(dx + ox, dz + oz), "seed " + seed + " leaks at " + dx + "," + dz);
                            }
                        }
                    }
                }
            }
        }
    }

    @Test void waterIsOneConnectedPoolAroundTheOrigin() {
        for (long seed = 0; seed < SAMPLES; seed++) {
            HotSpringShape s = shape(seed, seed % 4 == 0, 0);
            assertTrue(s.water(0, 0));
            Set<Long> seen = new HashSet<>();
            java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
            queue.add(new int[]{0, 0});
            seen.add(0L);
            while (!queue.isEmpty()) {
                int[] c = queue.poll();
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], z = c[1] + d[1];
                    if (s.water(x, z) && seen.add(((long) x << 32) ^ (z & 0xffffffffL))) queue.add(new int[]{x, z});
                }
            }
            int total = 0;
            for (int dz = -s.extent; dz <= s.extent; dz++)
                for (int dx = -s.extent; dx <= s.extent; dx++) if (s.water(dx, dz)) total++;
            assertEquals(total, seen.size(), "seed " + seed);
        }
    }

    @Test void stayWithinOneChunkOfTheOrigin() {
        for (long seed = 0; seed < SAMPLES; seed++) {
            for (int extra = 0; extra < 3; extra++) {
                assertTrue(shape(seed, true, extra).extent <= 16, "seed " + seed);
                assertTrue(shape(seed, false, extra).extent <= 16, "seed " + seed);
            }
        }
    }

    @Test void floorTerracesFromTheShore() {
        int reachesFullDepth = 0;
        for (long seed = 0; seed < SAMPLES; seed++) {
            HotSpringShape s = shape(seed, seed % 2 == 0, 0);
            int deepest = 0;
            for (int dz = -s.extent; dz <= s.extent; dz++) {
                for (int dx = -s.extent; dx <= s.extent; dx++) {
                    if (!s.water(dx, dz)) {
                        assertEquals(0, s.depth(dx, dz));
                        continue;
                    }
                    int d = s.depth(dx, dz);
                    deepest = Math.max(deepest, d);
                    assertTrue(d >= 1 && d <= s.maxDepth);
                    boolean shore = !s.water(dx + 1, dz) || !s.water(dx - 1, dz) || !s.water(dx, dz + 1) || !s.water(dx, dz - 1);
                    if (shore) assertEquals(1, d, "seed " + seed + " shore at " + dx + "," + dz);
                    // One block at a time: never a drop of two between neighbours.
                    for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        if (s.water(dx + n[0], dz + n[1])) {
                            assertTrue(Math.abs(d - s.depth(dx + n[0], dz + n[1])) <= 1, "seed " + seed);
                        }
                    }
                }
            }
            if (deepest == s.maxDepth) reachesFullDepth++;
        }
        assertTrue(reachesFullDepth > SAMPLES * 0.6, "full depth in " + reachesFullDepth);
    }

    /** Not squares nor plain ellipses: outlines vary, are asymmetric, and fill their box loosely. */
    @Test void outlinesAreIrregular() {
        Set<String> outlines = new HashSet<>();
        int asymmetric = 0;
        double fillSum = 0;
        for (long seed = 0; seed < SAMPLES; seed++) {
            HotSpringShape s = shape(seed, false, 0);
            StringBuilder key = new StringBuilder();
            boolean symX = true, symZ = true;
            int cells = 0;
            int[] b = s.waterBounds();
            for (int dz = -s.extent; dz <= s.extent; dz++) {
                for (int dx = -s.extent; dx <= s.extent; dx++) {
                    key.append(s.water(dx, dz) ? '#' : '.');
                    if (s.water(dx, dz)) cells++;
                    if (s.water(dx, dz) != s.water(-dx, dz)) symX = false;
                    if (s.water(dx, dz) != s.water(dx, -dz)) symZ = false;
                }
            }
            outlines.add(key.toString());
            if (!symX && !symZ) asymmetric++;
            fillSum += cells / (double) ((b[2] - b[0] + 1) * (b[3] - b[1] + 1));
        }
        assertTrue(outlines.size() > SAMPLES * 0.95, "distinct outlines " + outlines.size());
        assertTrue(asymmetric > SAMPLES * 0.9, "asymmetric " + asymmetric);
        double fill = fillSum / SAMPLES;
        // A square fills its box completely and an ellipse about 0.79.
        assertTrue(fill < 0.75, "mean fill " + fill);
    }

    @Test void basinsAreLargerThanPools() {
        long pool = 0, basin = 0;
        for (long seed = 0; seed < SAMPLES; seed++) {
            pool += count(shape(seed, false, 0));
            basin += count(shape(seed, true, 0));
        }
        // Pools are large too; basins are capped by the one-chunk write reach (MAX_REACH).
        assertTrue(basin > pool * 1.4, pool + " vs " + basin);
        assertFalse(pool / SAMPLES < 9, "pools average " + pool / SAMPLES + " cells");
    }

    private static int count(HotSpringShape s) {
        int n = 0;
        for (int dz = -s.extent; dz <= s.extent; dz++)
            for (int dx = -s.extent; dx <= s.extent; dx++) if (s.water(dx, dz)) n++;
        return n;
    }
}
