package dev.agartha.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WhaleDeckTest {
    private static final double D = WhaleDeck.DECK_Y;

    private static AABB player(double x, double y, double z) {
        return new AABB(x - .3, y, z - .3, x + .3, y + 1.8, z + .3);
    }

    @Test
    void framesTurnWithTheWhaleAndBack() {
        WhaleDeck.Frame frame = new WhaleDeck.Frame(100, 64, -40, 37F);
        Vec3 local = new Vec3(3.25, D, -2.5);
        Vec3 world = frame.toWorld(local);
        Vec3 back = frame.toLocal(world);
        assertEquals(0, back.distanceTo(local), 1e-9);
        // Ahead in the whale's frame is where a mob with the same yaw looks.
        Vec3 ahead = frame.direction(new Vec3(0, 0, 1), false);
        Vec3 look = Vec3.directionFromRotation(0, 37F);
        assertEquals(0, ahead.distanceTo(look), 1e-3); // vanilla looks up its sines in a table
    }

    @Test
    void theDeckHoldsAFallingPlayerUpAndStopsThemAtAWall() {
        WhaleDeck deck = new WhaleDeck();
        Vec3 fall = deck.collide(player(0.5, D + 0.2, 0.5), new Vec3(0, -0.5, 0), 0.6F, false);
        assertEquals(-0.2, fall.y, 1e-9);
        deck.put(new BlockPos(1, 0, 0), Blocks.STONE.defaultBlockState());
        deck.put(new BlockPos(1, 1, 0), Blocks.STONE.defaultBlockState());
        Vec3 walk = deck.collide(player(0.5, D, 0.5), new Vec3(0.5, 0, 0), 0.6F, true);
        assertEquals(0.2, walk.x, 1e-9);
        // Off the edge there is nothing.
        Vec3 off = deck.collide(player(WhaleDeck.MAX_X + 1, D + 0.2, 0.5), new Vec3(0, -0.5, 0), 0.6F, false);
        assertEquals(-0.5, off.y, 1e-9);
    }

    @Test
    void feetAHairInsideTheDeckAreLiftedBackOntoIt() {
        WhaleDeck deck = new WhaleDeck();
        for (double depth : new double[] {2e-5, 0.0784, 0.2}) {
            assertEquals(depth, deck.collide(player(0.5, D - depth, 0.5), new Vec3(0, -0.0784, 0), 0.6F, false).y, 1e-9);
        }
        // Deeper than that they are somewhere else, and in a block up to the knees there is no way up.
        assertEquals(-0.1, deck.collide(player(0.5, D - 0.6, 0.5), new Vec3(0, -0.1, 0), 0.6F, false).y, 1e-9);
        deck.put(new BlockPos(0, 0, 0), Blocks.STONE.defaultBlockState());
        assertEquals(-0.1, deck.collide(player(0.5, D - 0.1, 0.5), new Vec3(0, -0.1, 0), 0.6F, false).y, 1e-9);
    }

    @Test
    void aPlayerStepsUpOntoASlab() {
        WhaleDeck deck = new WhaleDeck();
        deck.put(new BlockPos(1, 0, 0), Blocks.OAK_SLAB.defaultBlockState());
        Vec3 walk = deck.collide(player(0.5, D, 0.5), new Vec3(0.4, -0.08, 0), 0.6F, true);
        assertEquals(0.4, walk.x, 1e-9);
        assertTrue(walk.y > 0.4, "climbed onto the slab: " + walk);
    }

    @Test
    void aRayFindsTheDeckAndTheBlockInFrontOfIt() {
        WhaleDeck deck = new WhaleDeck();
        WhaleDeck.Hit floor = deck.clip(new Vec3(2.5, D + 1.6, 2.5), new Vec3(2.5, D - 3, 2.5));
        assertNotNull(floor);
        assertTrue(floor.floor());
        assertEquals(Direction.UP, floor.face());
        assertEquals(new BlockPos(2, -1, 2), floor.cell());
        deck.put(new BlockPos(2, 0, 4), Blocks.STONE.defaultBlockState());
        WhaleDeck.Hit wall = deck.clip(new Vec3(2.5, D + 0.5, 0.5), new Vec3(2.5, D + 0.5, 6));
        assertNotNull(wall);
        assertEquals(new BlockPos(2, 0, 4), wall.cell());
        assertEquals(Direction.NORTH, wall.face());
    }

    @Test
    void deckKeepsTheOrientationSetByThePlot() {
        var cells = List.of(
                new WhaleDeck.Cell(BlockPos.ZERO, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP)),
                new WhaleDeck.Cell(BlockPos.ZERO.east(), Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X)),
                new WhaleDeck.Cell(BlockPos.ZERO.west(), Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)));
        var deck = WhaleDeck.of(cells);
        for (var cell : cells) assertEquals(cell.state(), deck.get(cell.pos()));
    }

    @Test
    void plotsAllowVanillaContainersAndMultiblocksButExcludeFluidsAndPlaceBoundBlocks() {
        assertTrue(WhaleDeck.buildable(Blocks.OAK_PLANKS.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.OAK_FENCE.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.CHEST.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.BARREL.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.ENDER_CHEST.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.FURNACE.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.OAK_DOOR.defaultBlockState()));
        assertTrue(WhaleDeck.buildable(Blocks.RED_BED.defaultBlockState()));
        assertFalse(WhaleDeck.buildable(Blocks.NETHER_PORTAL.defaultBlockState()));
        assertFalse(WhaleDeck.buildable(Blocks.WATER.defaultBlockState()));
        assertFalse(WhaleDeck.inBounds(new BlockPos(WhaleDeck.MAX_X, 0, 0)));
        assertFalse(WhaleDeck.inBounds(new BlockPos(0, -1, 0)));
        assertTrue(WhaleDeck.inBounds(WhaleDeck.DEFAULT_HELM));
    }

    @Test
    void aDeckSavesAndLoads() {
        WhaleDeck deck = new WhaleDeck();
        deck.put(new BlockPos(-3, 2, 5), Blocks.OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        deck.put(new BlockPos(99, 0, 0), Blocks.STONE.defaultBlockState()); // out of bounds: dropped on load
        var json = WhaleDeck.CODEC.encodeStart(JsonOps.INSTANCE, deck.cells()).getOrThrow();
        WhaleDeck loaded = WhaleDeck.of(WhaleDeck.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(1, loaded.size());
        assertEquals(Direction.EAST, loaded.get(new BlockPos(-3, 2, 5)).getValue(BlockStateProperties.HORIZONTAL_FACING));
        assertEquals(List.of(), WhaleDeck.of(List.of()).cells());
    }

    @Test
    void aboardMeansOverTheDeckAndNotFarAboveIt() {
        assertTrue(WhaleDeck.aboard(new Vec3(0, D, 0)));
        assertTrue(WhaleDeck.aboard(new Vec3(0, D + 1.2, 0)));
        assertFalse(WhaleDeck.aboard(new Vec3(0, D - 2, 0)));
        assertFalse(WhaleDeck.aboard(new Vec3(WhaleDeck.MAX_X + 2, D, 0)));
        assertFalse(WhaleDeck.aboard(new Vec3(0, D + WhaleDeck.HEIGHT + 5, 0)));
    }

    @Test
    void theFloorIsTheWholePlateAndTheFinStandsUpOutOfIt() {
        WhaleDeck deck = new WhaleDeck();
        // Out to the plate's drawn edges, which run past the build grid at the head end.
        for (Vec3 at : List.of(new Vec3(8.7, 0, 0), new Vec3(-8.7, 0, 0), new Vec3(0.5, 0, 11.0), new Vec3(4, 0, -10.2))) {
            Vec3 fall = deck.collide(player(at.x, D + 0.2, at.z), new Vec3(0, -0.5, 0), 0.6F, false);
            assertEquals(-0.2, fall.y, 1e-9, "held up at " + at);
        }
        Vec3 past = deck.collide(player(0.5, D + 0.2, 11.7), new Vec3(0, -0.5, 0), 0.6F, false);
        assertEquals(-0.5, past.y, 1e-9);
        // Walking aft into the fin stops at it.
        Vec3 aft = deck.collide(player(0, D, -4.5), new Vec3(0, 0, -1), 0.6F, true);
        assertEquals(-0.45, aft.z, 1e-9);
        assertFalse(WhaleDeck.inBounds(new BlockPos(0, 0, -8)));
        assertFalse(WhaleDeck.inBounds(new BlockPos(-1, 3, -6)));
        assertTrue(WhaleDeck.inBounds(new BlockPos(0, 5, -8)));
        assertTrue(WhaleDeck.inBounds(new BlockPos(-9, 0, -10)));
        // A ray along the deck stops at the fin.
        assertEquals(null, deck.clip(new Vec3(0.2, D + 1, -3), new Vec3(0.2, D + 1, -13)));
    }

    @Test
    void deckSnapshotsPreserveConnectedRailingsAndSubsequentChanges() {
        var at = new BlockPos(2, 0, 3);
        var fence = Blocks.OAK_FENCE.defaultBlockState();
        var cells = List.of(
                new WhaleDeck.Cell(at, fence.setValue(BlockStateProperties.EAST, true)),
                new WhaleDeck.Cell(at.east(), fence.setValue(BlockStateProperties.WEST, true)),
                new WhaleDeck.Cell(at.north(), Blocks.COBBLESTONE_WALL.defaultBlockState()
                        .setValue(BlockStateProperties.NORTH_WALL, WallSide.LOW)
                        .setValue(BlockStateProperties.UP, false)),
                new WhaleDeck.Cell(at.south(), Blocks.GLASS_PANE.defaultBlockState().setValue(BlockStateProperties.EAST, true)));
        var json = WhaleDeck.CODEC.encodeStart(JsonOps.INSTANCE, cells).getOrThrow();
        var deck = WhaleDeck.of(WhaleDeck.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(cells, deck.cells());
        deck.remove(at.east());
        deck.put(at, fence);
        assertFalse(deck.get(at).getValue(BlockStateProperties.EAST));
        assertEquals(3, deck.size());
    }

    @Test
    void legacyEmptyChestRecordCanStillBeReadForPlotMigration() {
        var json = JsonParser.parseString("""
                [{"pos":[2,0,3],"slots":[]}]
                """);
        var stores = WhaleDeck.STORES_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(List.of(new WhaleDeck.Store(new BlockPos(2, 0, 3), List.of())), stores);
    }

    @Test
    void deckInteractionsRecognizeUsableBlocks() {
        assertTrue(WhaleDeck.usable(Blocks.TRAPPED_CHEST.defaultBlockState(), Blocks.BEDROCK));
        assertTrue(WhaleDeck.usable(Blocks.CRAFTING_TABLE.defaultBlockState(), Blocks.BEDROCK));
        assertFalse(WhaleDeck.usable(Blocks.OAK_PLANKS.defaultBlockState(), Blocks.BEDROCK));
    }
}
