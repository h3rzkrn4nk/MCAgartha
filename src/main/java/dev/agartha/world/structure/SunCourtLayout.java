package dev.agartha.world.structure;

import dev.agartha.world.puzzle.MirrorOptics;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/** The Sun Temple mirror court's seeded layout, in template-local coordinates (no world access). */
public final class SunCourtLayout {
    public static final int CENTER_X = 39;
    public static final int BEAM = 8;
    public static final int FRONT = 48;
    public static final int MIDDLE = 52;
    public static final int REAR = 56;
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private SunCourtLayout() {}

    /** The quartz sockets (at beam height): every fourth block of the three rows, except the sundial
     *  in the middle and the front-row centre; instead two sockets flank the door's centre line, where
     *  each side's light turns north to the door. */
    public static List<BlockPos> sockets() {
        List<BlockPos> sockets = new ArrayList<>();
        for (int x = CENTER_X - 24; x <= CENTER_X + 24; x += 4) {
            for (int z = FRONT; z <= REAR; z += 4) {
                if (x == CENTER_X && (z == MIDDLE || z == FRONT)) continue;
                sockets.add(new BlockPos(x, BEAM, z));
            }
        }
        sockets.add(socket(-1, 2, FRONT));
        sockets.add(socket(1, 2, FRONT));
        return sockets;
    }

    /** Local coordinates shared with the worldgen validator. Spares are the solution sockets with no standing mirror. */
    public record Court(Map<BlockPos, Direction> mirrors, List<BlockPos> shades, Map<BlockPos, Direction> solution) {}

    public static Court court(long seed, BlockPos origin) {
        RandomSource random = RandomSource.create(seed ^ origin.asLong() * 0x9E3779B97F4A7C15L);
        Map<BlockPos, Direction> mirrors = new LinkedHashMap<>();
        Map<BlockPos, Direction> solution = new LinkedHashMap<>();
        List<BlockPos> shades = new ArrayList<>();
        for (int side : new int[]{-1, 1}) {
            Direction inward = side < 0 ? Direction.EAST : Direction.WEST;
            int entry = random.nextBoolean() ? 20 : 16;
            int exit = random.nextBoolean() ? 12 : 8;
            // Each beam turns away from the door, crosses the rear row, returns down its own lane,
            // runs in along the front row and turns north to the door beside its centre line.
            // Mirrors are diagonal panes, so they stand only at the bends: light runs straight
            // over an empty socket.
            List<BlockPos> bends = List.of(socket(side, entry, MIDDLE), socket(side, entry, REAR),
                    socket(side, exit, REAR), socket(side, exit, FRONT), socket(side, 2, FRONT));
            List<Direction> travel = List.of(inward, Direction.SOUTH, inward, Direction.NORTH, inward, Direction.NORTH);
            int entrySpare = random.nextInt(2);
            int exitSpare = 2 + random.nextInt(2);
            for (int i = 0; i < bends.size(); i++) {
                BlockPos pos = bends.get(i);
                solution.put(pos, MirrorOptics.facingFor(travel.get(i), travel.get(i + 1)));
                if (i != entrySpare && i != exitSpare) scramble(mirrors, pos, random);
            }

            // Decoys off the route.
            scramble(mirrors, socket(side, 20, FRONT), random);
            scramble(mirrors, socket(side, 16, FRONT), random);
            scramble(mirrors, socket(side, 4, MIDDLE), random);
            scramble(mirrors, socket(side, 4, REAR), random);
            // Block shortcuts: the initial beam has to take its open rear turn, and the rear row
            // has just one open return lane. The pillars between sockets stop straight-through paths.
            for (int distance : new int[]{24, 20, 16, 4}) {
                shades.add(socket(side, distance, 50));
            }
            shades.add(socket(side, exit == 8 ? 12 : 8, 50));
            shades.add(socket(side, 24, 54));
            shades.add(socket(side, entry == 16 ? 20 : 16, 54));
            shades.add(socket(side, 14, MIDDLE));
            shades.add(socket(side, 6, MIDDLE));
            shades.add(socket(side, 6, REAR));
            shades.add(socket(side, 22, REAR));
            shades.add(socket(side, 22, FRONT));
            shades.add(socket(side, 18, 50));
            shades.add(socket(side, 10, 54));
            shades.add(socket(side, 2, REAR));
        }
        return new Court(mirrors, shades, solution);
    }

    static BlockPos socket(int side, int distance, int z) {
        return new BlockPos(CENTER_X + side * distance, BEAM, z);
    }

    private static void scramble(Map<BlockPos, Direction> mirrors, BlockPos pos, RandomSource random) {
        mirrors.put(pos, FACINGS[random.nextInt(FACINGS.length)]);
    }
}
