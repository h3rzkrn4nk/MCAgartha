package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class LessonArenasTest {
    @Test void everyLayoutConnectsEveryCellWithoutOpeningThePerimeter() {
        for (LessonArenas.Layout layout : LessonArenas.Layout.values()) {
            for (int n : new int[] {1, 2, LessonArenas.DARK_CELLS, LessonArenas.SEEKER_CELLS}) {
                for (int seed = 0; seed < 100; seed++) {
                    boolean[][][] open = LessonArenas.carve(n, RandomSource.create(seed), layout);
                    int edges = 0;
                    for (int i = 0; i < n; i++) {
                        assertFalse(open[0][n - 1][i], layout + " east perimeter");
                        assertFalse(open[1][i][n - 1], layout + " far perimeter");
                        for (int j = 0; j < n; j++) {
                            if (open[0][i][j]) edges++;
                            if (open[1][i][j]) edges++;
                        }
                    }
                    assertEquals(n * n - 1, edges, layout + " must be a tree");
                    boolean[][] seen = new boolean[n][n];
                    var queue = new ArrayDeque<int[]>();
                    queue.add(new int[] {n / 2, 0});
                    seen[n / 2][0] = true;
                    int reached = 0;
                    while (!queue.isEmpty()) {
                        int[] at = queue.remove();
                        int x = at[0], z = at[1];
                        reached++;
                        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            int nx = x + d[0], nz = z + d[1];
                            if (nx < 0 || nz < 0 || nx >= n || nz >= n || seen[nx][nz]) continue;
                            boolean connected = d[0] != 0 ? open[0][Math.min(x, nx)][z]
                                    : open[1][x][Math.min(z, nz)];
                            if (connected) {
                                seen[nx][nz] = true;
                                queue.add(new int[] {nx, nz});
                            }
                        }
                    }
                    assertEquals(n * n, reached, layout + " must reach every potential exit");
                }
            }
        }
    }

    @Test void layoutsAreDistinctAndRepeatable() {
        var patterns = new HashSet<String>();
        for (LessonArenas.Layout layout : LessonArenas.Layout.values()) {
            var first = LessonArenas.carve(15, RandomSource.create(42), layout);
            var repeated = LessonArenas.carve(15, RandomSource.create(42), layout);
            assertEquals(Arrays.deepToString(first), Arrays.deepToString(repeated));
            patterns.add(Arrays.deepToString(first));
        }
        assertEquals(LessonArenas.Layout.values().length, patterns.size());
    }

    @Test void randomSelectionUsesEveryLayoutAndVariesBetweenSeeds() {
        var selected = new HashSet<LessonArenas.Layout>();
        var patterns = new HashSet<String>();
        for (int seed = 0; seed < 100; seed++) {
            long mazeSeed = seed * 0x9E3779B97F4A7C15L;
            var random = RandomSource.create(mazeSeed);
            var layouts = LessonArenas.Layout.values();
            var layout = layouts[random.nextInt(layouts.length)];
            selected.add(layout);
            var expected = LessonArenas.carve(11, random, layout);
            var actual = LessonArenas.carve(11, RandomSource.create(mazeSeed));
            assertEquals(Arrays.deepToString(expected), Arrays.deepToString(actual));
            patterns.add(Arrays.deepToString(actual));
        }
        assertEquals(LessonArenas.Layout.values().length, selected.size());
        assertTrue(patterns.size() > 90);
    }
}
