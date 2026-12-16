package dev.agartha.world.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.world.puzzle.MirrorOptics;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** Plays the seeded Sun Temple courts offline with diagonal-mirror optics. */
class SunCourtLayoutTest {
    private static final int Y = SunCourtLayout.BEAM;
    private static final BlockPos WEST_LENS = new BlockPos(13, Y, 52);
    private static final BlockPos EAST_LENS = new BlockPos(65, Y, 52);
    private static final BlockPos GNOMON = new BlockPos(39, Y, 52);

    @Test
    void mirrorsTurnLightOnlyFromTheirBrightFace() {
        // Facing north: the bright face looks north-east.
        assertEquals(Direction.EAST, MirrorOptics.reflect(Direction.NORTH, Direction.SOUTH));
        assertEquals(Direction.NORTH, MirrorOptics.reflect(Direction.NORTH, Direction.WEST));
        assertNull(MirrorOptics.reflect(Direction.NORTH, Direction.NORTH));
        assertNull(MirrorOptics.reflect(Direction.NORTH, Direction.EAST));
        for (Direction in : Direction.Plane.HORIZONTAL) {
            for (Direction out : List.of(in.getClockWise(), in.getCounterClockWise())) {
                assertEquals(out, MirrorOptics.reflect(MirrorOptics.facingFor(in, out), in));
            }
        }
    }

    @Test
    void everyCourtNeedsItsSparesAndThenOpens() {
        for (long seed = 0; seed < 200; seed++) {
            BlockPos origin = new BlockPos((int) (seed * 977 % 20000) - 10000, 70, (int) (seed * 613 % 20000) - 10000);
            SunCourtLayout.Court court = SunCourtLayout.court(seed * 31 + 7, origin);
            Set<BlockPos> sockets = new HashSet<>(SunCourtLayout.sockets());
            for (BlockPos pos : court.solution().keySet()) assertTrue(sockets.contains(pos), "solution off a socket " + pos);
            for (BlockPos pos : court.mirrors().keySet()) assertTrue(sockets.contains(pos), "mirror off a socket " + pos);
            for (BlockPos shade : court.shades()) assertFalse(sockets.contains(shade), "shade on a socket " + shade);
            long spares = court.solution().keySet().stream().filter(p -> !court.mirrors().containsKey(p)).count();
            assertEquals(4, spares, "spares, seed " + seed);

            Map<BlockPos, Direction> solved = new HashMap<>(court.mirrors());
            solved.putAll(court.solution());
            assertTrue(hits(court, solved, WEST_LENS, Direction.EAST), "west beam misses, seed " + seed);
            assertTrue(hits(court, solved, EAST_LENS, Direction.WEST), "east beam misses, seed " + seed);

            // Turning only the standing mirrors (to any of their eight positions) never reaches the door.
            assertFalse(turnable(court, WEST_LENS, Direction.EAST), "turning alone solves the west side, seed " + seed);
            assertFalse(turnable(court, EAST_LENS, Direction.WEST), "turning alone solves the east side, seed " + seed);
        }
    }

    @Test
    void squarePanesThrowLightBackOrLetItPass() {
        // Square, facing north: the bright face looks north.
        assertEquals(Direction.NORTH, MirrorOptics.reflect(Direction.NORTH, false, Direction.SOUTH));
        assertEquals(Direction.EAST, MirrorOptics.reflect(Direction.NORTH, false, Direction.EAST));
        assertEquals(Direction.WEST, MirrorOptics.reflect(Direction.NORTH, false, Direction.WEST));
        assertNull(MirrorOptics.reflect(Direction.NORTH, false, Direction.NORTH));
    }

    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** Follow the light, trying every position of each standing mirror it meets (spares stay unset). */
    private static boolean turnable(SunCourtLayout.Court court, BlockPos lens, Direction direction) {
        return search(court, new HashSet<>(court.shades()), new HashMap<>(), new HashSet<>(), lens, direction);
    }

    private static boolean search(SunCourtLayout.Court court, Set<BlockPos> shades, Map<BlockPos, Integer> set,
            Set<Long> seen, BlockPos pos, Direction direction) {
        for (int step = 0; step < 200; step++) {
            pos = pos.relative(direction);
            if (pos.getZ() == 44 && pos.getX() >= 37 && pos.getX() <= 41) return true;
            if (pos.getX() < 13 || pos.getX() > 65 || pos.getZ() < 44 || pos.getZ() > 57) return false;
            if (shades.contains(pos) || pos.equals(GNOMON)) return false;
            if (!court.mirrors().containsKey(pos)) continue;
            if (!seen.add(pos.asLong() * 4 + direction.get2DDataValue())) return false;
            Integer fixed = set.get(pos);
            if (fixed != null) {
                direction = MirrorOptics.reflect(FACINGS[fixed / 2], fixed % 2 == 1, direction);
                if (direction == null) return false;
                continue;
            }
            for (int state = 0; state < 8; state++) {
                Direction out = MirrorOptics.reflect(FACINGS[state / 2], state % 2 == 1, direction);
                if (out == null) continue;
                set.put(pos, state);
                if (search(court, shades, set, new HashSet<>(seen), pos, out)) return true;
                set.remove(pos);
            }
            return false;
        }
        return false;
    }

    private static boolean hits(SunCourtLayout.Court court, Map<BlockPos, Direction> mirrors, BlockPos lens, Direction direction) {
        Set<BlockPos> shades = new HashSet<>(court.shades());
        BlockPos pos = lens;
        for (int step = 0; step < 200; step++) {
            pos = pos.relative(direction);
            if (pos.getZ() == 44 && pos.getX() >= 37 && pos.getX() <= 41) return true;
            if (pos.getX() < 13 || pos.getX() > 65 || pos.getZ() < 44 || pos.getZ() > 57) return false;
            if (shades.contains(pos) || pos.equals(GNOMON)) return false;
            Direction facing = mirrors.get(pos);
            if (facing != null) {
                direction = MirrorOptics.reflect(facing, true, direction);
                if (direction == null) return false;
            }
        }
        return false;
    }
}
