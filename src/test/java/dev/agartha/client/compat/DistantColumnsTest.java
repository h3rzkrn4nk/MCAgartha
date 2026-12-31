package dev.agartha.client.compat;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.client.compat.DistantColumns.Slice;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DistantColumnsTest {
    private static Slice slice(int node, int bottom, int top, int alpha, boolean model) {
        return new Slice(node, bottom, top, alpha, model);
    }

    /** The ground, a cave, 300 blocks of air and a castle of floors, glass and lamps that can't be merged. */
    private static List<Slice> castle() {
        return List.of(slice(0, 0, 60, 255, false), slice(1, 70, 140, 255, false), slice(2, 440, 446, 255, false), slice(3, 446, 447, 255, true),
                slice(4, 452, 453, 120, false), slice(5, 453, 455, 255, true), slice(6, 460, 462, 255, false), slice(7, 462, 470, 120, false),
                slice(8, 470, 472, 255, true), slice(9, 480, 484, 255, false));
    }

    @Test void theAirBelowTheCastleStaysOpen() {
        for (int target = 2; target < castle().size(); target++) {
            var slices = DistantColumns.reduce(castle(), target);
            assertEquals(target, slices.size());
            assertTrue(slices.stream().noneMatch(s -> s.bottom() < 440 && s.top() > 140), target + ": " + slices);
            assertEquals(484, slices.getLast().top(), "the roof stays where it is");
            assertEquals(0, slices.getFirst().bottom());
            assertTrue(slices.stream().anyMatch(s -> s.top() == 140), "the ground stays where it is");
        }
    }

    /** The observatory over a mountain wood: 24 blocks of air above the tallest tree, and a hall of 18 inside. */
    @Test void theAirBelowTheObservatoryStaysOpen() {
        var column = List.of(slice(0, 0, 300, 255, false), slice(1, 300, 303, 255, false), slice(2, 303, 304, 255, false), slice(3, 330, 340, 255, false),
                slice(4, 364, 380, 255, false), slice(5, 380, 381, 255, true), slice(6, 399, 401, 255, false), slice(7, 401, 402, 255, true),
                slice(8, 406, 407, 120, false), slice(9, 412, 430, 255, false));
        for (int target = 4; target < column.size(); target++) {
            var slices = DistantColumns.reduce(column, target);
            assertEquals(target, slices.size());
            assertTrue(slices.stream().noneMatch(s -> s.bottom() < 364 && s.top() > 340), target + ": " + slices);
        }
    }

    @Test void aSingleSliceShowsTheGround() {
        assertEquals(List.of(slice(1, 0, 140, 255, false)), DistantColumns.reduce(castle(), 1));
    }

    /** As much of Distant Horizons' own list as is used, with its air slices, whose alpha reads as 15. */
    static final class DistantList {
        final List<int[]> nodes = new ArrayList<>();

        DistantList(List<Slice> column) {
            for (Slice slice : column) {
                int below = nodes.isEmpty() ? slice.bottom() : nodes.getLast()[1];
                if (below < slice.bottom()) nodes.add(new int[] {below, slice.bottom(), 15, 0});
                nodes.add(new int[] {slice.bottom(), slice.top(), slice.alpha(), slice.model() ? 1 : 0});
            }
        }

        private int next(int index) {
            while (index < nodes.size() && nodes.get(index) == null) index++;
            return index < nodes.size() ? index : 65535;
        }

        public int getLowest() { return next(0); }
        public int getHigher(int index) { return next(index + 1); }
        public int getMinY(int index) { return nodes.get(index)[0]; }
        public int getMaxY(int index) { return nodes.get(index)[1]; }
        public int getAlpha(int index) { return nodes.get(index)[2]; }
        public boolean isModel(int index) { return nodes.get(index)[3] == 1; }
        public int getSizeWithoutAir() { return (int) nodes.stream().filter(n -> n != null && n[2] >= 16).count(); }
        public void setMinY(int index, int y) { nodes.get(index)[0] = y; }
        public void remove(int index) { nodes.set(index, null); }
    }

    @Test void theListOfDistantHorizonsIsThinnedOut() {
        var list = new DistantList(castle());
        assertTrue(DistantColumns.thin(list, 6), "its air counts as air");
        assertEquals(6, list.getSizeWithoutAir());
        assertTrue(list.nodes.stream().noneMatch(n -> n != null && n[2] >= 16 && n[0] < 440 && n[1] > 140));

        assertFalse(DistantColumns.thin(new DistantList(castle()), castle().size()), "nothing to do");
        assertFalse(DistantColumns.thin(new DistantList(List.of(slice(0, 0, 60, 255, false), slice(1, 64, 70, 255, false), slice(2, 70, 71, 255, true))), 2),
                "without open air it is left to Distant Horizons");
    }

    @Test void anyColumnFits() {
        Random random = new Random(5);
        for (int run = 0; run < 2000; run++) {
            List<Slice> column = new ArrayList<>();
            int y = 0, count = 1 + random.nextInt(40);
            for (int i = 0; i < count; i++) {
                if (random.nextInt(3) > 0) y += 1 + random.nextInt(random.nextInt(8) == 0 ? 200 : 10);
                int top = y + 1 + random.nextInt(9);
                column.add(slice(i, y, top, random.nextInt(4) == 0 ? 120 : 255, random.nextInt(4) == 0));
                y = top;
            }
            int target = 1 + random.nextInt(8);
            var slices = DistantColumns.reduce(column, target);
            assertEquals(Math.min(count, target), slices.size());
            for (int i = 0; i < slices.size(); i++) {
                assertTrue(slices.get(i).bottom() < slices.get(i).top());
                if (i > 0) assertTrue(slices.get(i).bottom() >= slices.get(i - 1).top() && slices.get(i).node() > slices.get(i - 1).node());
            }
        }
    }
}
