package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class LessonArenasTest {
    @Test void labyrinthsArePerfect() {
        for (int n : new int[] {LessonArenas.DARK_CELLS, LessonArenas.SEEKER_CELLS}) {
            for (long seed = 0; seed < 20; seed++) {
                boolean[][][] open = LessonArenas.carve(n, RandomSource.create(seed));
                int passages = 0;
                for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                    if (open[0][i][j]) passages++;
                    if (open[1][i][j]) passages++;
                }
                assertEquals(n * n - 1, passages, "a perfect labyrinth has one passage fewer than cells");
                boolean[][] seen = new boolean[n][n];
                var queue = new ArrayDeque<int[]>();
                queue.add(new int[] {n / 2, 0});
                seen[n / 2][0] = true;
                int count = 1;
                while (!queue.isEmpty()) {
                    int[] c = queue.poll();
                    int i = c[0], j = c[1];
                    int[][] next = {
                        i + 1 < n && open[0][i][j] ? new int[] {i + 1, j} : null,
                        i > 0 && open[0][i - 1][j] ? new int[] {i - 1, j} : null,
                        j + 1 < n && open[1][i][j] ? new int[] {i, j + 1} : null,
                        j > 0 && open[1][i][j - 1] ? new int[] {i, j - 1} : null};
                    for (int[] x : next) if (x != null && !seen[x[0]][x[1]]) {
                        seen[x[0]][x[1]] = true;
                        count++;
                        queue.add(x);
                    }
                }
                assertEquals(n * n, count, "every cell can be reached from the start");
            }
        }
    }

    @Test void theSleeperStartsInTheFirstCellAndTheExitIsInBounds() {
        for (DreamLessons.Lesson lesson : DreamLessons.ALL) {
            int[] b = DreamArena.bounds(lesson.stage());
            assertTrue(b[0] < 0 && b[3] > 0 && b[2] < 0 && b[1] < 0, lesson.stage() + " surrounds the start");
            if (lesson == DreamLessons.WAYFARER) {
                assertTrue(b[5] >= LessonArenas.GOAL_Z1 && b[1] < LessonArenas.FALL_Y, "the course fits its bounds");
                continue;
            }
            LessonArenas.Maze m = LessonArenas.maze(lesson.stage());
            int start = m.x0() + LessonArenas.PITCH * (m.cells() / 2) + 1;
            assertEquals(0, start, "the start cell's corridor begins at the sleeper");
            assertTrue(b[5] >= m.stripZ1(), "the exit passage is inside the bounds");
            assertEquals(DreamArena.introTicks(lesson.stage()), DreamArena.introTurnEnd(lesson.stage()));
        }
    }
}
