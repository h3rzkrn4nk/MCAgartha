package dev.agartha.boss;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The lesson dreams' places ({@link DreamLessons}), built in an arena slot like the trials
 * ({@link DreamArena}). Coordinates are relative to the slot origin; the sleeper arrives standing
 * at (0, 1, 0) and the way runs towards +Z.
 *
 * <ul>
 *   <li>The Hollow and the Keeper: a pitch-black, roofed labyrinth with a passage at its far end.
 *   In the Hollow Step lesson that end is walled off twice over, and only a step through the wall
 *   gets out.</li>
 *   <li>The Seeker: a larger lit, open labyrinth; Far Eye looks down on it from above.</li>
 *   <li>The Wayfarer: a floating course of jumps that need Dash and Glide, after a wide
 *   starting floor to try them out on (falling from it only puts you back).</li>
 * </ul>
 */
public final class LessonArenas {
    /** Labyrinth cells are 3 blocks apart: a 2-wide corridor and a 1-thick wall. */
    static final int PITCH = 3;
    static final int DARK_CELLS = 11, SEEKER_CELLS = 15;
    static final int DARK_HEIGHT = 3, SEEKER_HEIGHT = 4;
    /** Thickness of the dark labyrinth's shell (floor, roof and outer walls): Hollow Step passes two blocks. */
    static final int SHELL = 3;

    // The Wayfarer course, by segment.
    static final int START_HALF = 10;
    static final int A_Z0 = 20, A_Z1 = 26;
    static final int B_Y = 4, B_Z0 = 32, B_Z1 = 38;
    static final int C_Y = -4, C_Z0 = 59, C_Z1 = 66;
    static final int GOAL_Y = -8, GOAL_Z0 = 91, GOAL_Z1 = 100;
    /** Below this (relative) the sleeper has fallen: back to the start from the starting floor, else the dream fails. */
    static final int FALL_Y = -16;

    private LessonArenas() {
    }

    // ---- Labyrinth layout ----

    enum Layout { WINDING, BRANCHING, SIDEWINDER, DIRECTIONAL }

    /** A labyrinth's cells and size. Cell (i, j) has its corridor at x0 + 3i + 1..2, z0 + 3j + 1..2. */
    record Maze(int cells, int height, boolean dark) {
        int x0() {
            return -PITCH * (cells / 2) - 1;
        }

        int z0() {
            return -1;
        }

        /** The last wall line, at the far (+Z) side. */
        int zEnd() {
            return z0() + PITCH * cells;
        }

        int xEnd() {
            return x0() + PITCH * cells;
        }

        /** The exit passage runs along the far side, past a second wall row. */
        int stripZ0() {
            return zEnd() + 2;
        }

        int stripZ1() {
            return stripZ0() + 2;
        }

        int shell() {
            return dark ? SHELL : 1;
        }
    }

    static Maze maze(String stage) {
        return stage.equals(DreamLessons.SEEKER.stage()) ? new Maze(SEEKER_CELLS, SEEKER_HEIGHT, false)
                : new Maze(DARK_CELLS, DARK_HEIGHT, true);
    }

    /** Relative inclusive bounds, as {@link DreamArena#bounds}. */
    static int[] bounds(String stage) {
        if (stage.equals(DreamLessons.WAYFARER.stage())) {
            return new int[] {-START_HALF - 2, FALL_Y - 2, -START_HALF - 2, START_HALF + 2, 12, GOAL_Z1 + 2};
        }
        Maze m = maze(stage);
        int s = m.shell();
        return new int[] {m.x0() - s, -s, m.z0() - s, m.xEnd() + s, m.height() + s, m.stripZ1() + s};
    }

    /**
     * A randomly chosen perfect labyrinth (one way between any two cells). Returns
     * {@code east[i][j]}, open between (i, j) and (i + 1, j), and {@code north[i][j]}, open between
     * (i, j) and (i, j + 1).
     */
    static boolean[][][] carve(int n, RandomSource random) {
        Layout[] layouts = Layout.values();
        return carve(n, random, layouts[random.nextInt(layouts.length)]);
    }

    static boolean[][][] carve(int n, RandomSource random, Layout layout) {
        if (n < 1) throw new IllegalArgumentException("A labyrinth needs at least one cell");
        if (layout == Layout.SIDEWINDER) return sidewinder(n, random);
        if (layout == Layout.DIRECTIONAL) return directional(n, random);
        boolean[][] east = new boolean[n][n], north = new boolean[n][n], seen = new boolean[n][n];
        List<int[]> active = new ArrayList<>();
        active.add(new int[] {n / 2, 0});
        seen[n / 2][0] = true;
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!active.isEmpty()) {
            // Newest-cell carving gives long winding paths; random active cells give short branches.
            int index = layout == Layout.BRANCHING ? random.nextInt(active.size()) : active.size() - 1;
            int[] at = active.get(index);
            List<int[]> next = new ArrayList<>();
            for (int[] d : steps) {
                int i = at[0] + d[0], j = at[1] + d[1];
                if (i >= 0 && j >= 0 && i < n && j < n && !seen[i][j]) next.add(d);
            }
            if (next.isEmpty()) {
                active.remove(index);
                continue;
            }
            int[] d = next.get(random.nextInt(next.size()));
            int i = at[0] + d[0], j = at[1] + d[1];
            if (d[0] == 1) east[at[0]][at[1]] = true;
            else if (d[0] == -1) east[i][j] = true;
            else if (d[1] == 1) north[at[0]][at[1]] = true;
            else north[i][j] = true;
            seen[i][j] = true;
            active.add(new int[] {i, j});
        }
        return new boolean[][][] {east, north};
    }

    /** Horizontal runs with one forward connection per run, and a continuous far row. */
    private static boolean[][][] sidewinder(int n, RandomSource random) {
        boolean[][] east = new boolean[n][n], north = new boolean[n][n];
        for (int j = 0; j < n; j++) {
            int start = 0;
            for (int i = 0; i < n; i++) {
                if (i < n - 1 && (j == n - 1 || random.nextBoolean())) {
                    east[i][j] = true;
                } else {
                    if (j < n - 1) north[start + random.nextInt(i - start + 1)][j] = true;
                    start = i + 1;
                }
            }
        }
        return new boolean[][][] {east, north};
    }

    /** A tree biased towards either far corner, with long corridors along two outer edges. */
    private static boolean[][][] directional(int n, RandomSource random) {
        boolean[][] east = new boolean[n][n], north = new boolean[n][n];
        boolean mirror = random.nextBoolean();
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int x = mirror ? n - 1 - i : i;
                if (i < n - 1 && (j == n - 1 || random.nextBoolean())) {
                    east[mirror ? x - 1 : x][j] = true;
                } else if (j < n - 1) {
                    north[x][j] = true;
                }
            }
        }
        return new boolean[][][] {east, north};
    }

    // ---- Building ----

    static void build(ServerLevel level, BlockPos o, String stage) {
        if (stage.equals(DreamLessons.WAYFARER.stage())) {
            course(level, o);
            return;
        }
        Maze m = maze(stage);
        boolean seeker = stage.equals(DreamLessons.SEEKER.stage());
        boolean step = stage.equals(DreamLessons.HOLLOW_STEP.stage());
        boolean keeper = stage.equals(DreamLessons.KEEPER.stage());
        // The Hollow Step labyrinth is walled in glass, so each step can be seen before it is taken.
        Block wall = seeker ? Blocks.STONE_BRICKS : step ? Blocks.GLASS : Blocks.POLISHED_BLACKSTONE_BRICKS;
        Block shell = seeker ? Blocks.STONE_BRICKS : Blocks.BLACKSTONE;
        Block floor = seeker ? Blocks.SMOOTH_STONE : Blocks.BLACKSTONE;
        int s = m.shell(), h = m.height();
        int[] b = bounds(stage);
        // The shell: floor, outer walls and (in the dark) the roof.
        DreamArena.fill(level, o, b[0], -s, b[2], b[3], 0, b[5], floor);
        DreamArena.fill(level, o, b[0], 1, b[2], b[3], h, b[5], shell);
        if (m.dark()) DreamArena.fill(level, o, b[0], h + 1, b[2], b[3], h + s, b[5], shell);
        // The labyrinth's wall grid, then its corridors.
        DreamArena.fill(level, o, m.x0(), 1, m.z0(), m.xEnd(), h, m.zEnd(), wall);
        boolean[][][] open = carve(m.cells(), level.getRandom());
        for (int i = 0; i < m.cells(); i++) {
            for (int j = 0; j < m.cells(); j++) {
                int x = m.x0() + PITCH * i + 1, z = m.z0() + PITCH * j + 1;
                air(level, o, x, z, x + 1, z + 1, h);
                if (open[0][i][j]) air(level, o, x + 2, z, x + 2, z + 1, h);
                if (open[1][i][j]) air(level, o, x, z + 2, x + 1, z + 2, h);
                // The Seeker's labyrinth is lit throughout, by unseen lights over every cell.
                if (seeker) DreamArena.block(level, o, x, h, z, Blocks.LIGHT);
            }
        }
        // The far wall is two blocks thick. The exit passage lies behind it.
        DreamArena.fill(level, o, m.x0(), 1, m.zEnd() + 1, m.xEnd(), h, m.zEnd() + 1, wall);
        if (step) DreamArena.fill(level, o, m.x0(), 1, m.zEnd(), m.xEnd(), h, m.zEnd(), wall);
        air(level, o, m.x0() + 1, m.stripZ0(), m.xEnd() - 1, m.stripZ1(), h);
        Block goal = seeker ? Blocks.GOLD_BLOCK : keeper ? Blocks.SHROOMLIGHT : Blocks.SCULK;
        DreamArena.fill(level, o, m.x0() + 1, 0, m.stripZ0(), m.xEnd() - 1, 0, m.stripZ1(), goal);
        if (!step) {
            // One gap through the far wall, from a cell of the last row.
            int i = level.getRandom().nextInt(m.cells());
            int x = m.x0() + PITCH * i + 1;
            air(level, o, x, m.zEnd(), x + 1, m.zEnd() + 1, h);
        }
        // Behind the sleeper the first cell is a dead end; nothing else marks the way.
    }

    private static void air(ServerLevel level, BlockPos o, int x1, int z1, int x2, int z2, int h) {
        DreamArena.fill(level, o, x1, 1, z1, x2, h, z2, Blocks.AIR);
    }

    private static void course(ServerLevel level, BlockPos o) {
        Block floor = Blocks.SMOOTH_QUARTZ, edge = Blocks.LIGHT_BLUE_STAINED_GLASS;
        // The starting floor, wide enough to try both spells out, with a stair tower to glide from.
        DreamArena.fill(level, o, -START_HALF, 0, -START_HALF, START_HALF, 0, START_HALF, floor);
        DreamArena.fill(level, o, -START_HALF, 0, START_HALF, START_HALF, 0, START_HALF, edge);
        for (int k = 1; k <= 6; k++) DreamArena.fill(level, o, 3 + k, 1, -START_HALF + 1, 3 + k, k, -START_HALF + 3, floor);
        DreamArena.fill(level, o, 8, 1, -START_HALF + 4, START_HALF, 6, -START_HALF + 6, floor);
        // A: a flat gap too wide to jump; Dash crosses it.
        DreamArena.fill(level, o, -3, 0, A_Z0, 3, 0, A_Z1, floor);
        DreamArena.fill(level, o, -3, 0, A_Z0, 3, 0, A_Z0, edge);
        // B: a ledge four blocks up; Dash looking upwards reaches it.
        DreamArena.fill(level, o, -3, B_Y, B_Z0, 3, B_Y, B_Z1, floor);
        DreamArena.fill(level, o, -3, B_Y, B_Z0, 3, B_Y, B_Z0, edge);
        // C: twenty blocks across and eight down; Glide carries you.
        DreamArena.fill(level, o, -4, C_Y, C_Z0, 4, C_Y, C_Z1, floor);
        DreamArena.fill(level, o, -4, C_Y, C_Z0, 4, C_Y, C_Z0, edge);
        // The goal: twenty-four blocks on and four down, too far for Glide alone. Dash, then Glide.
        DreamArena.fill(level, o, -5, GOAL_Y, GOAL_Z0, 5, GOAL_Y, GOAL_Z1, Blocks.GOLD_BLOCK);
        DreamArena.fill(level, o, -5, GOAL_Y, GOAL_Z0, 5, GOAL_Y, GOAL_Z0, edge);
        DreamArena.doorway(level, o, 0, GOAL_Y + 1, GOAL_Z1 - 2);
    }

    // ---- Checks (validation) ----

    /** Where a labyrinth's exit passage begins (relative Z): reaching it passes the lesson. */
    public static int exitZ(String stage) {
        return maze(stage).stripZ0();
    }

    /** Whether a walker can get from the start to the exit passage of a built labyrinth (2-high air). */
    public static boolean reachable(ServerLevel level, BlockPos o, String stage) {
        Maze m = maze(stage);
        int[] b = bounds(stage);
        java.util.Set<Long> seen = new java.util.HashSet<>();
        Deque<int[]> open = new ArrayDeque<>();
        open.add(new int[] {0, 0});
        seen.add(BlockPos.asLong(0, 0, 0));
        while (!open.isEmpty()) {
            int[] at = open.poll();
            if (at[1] >= m.stripZ0()) return true;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = at[0] + d[0], z = at[1] + d[1];
                if (x < b[0] || x > b[3] || z < b[2] || z > b[5] || !seen.add(BlockPos.asLong(x, 0, z))) continue;
                if (level.getBlockState(o.offset(x, 1, z)).isAir() && level.getBlockState(o.offset(x, 2, z)).isAir()) {
                    open.add(new int[] {x, z});
                }
            }
        }
        return false;
    }

    /** Whether the far wall of a built labyrinth is solid and two blocks thick all along (the Hollow Step lesson). */
    public static boolean sealed(ServerLevel level, BlockPos o, String stage) {
        Maze m = maze(stage);
        for (int x = m.x0(); x <= m.xEnd(); x++) {
            for (int dz = 0; dz <= 1; dz++) {
                if (level.getBlockState(o.offset(x, 1, m.zEnd() + dz)).isAir()) return false;
            }
        }
        return true;
    }

    // ---- While it runs ----

    /** Far Eye's view in the Seeker lesson: high over the middle of the labyrinth. */
    static Vec3 seekerView(int slot) {
        if (slot < 0) return null;
        Maze m = maze(DreamLessons.SEEKER.stage());
        BlockPos o = DreamArena.origin(slot);
        return new Vec3(o.getX() + (m.x0() + m.xEnd()) / 2.0 + 0.5, o.getY() + 40,
                o.getZ() + (m.z0() + m.zEnd()) / 2.0 + 0.5);
    }

    /** "success" once the way out is reached, a failure reason, or "" while the lesson goes on. */
    static String tick(ServerPlayer p, BlockPos o, String stage) {
        double x = p.getX() - o.getX(), y = p.getY() - o.getY(), z = p.getZ() - o.getZ();
        if (stage.equals(DreamLessons.WAYFARER.stage())) {
            if (y < FALL_Y) {
                if (z < START_HALF + 1) {
                    // The starting floor is for trying things out: a fall from it costs nothing.
                    p.teleportTo(p.level(), o.getX() + .5, o.getY() + 1, o.getZ() + .5, Set.of(), 0F, 0F, true);
                    p.setDeltaMovement(Vec3.ZERO);
                    p.resetFallDistance();
                    return "";
                }
                return "fell";
            }
            return p.onGround() && z >= GOAL_Z0 && y >= GOAL_Y + .9 ? "success" : "";
        }
        Maze m = maze(stage);
        // Out of the shell can only mean a way the labyrinth did not offer; put the sleeper back.
        int[] b = bounds(stage);
        if (y < -1 || x < b[0] || x > b[3] + 1 || z < b[2] || z > b[5] + 1) {
            p.teleportTo(p.level(), o.getX() + .5, o.getY() + 1, o.getZ() + .5, Set.of(), 0F, 0F, true);
            return "";
        }
        return z >= m.stripZ0() && y >= .5 && y <= m.height() + 1 ? "success" : "";
    }

    /** What the dream tells the sleeper while it runs. */
    static String hint(String stage) {
        return switch (stage) {
            case "lesson_hollow" -> "Darkness all around. See through it, and find the way out.";
            case "lesson_hollow_step" -> "The way out lies behind the far wall. Step through it.";
            case "lesson_keeper" -> "Darkness all around. Make light, and find the way out.";
            case "lesson_wayfarer" -> "With a focus in your hotbar, left click or Quick Cast 3 casts Glide; Quick Cast 2 casts Dash. Bind the quick-cast keys in Controls if needed, then cross to the gold.";
            case "lesson_seeker" -> "Cast Far Eye to see yourself from above, and walk to the way out.";
            default -> "Follow the dream forward.";
        };
    }
}
