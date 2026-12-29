package dev.agartha.world.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

/** The High Archive's template, where the code relies on it (dev/generators/generate_high_archive.py). */
class HighArchiveTemplateTest {
    private static final Path TEMPLATE = Path.of(System.getProperty("agartha.resources", "src/main/resources"),
            "data/agartha/structure/seeker_observatory/high_archive.nbt");

    private static Map<BlockPos, String> blocks() throws IOException {
        CompoundTag root = NbtIo.readCompressed(TEMPLATE, NbtAccounter.unlimitedHeap());
        ListTag palette = root.getListOrEmpty("palette"), blocks = root.getListOrEmpty("blocks");
        Map<BlockPos, String> found = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i);
            ListTag at = block.getListOrEmpty("pos");
            found.put(new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)),
                    palette.getCompoundOrEmpty(block.getIntOr("state", 0)).getStringOr("Name", ""));
        }
        return found;
    }

    /** The original building marks what it left unfinished with fletching tables. */
    @Test void nothingIsLeftUnfinished() throws IOException {
        assertFalse(blocks().containsValue("minecraft:fletching_table"));
    }

    @Test void theLiftArrivesOnTheTerrace() throws IOException {
        var blocks = blocks();
        assertEquals("minecraft:chiseled_tuff", blocks.get(ArchiveLift.TERRACE.below()));
        assertNull(blocks.get(ArchiveLift.TERRACE));
        assertNull(blocks.get(ArchiveLift.TERRACE.above()));
        assertEquals("minecraft:lodestone", blocks.get(new BlockPos(39, 77, 33)));
        assertEquals(1, Collections.frequency(blocks.values(), "agartha:star_lens"));
    }

    /** ArchiveBookcase swaps two shelves with a pocket under the floor, which nobody may see into while it is shut. */
    @Test void theBookcaseHasItsBarrelsAndItsPocket() throws IOException {
        var blocks = blocks();
        for (BlockPos barrel : ArchiveBookcase.BARRELS) assertEquals("agartha:duskwood_barrel", blocks.get(barrel));
        for (int up = 0; up < 2; up++) {
            assertEquals("agartha:duskwood_bookshelf", blocks.get(ArchiveBookcase.SHELF.above(up)));
            BlockPos pocket = ArchiveBookcase.POCKET.above(up);
            assertNull(blocks.get(pocket));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                assertTrue(blocks.containsKey(pocket.relative(side)), pocket.relative(side).toShortString());
            }
            // Open, the way through is two blocks high.
            assertNull(blocks.get(ArchiveBookcase.SHELF.above(up).east()));
            assertNull(blocks.get(ArchiveBookcase.SHELF.above(up).west()));
        }
        assertTrue(blocks.containsKey(ArchiveBookcase.POCKET.below()));
    }

    /** The pendulum's chain, weight and lightning rod swing through the shaft without touching the stair or anything on the floor. */
    @Test void thePendulumHasRoomToSwing() throws IOException {
        var blocks = blocks();
        BlockPos link = new BlockPos(28, 113, 52);
        assertEquals("agartha:pendulum", blocks.get(link));
        assertTrue(blocks.containsKey(link.above()));
        for (int time = 0; time < 300; time++) {
            double angle = PendulumBlock.angle(time, 0);
            for (double along = 1.1; along < PendulumBlock.LINKS + 2; along += 0.1) {
                double half = along < PendulumBlock.LINKS ? 0.1 : along < PendulumBlock.LINKS + 1 ? 0.5 : 0.15;
                for (double side : new double[] {-half, half}) {
                    BlockPos at = BlockPos.containing(28.5 + Math.sin(angle) * along + Math.cos(angle) * side,
                            114 - Math.cos(angle) * along + Math.sin(angle) * side, 52.5);
                    assertNull(blocks.get(at), at.toShortString());
                }
            }
        }
    }

    /** Each spire opens on its bridge: three blocks wide and high, on a sound floor. */
    @Test void theFourSpiresAreOpen() throws IOException {
        var blocks = blocks();
        int[][] doors = {{41, 65, 14}, {41, 65, 68}, {14, 77, 41}, {68, 77, 41}};
        for (int[] door : doors) {
            BlockPos middle = new BlockPos(door[0], door[1], door[2]);
            boolean northSouth = door[0] == 41;
            for (int side = -1; side <= 1; side++) {
                BlockPos foot = northSouth ? middle.east(side) : middle.south(side);
                for (int up = 0; up < 3; up++) assertNull(blocks.get(foot.above(up)), foot.above(up).toShortString());
                assertTrue(blocks.containsKey(foot.below()), foot.toShortString());
            }
        }
    }
}
