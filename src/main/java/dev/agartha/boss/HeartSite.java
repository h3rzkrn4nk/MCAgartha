package dev.agartha.boss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * One standing Heart of the Sun and the places in it that the Avatar fight uses. Every position here
 * mirrors {@code dev/generators/generate_sun_sites.py} (template coordinates; the site is never rotated):
 * the centre C = 95.5 lies between two block columns, the floor is the platform top P = 3 and players
 * walk at W = 4. Change both together.
 */
public record HeartSite(ServerLevel level, BlockPos origin) {
    static final double C = 95.5;
    static final int P = 3, W = 4;
    /** Inside face of the Sun Chamber's wall (r 38..40.5). */
    static final double CHAMBER_RADIUS = 38;
    /** The lens dais: orange glass up to r 4.5 at W+2, so its top is walked at W+3. */
    static final double DAIS_RADIUS = 4.5;
    /** The hanging Black Sun's centre, W+50 (a shell of radius 5.6..7). */
    static final int SUN_Y = W + 50;
    /** Mirror posts (Trial of Light): r 24 on the diagonals; stone base W..W+1, glass W+2..W+5. */
    static final int[][] MIRRORS = ring(24, 45, 90, 4);
    /** The lantern ring (Trial of Silence): r 32, a wall at W and a lantern at W+1. */
    static final int[][] LANTERNS = ring(32, 15, 30, 12);
    /** Choir niches (Trial of Song): amethyst clusters at W in the wall, r 38.5; the four by the doors are left out. */
    static final int[][] NICHES = niches();
    /** The three ending pillars in the antechamber, at z round(C+50), W+1..W+10 on a 3x3 base at W. */
    static final int PILLAR_Z = 146;
    static final int[] PILLAR_X = {89, 96, 102};
    /** The lens's middle four blocks at W+2: a victory leaves its ending's mark here. */
    static final int[][] LENS_MARK = {{95, 95}, {96, 95}, {95, 96}, {96, 96}};

    private static int[][] ring(double radius, double first, double step, int count) {
        int[][] out = new int[count][];
        for (int k = 0; k < count; k++) out[k] = local(radius, first + step * k);
        return out;
    }

    private static int[][] niches() {
        List<int[]> out = new ArrayList<>();
        for (int k = 0; k < 8; k++) {
            double a = 22.5 + 45 * k;
            if (Math.abs(Math.sin(Math.toRadians(a))) > 0.92) continue;
            out.add(local(38.5, a));
        }
        return out.toArray(int[][]::new);
    }

    /** Template column at this radius and angle, rounded as the generator rounds. */
    static int[] local(double radius, double degrees) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(C + radius * Math.cos(a)), (int) Math.round(C + radius * Math.sin(a))};
    }

    BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }
    BlockPos at(int[] column, int y) { return origin.offset(column[0], y, column[1]); }
    /** World x of a column's middle. */
    double x(int[] column) { return origin.getX() + column[0] + .5; }
    double z(int[] column) { return origin.getZ() + column[1] + .5; }
    double centreX() { return origin.getX() + C + .5; }
    double centreZ() { return origin.getZ() + C + .5; }
    /** World y of the chamber's walking level. */
    int floor() { return origin.getY() + W; }

    double radius(double x, double z) { return Math.hypot(x - centreX(), z - centreZ()); }

    /** Walking height at this radius: the stepped dais rises to W+3 over the lens. */
    static int surface(double radius) {
        return radius <= DAIS_RADIUS ? W + 3 : radius <= 6.5 ? W + 2 : radius <= 9 ? W + 1 : W;
    }

    boolean inChamber(Entity entity) {
        double y = entity.getY() - floor();
        return radius(entity.getX(), entity.getZ()) < CHAMBER_RADIUS - .3 && y >= -2 && y <= 45;
    }

    /** Inside the chamber's wall and dome (for block protection). */
    boolean inChamber(BlockPos pos) {
        double y = pos.getY() - floor();
        return radius(pos.getX() + .5, pos.getZ() + .5) <= 41 && y >= -2 && y <= 76;
    }

    boolean onDais(Entity entity) {
        return radius(entity.getX(), entity.getZ()) <= DAIS_RADIUS + .2 && entity.getY() >= floor() + 2.5;
    }

    /** Index of the ending pillar this block belongs to (0 Song, 1 Light, 2 Silence), or -1. */
    int pillar(BlockPos pos) {
        int x = pos.getX() - origin.getX(), y = pos.getY() - origin.getY(), z = pos.getZ() - origin.getZ();
        for (int i = 0; i < PILLAR_X.length; i++) {
            if (x == PILLAR_X[i] && z == PILLAR_Z && y >= W && y <= W + 10) return i;
            if (Math.abs(x - PILLAR_X[i]) <= 1 && Math.abs(z - PILLAR_Z) <= 1 && y == W) return i;
        }
        return -1;
    }

    /**
     * The open doorways of the Sun Chamber: the Sun Gate (south, once its seal is gone) and the passage to
     * the north sanctum. The fight closes them while it lasts.
     */
    List<BlockPos> doorways() {
        List<BlockPos> out = new ArrayList<>();
        for (int x = 90; x <= 101; x++) {
            for (int z = 50; z <= 141; z++) {
                double r = Math.hypot(x - C, z - C);
                if (r < 38 || r > 40.5) continue;
                int top = z > C && Math.abs(x - C) <= 2 ? W + 7 : z < C && Math.abs(x - C) <= 1.5 ? W + 4 : -1;
                for (int y = W; y <= top; y++) out.add(at(x, y, z));
            }
        }
        return out;
    }
}
