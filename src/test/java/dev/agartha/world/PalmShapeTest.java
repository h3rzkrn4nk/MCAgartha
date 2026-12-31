package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class PalmShapeTest {
    private interface Check { void accept(PalmShape palm, String name); }

    private static void everyPalm(Check check) {
        for (PalmShape.Kind kind : PalmShape.Kind.values()) for (int seed = 0; seed < 400; seed++) {
            boolean inland = seed % 2 == 0, big = seed % 3 == 0;
            check.accept(PalmShape.plan(kind, RandomSource.create(seed), inland, big, seed % 4 * 2), kind + " " + seed);
        }
    }

    @Test void trunksAreWhole() {
        everyPalm((palm, name) -> {
            Set<BlockPos> left = new HashSet<>(palm.trunk().keySet());
            var queue = new ArrayDeque<BlockPos>();
            assertTrue(left.remove(BlockPos.ZERO), name);
            queue.add(BlockPos.ZERO);
            while (!queue.isEmpty()) {
                BlockPos at = queue.remove();
                for (Direction side : Direction.values()) if (left.remove(at.relative(side))) queue.add(at.relative(side));
            }
            assertTrue(left.isEmpty(), name + " has loose logs " + left);
        });
    }

    /** Every leaf hangs together with the trunk, corners included, and none lies in a log or below the ground. */
    @Test void crownsHoldTogether() {
        everyPalm((palm, name) -> {
            Set<BlockPos> left = new HashSet<>(palm.crown());
            var queue = new ArrayDeque<>(palm.trunk().keySet());
            for (BlockPos log : palm.trunk().keySet()) assertFalse(left.contains(log), name);
            while (!queue.isEmpty()) {
                BlockPos at = queue.remove();
                for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                    if (left.remove(near)) queue.add(near.immutable());
                }
            }
            assertTrue(left.isEmpty(), name + " " + palm.style() + " has loose leaves " + left);
            assertTrue(palm.crown().size() >= 12, name);
            assertTrue(palm.crown().stream().allMatch(leaf -> leaf.getY() >= 0), name);
        });
    }

    @Test void palmsStayWithinReach() {
        everyPalm((palm, name) -> {
            var blocks = new HashSet<>(palm.crown());
            blocks.addAll(palm.trunk().keySet());
            for (BlockPos at : blocks) {
                assertTrue(Math.max(Math.abs(at.getX()), Math.abs(at.getZ())) <= PalmShape.REACH, name + " " + at);
            }
        });
    }

    @Test void fruitHangsUnderLeaves() {
        int[] fruit = {0};
        everyPalm((palm, name) -> {
            for (BlockPos at : palm.fruit()) {
                assertTrue(palm.crown().contains(at.above()), name);
                assertFalse(palm.crown().contains(at) || palm.trunk().containsKey(at), name);
                fruit[0]++;
            }
        });
        assertTrue(fruit[0] > 1000);
    }

    @Test void everyKindGrowsWhereItShould() {
        var inland = EnumSet.noneOf(PalmShape.Kind.class);
        var shore = EnumSet.noneOf(PalmShape.Kind.class);
        var planted = EnumSet.noneOf(PalmShape.Kind.class);
        RandomSource random = RandomSource.create(1);
        for (int i = 0; i < 3000; i++) {
            inland.add(PalmShape.Kind.pick(random, true, false));
            shore.add(PalmShape.Kind.pick(random, false, false));
            planted.add(PalmShape.Kind.pick(random, i % 2 == 0, true));
        }
        assertEquals(EnumSet.complementOf(EnumSet.of(PalmShape.Kind.SWEEPING)), inland);
        assertEquals(EnumSet.complementOf(EnumSet.of(PalmShape.Kind.ROYAL)), shore);
        assertFalse(planted.contains(PalmShape.Kind.ROYAL) || planted.contains(PalmShape.Kind.DWARF));
    }
}
