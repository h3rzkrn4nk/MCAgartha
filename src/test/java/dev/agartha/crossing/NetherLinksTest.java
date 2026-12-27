package dev.agartha.crossing;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import dev.agartha.Agartha;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class NetherLinksTest {
    private static final BlockPos CORNER = new BlockPos(-20, 70, 33);

    @Test void aPortalIsKnownByAllItsCells() {
        var cells = NetherLinks.cells(new BlockUtil.FoundRectangle(CORNER, 2, 3), Direction.Axis.Z);
        assertEquals(6, cells.size());
        assertTrue(cells.contains(CORNER.offset(0, 2, 1)));
        assertFalse(cells.contains(CORNER.offset(1, 0, 0)));
    }

    @Test void onlyAgarthaAndTheOverworldAreRemembered() {
        assertTrue(NetherLinks.isOrigin(Agartha.AGARTHA_LEVEL, Level.NETHER));
        assertTrue(NetherLinks.isOrigin(Level.OVERWORLD, Level.NETHER));
        assertFalse(NetherLinks.isOrigin(Level.END, Level.NETHER));
        assertFalse(NetherLinks.isOrigin(Level.NETHER, Level.OVERWORLD));
        assertFalse(NetherLinks.isOrigin(Level.OVERWORLD, Agartha.AGARTHA_LEVEL));
    }

    @Test void compassPlacesScaleWithThePortals() {
        assertEquals(new BlockPos(100, 64, -101), NetherLinks.scaled(new BlockPos(805, 64, -805), 1 / 8.0));
        assertEquals(new BlockPos(800, 64, -808), NetherLinks.scaled(new BlockPos(100, 64, -101), 8));
    }

    @Test void linksAreKeptAndCanBeTakenOver() {
        var links = new NetherLinks(List.of());
        var cells = NetherLinks.cells(new BlockUtil.FoundRectangle(CORNER, 2, 3), Direction.Axis.X);
        links.set(cells, true);
        assertTrue(links.isDirty());
        var loaded = NetherLinks.CODEC.parse(JsonOps.INSTANCE, NetherLinks.CODEC.encodeStart(JsonOps.INSTANCE, links).getOrThrow()).getOrThrow();
        assertTrue(loaded.linked(CORNER.above(2)));
        // An Overworld portal opened on the same spot belongs to the Overworld.
        loaded.set(cells, false);
        assertFalse(loaded.linked(CORNER.above(2)));
    }
}
