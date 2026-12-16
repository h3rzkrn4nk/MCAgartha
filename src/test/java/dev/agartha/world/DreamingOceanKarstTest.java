package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.junit.jupiter.api.Test;

class DreamingOceanKarstTest {
    private static final class Ocean {
        final Map<BlockPos, BlockState> writes = new HashMap<>();
        final int floor;
        boolean dreaming = true;
        IntPredicate dreamingColumn = x -> true;
        final WorldGenLevel level;

        Ocean(int floor) {
            this.floor = floor;
            level = (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                    new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "getBlockState" -> state((BlockPos) args[0]);
                        case "getFluidState" -> state((BlockPos) args[0]).getFluidState();
                        case "setBlock" -> { writes.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]); yield true; }
                        case "getSeed" -> 813579L;
                        case "getMinY" -> -64;
                        case "getMaxY" -> 767;
                        case "getHeight" -> args[0] == Heightmap.Types.OCEAN_FLOOR
                                ? liveFloor((int) args[1], (int) args[2]) + 1 : floor + 1;
                        case "getBiome" -> biome(dreaming && dreamingColumn.test(((BlockPos) args[0]).getX())
                                ? "dreaming_ocean" : "deep_ocean");
                        case "getUncachedNoiseBiome" -> biome(dreaming && dreamingColumn.test((int) args[0] * 4 + 2)
                                ? "dreaming_ocean" : "deep_ocean");
                        case "scheduleTick" -> null;
                        case "toString" -> "test ocean";
                        default -> throw new UnsupportedOperationException(method.toString());
                    });
        }

        BlockState state(BlockPos pos) {
            return writes.getOrDefault(pos, pos.getY() <= floor ? Blocks.STONE.defaultBlockState()
                    : pos.getY() < 105 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }

        private int liveFloor(int x, int z) {
            for (int y = DreamingOceanFeature.UPPER_SHELF_Y; y >= DreamingOceanKarstFeature.MIN_Y; y--) {
                if (state(new BlockPos(x, y, z)).blocksMotion()) return y;
            }
            return floor;
        }
    }

    private static Holder<Biome> biome(String id) {
        return Holder.Reference.createStandAlone(new HolderOwner<Biome>() {},
                ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("agartha", id)));
    }

    @Test void raisedShelvesReachNearTheSurfaceWithoutFillingDeepChannelsOrCrossingTheirBiome() {
        Ocean ocean = new Ocean(48);
        assertTrue(DreamingOceanFeature.raiseUpperShelves(ocean.level, -112, 0));
        assertTrue(ocean.state(new BlockPos(-104, 100, 8)).is(Blocks.CALCITE));
        for (int y = 101; y < 105; y++) assertTrue(ocean.state(new BlockPos(-104, y, 8)).is(Blocks.WATER));
        assertTrue(ocean.writes.keySet().stream().allMatch(pos -> pos.getX() >= -112 && pos.getX() < -96
                && pos.getZ() >= 0 && pos.getZ() < 16 && pos.getY() > 48 && pos.getY() <= 100));

        Ocean channel = new Ocean(48);
        assertFalse(DreamingOceanFeature.raiseUpperShelves(channel.level, 0, 0));
        Ocean edge = new Ocean(48);
        edge.dreamingColumn = x -> x < -96;
        for (int x = -144; x <= -96; x += 16) DreamingOceanFeature.raiseUpperShelves(edge.level, x, 0);
        assertTrue(edge.writes.keySet().stream().allMatch(pos -> pos.getX() < -96));
        assertEquals(48, edge.liveFloor(-97, 8), "the shelf tapers near the boundary");
        assertTrue(edge.liveFloor(-131, 8) > 85);
        for (int x = -140; x < -96; x++) {
            assertTrue(Math.abs(edge.liveFloor(x + 1, 8) - edge.liveFloor(x, 8)) <= 3,
                    "the shelf stays gradual across chunk borders at x=" + x);
        }
    }

    @Test void chambersLeaveRockBridgesAndWriteOnlyWithinTheirChunk() {
        Ocean ocean = new Ocean(70);
        int[] floors = new int[256];
        boolean[] wet = new boolean[256];
        Arrays.fill(floors, 70);
        Arrays.fill(wet, true);
        DreamingOceanKarstFeature.carve(ocean.level, -16, 0, floors, wet, 70);
        long flooded = ocean.writes.values().stream().filter(s -> s.is(Blocks.WATER)).count();
        assertTrue(flooded > 3000 && flooded < 14000, "water-filled holes and solid bridges must both remain: " + flooded);
        assertTrue(ocean.writes.values().stream().anyMatch(s -> s.is(Blocks.CALCITE)));
        for (var pos : ocean.writes.keySet()) {
            assertTrue(pos.getX() >= -16 && pos.getX() < 0 && pos.getZ() >= 0 && pos.getZ() < 16);
            assertTrue(pos.getY() >= 8 && pos.getY() <= 70);
        }
        Ocean boundary = new Ocean(70);
        Arrays.fill(wet, false);
        DreamingOceanKarstFeature.carve(boundary.level, 0, 0, floors, wet, 70);
        assertTrue(boundary.writes.isEmpty(), "other biomes and shallow/dry columns are left alone");
    }

    @Test void karstUsesTheRaisedSeabedAndCutsCavitiesJustBelowTheUpperShelf() {
        Ocean ocean = new Ocean(40);
        int flooded = 0, mouths = 0;
        for (int minZ = -16; minZ <= 0; minZ += 16) {
            for (int minX = -128; minX <= -80; minX += 16) {
                assertTrue(DreamingOceanFeature.raiseUpperShelves(ocean.level, minX, minZ));
                var floors = new int[256];
                assertTrue(DreamingOceanKarstFeature.carveSeabed(ocean.level, minX, minZ, floors));
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    int floor = floors[x + z * 16];
                    if (floor < 96) continue;
                    if (ocean.state(new BlockPos(minX + x, floor, minZ + z)).is(Blocks.WATER)) mouths++;
                    if (ocean.liveFloor(minX + x, minZ + z) < 96) continue;
                    for (int y = 84; y < 96; y++) {
                        if (ocean.state(new BlockPos(minX + x, y, minZ + z)).is(Blocks.WATER)) flooded++;
                    }
                }
            }
        }
        assertTrue(flooded > 256, "the upper shelf should contain sizeable roofed chambers: " + flooded);
        assertTrue(mouths > 0 && mouths < 200, "a few upper chambers open through the shelf: " + mouths);
    }

    @Test void neighboringChunksAgreeOnChambersAcrossPositiveAndNegativeBoundaries() {
        for (int boundary : new int[] {-16, 0, 16, 32}) {
            var left = DreamingOceanKarstFeature.chambers(813579L, boundary - 16, 0, 70);
            var right = DreamingOceanKarstFeature.chambers(813579L, boundary, 0, 70);
            for (int y = 8; y <= 70; y++) for (int z = 0; z < 16; z++) {
                final int sy = y, sz = z;
                boolean a = left.stream().anyMatch(c -> c.distance(boundary, sy, sz) < 1);
                boolean b = right.stream().anyMatch(c -> c.distance(boundary, sy, sz) < 1);
                assertEquals(a, b, "chamber coverage must be independent of the decorating chunk");
            }
        }
        assertNotEquals(DreamingOceanKarstFeature.chambers(1, 0, 0, 70), DreamingOceanKarstFeature.chambers(2, 0, 0, 70));
    }

    @Test void downpullsAndUpdraftsUseContinuousNativeBubbleColumns() {
        for (boolean down : new boolean[] {false, true}) {
            Ocean ocean = new Ocean(50);
            assertTrue(DreamingOceanKarstFeature.placeCurrent(ocean.level, 8, 8, down));
            assertTrue(ocean.state(new BlockPos(8, 50, 8)).is(down ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SAND));
            for (int y = 51; y < 105; y++) {
                var state = ocean.state(new BlockPos(8, y, 8));
                assertTrue(state.is(Blocks.BUBBLE_COLUMN));
                assertEquals(down, state.getValue(BubbleColumnBlock.DRAG_DOWN));
            }
            assertTrue(ocean.state(new BlockPos(8, 105, 8)).isAir());
        }
        Ocean shallow = new Ocean(100);
        assertFalse(DreamingOceanKarstFeature.placeCurrent(shallow.level, 8, 8, true));
        assertTrue(shallow.writes.isEmpty());
    }

    @Test void chambersCrossTheOldLayerBoundariesAndLiningIncludesAmethystAndLight() {
        int amethyst = 0, lights = 0;
        for (int x = -128; x < 128; x++) for (int z = -128; z < 128; z++) {
            var block = DreamingOceanKarstFeature.lining(12345, x, 27, z);
            if (block == Blocks.AMETHYST_BLOCK) amethyst++;
            if (block == Blocks.SEA_LANTERN) lights++;
        }
        Ocean ocean = new Ocean(70);
        assertTrue(DreamingOceanKarstFeature.carveSeabed(ocean.level, -16, 0, new int[256]));
        for (int y : new int[] {16, 32, 48, 64}) {
            long openings = ocean.writes.entrySet().stream().filter(e -> e.getKey().getY() == y
                    && e.getValue().is(Blocks.WATER)).count();
            assertTrue(openings > 15, "open chamber cells at y=" + y + ": " + openings);
        }
        assertTrue(amethyst > 8000, "visible amethyst patches throughout the cavern lining");
        assertTrue(lights > 400 && lights < 2000, "scattered real light sources");
    }

    @Test void downpullsCanFormInsideRoofedCaverns() {
        Ocean ocean = new Ocean(70);
        for (int x = 7; x <= 9; x++) for (int z = 7; z <= 9; z++) {
            for (int y = 31; y <= 43; y++) ocean.writes.put(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
        }
        // Seal the upper seabed so the current must find the deeper flooded room.
        for (int x = 7; x <= 9; x++) for (int z = 7; z <= 9; z++) {
            ocean.writes.put(new BlockPos(x, 71, z), Blocks.STONE.defaultBlockState());
        }
        // The ocean above the roof is still valid, so explicitly remove that candidate.
        for (int x = 7; x <= 9; x++) for (int z = 7; z <= 9; z++)
            for (int y = 72; y < 105; y++) ocean.writes.put(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        assertTrue(DreamingOceanKarstFeature.placeCurrent(ocean.level, 8, 8, true));
        assertTrue(ocean.state(new BlockPos(8, 30, 8)).is(Blocks.MAGMA_BLOCK));
        assertTrue(ocean.state(new BlockPos(8, 40, 8)).getValue(BubbleColumnBlock.DRAG_DOWN));
        assertTrue(ocean.state(new BlockPos(8, 44, 8)).is(Blocks.STONE));
    }

    @Test void rareAirPocketsHaveHeadroomSealedSidesAndAnUnderwaterEntrance() {
        Ocean ocean = new Ocean(70);
        assertTrue(DreamingOceanKarstFeature.AIR_POCKET_CHANCE >= 8);
        assertTrue(DreamingOceanKarstFeature.placeAirPocket(ocean.level, 8, 8, 60));
        assertEquals(74, ocean.writes.values().stream().filter(BlockState::isAir).count());
        for (var entry : ocean.writes.entrySet()) {
            if (!entry.getValue().isAir()) continue;
            for (Direction side : new Direction[] {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                assertTrue(ocean.state(entry.getKey().relative(side)).getFluidState().isEmpty(),
                        "water must not enter the breathing space from above or the sides");
            }
        }
        assertTrue(ocean.state(new BlockPos(8, 61, 8)).isAir());
        assertTrue(ocean.state(new BlockPos(8, 62, 8)).isAir());
        assertTrue(ocean.state(new BlockPos(8, 48, 8)).is(Blocks.WATER));
        assertTrue(ocean.state(new BlockPos(8, 64, 8)).is(Blocks.CALCITE));
        Ocean edge = new Ocean(70);
        edge.dreaming = false;
        assertFalse(DreamingOceanKarstFeature.placeAirPocket(edge.level, 8, 8, 60));
        assertTrue(edge.writes.isEmpty());
    }

    @Test void cavernPocketOpensIntoFloodedRoomAndStaysSealedBelowTheSeabed() {
        Ocean ocean = new Ocean(70);
        for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) {
            for (int y = 31; y <= 38; y++) ocean.writes.put(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState());
        }
        int[] floors = new int[256];
        Arrays.fill(floors, 70);
        assertTrue(DreamingOceanKarstFeature.findCavernPocket(ocean.level, 0, 0, floors, RandomSource.create(7)));
        var dryCells = ocean.writes.entrySet().stream().filter(e -> e.getValue().is(Blocks.CAVE_AIR))
                .map(Map.Entry::getKey).toList();
        assertEquals(27, dryCells.size());
        for (var pos : dryCells) {
            assertTrue(pos.getY() >= 39 && pos.getY() <= 41);
            assertTrue(pos.getX() >= 0 && pos.getX() < 16 && pos.getZ() >= 0 && pos.getZ() < 16);
            assertTrue(ocean.state(pos.atY(38)).is(Blocks.WATER));
            assertTrue(ocean.state(pos.atY(37)).is(Blocks.WATER));
            for (Direction side : new Direction[] { Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST }) {
                assertTrue(ocean.state(pos.relative(side)).getFluidState().isEmpty());
            }
        }
        assertTrue(ocean.writes.values().stream().anyMatch(s -> s.is(Blocks.SEA_LANTERN)));
        assertFalse(DreamingOceanKarstFeature.findCavernPocket(new Ocean(70).level, 0, 0, floors, RandomSource.create(7)));
        Arrays.fill(floors, 38);
        assertFalse(DreamingOceanKarstFeature.findCavernPocket(ocean.level, 0, 0, floors, RandomSource.create(7)));
    }
}
