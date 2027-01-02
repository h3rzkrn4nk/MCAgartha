package dev.agartha.world.structure;

import dev.agartha.world.GroundColumn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.world.puzzle.SealBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/** A buried network of rooms, passages and stairs with a stepped entrance fitted below the surface. */
public final class HollowedWarrenStructure extends Structure {
    public static final MapCodec<HollowedWarrenStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.BOOL.optionalFieldOf("rest_only", false).forGetter(s -> s.restOnly)
    ).apply(i, HollowedWarrenStructure::new));

    private static final int STEP = 32;
    private static final int REACH = STEP * 3 + 7;
    private static final int REST_REACH = STEP * 3 + 7;
    /** How far the standalone Rest's floor lies under the ground: a 12-rung ladder, with cover over its rooms. */
    private static final int REST_DEPTH = 12;
    private static final int BOTTOM_Y = 10;
    private static final int STOREY = 16;
    private static final int BIOME_Y = 30;
    private static final int ROOM_RADIUS = 7;
    private static final int ENTRANCE_COVER = 8;
    private static final int MAX_ENTRANCE_RISE = 6 * STOREY;
    private static final int SHAFT_RADIUS = 3;
    private static final int UPPER_FLOOR = 3;

    private record Cell(int x, int floor, int z) {}

    /** Use one set of horizontal offsets for all floors so stair endpoints remain aligned. */
    private record RoomGrid(BlockPos entrance, Rotation rotation, int[] xOffsets, int[] zOffsets,
            Cell mouth, int mouthY) {
        BlockPos at(Cell cell) {
            int y = cell.floor() == mouth.floor() ? mouthY : floorY(cell.floor());
            return entrance.relative(rotation.rotate(Direction.EAST), xOffsets[cell.x() + 3])
                    .relative(rotation.rotate(Direction.SOUTH), zOffsets[cell.z() + 3])
                    .atY(y);
        }
    }

    private record Link(Cell from, Cell to) {}

    private static final Cell ENTRY = new Cell(0, UPPER_FLOOR, 0);
    private static final Cell REFUGE = new Cell(0, 2, 0), THRONE = new Cell(0, 0, 0);
    private static final Cell PENITENT_HOMES = new Cell(0, 2, 1), PENITENT_MEMORIAL = new Cell(0, 2, 2);
    private static final Cell ALTAR = new Cell(2, 1, -3), BURROW = new Cell(-3, 3, 0);
    /** The standalone Rest's cells: one level (its floor index only marks it as covered ground, like the
     *  Warren's upper floors), the ladder room and three rooms at the corners of a square. The memorial
     *  is the far corner, so neither of its doors falls on its altar wall. */
    private static final Cell REST_MOUTH = new Cell(0, UPPER_FLOOR + 1, 0), REST_REFUGE = new Cell(0, UPPER_FLOOR + 1, 1),
            REST_HOMES = new Cell(1, UPPER_FLOOR + 1, 0), REST_MEMORIAL = new Cell(1, UPPER_FLOOR + 1, 1);
    private static final Cell UPPER_GUARD = new Cell(-3, 3, -2), LOWER_GUARD = new Cell(3, 0, 1);
    /** Great halls are 21 blocks across rather than 15. */
    private static final int HALL_RADIUS = 10;
    /** Rooms of the side wings, by kind. Anything not named here is an ossuary or root chamber. */
    private static final Map<Cell, String> WING_ROOMS = Map.ofEntries(
            // Break up the long runs of ossuaries along the descent.
            Map.entry(new Cell(-2, 3, -1), "refectory"), Map.entry(new Cell(-2, 2, -1), "forge"),
            Map.entry(new Cell(3, 1, -1), "crypt"), Map.entry(new Cell(1, 0, 1), "crypt"),
            // Floor 3: the library wing east of the entry.
            Map.entry(new Cell(1, 3, -1), "library"), Map.entry(new Cell(3, 3, -1), "cells"),
            Map.entry(new Cell(2, 3, -2), "device"), Map.entry(new Cell(2, 3, 0), "treasury"),
            // Floor 2: a great hall to the east, cells and archives to the west.
            Map.entry(new Cell(2, 2, 1), "great_hall"), Map.entry(new Cell(3, 2, 0), "cells"),
            Map.entry(new Cell(2, 2, 2), "library"), Map.entry(new Cell(1, 2, 2), "treasury"),
            Map.entry(new Cell(-3, 2, 0), "device"), Map.entry(new Cell(-2, 2, 1), "cells"),
            Map.entry(new Cell(-2, 2, 2), "library"),
            // Floor 1: the western great hall and its ring.
            Map.entry(new Cell(-1, 1, -3), "library"), Map.entry(new Cell(-2, 1, -2), "great_hall"),
            Map.entry(new Cell(-3, 1, -2), "cells"), Map.entry(new Cell(-3, 1, 0), "device"),
            Map.entry(new Cell(2, 1, 0), "treasury"),
            // Floor 0: the vaults beside the throne.
            Map.entry(new Cell(-2, 0, 1), "cells"), Map.entry(new Cell(-2, 0, 2), "device"),
            Map.entry(new Cell(-1, 0, 3), "treasury"), Map.entry(new Cell(-2, 0, 0), "library"));
    /** Ladders between stacked rooms, lower room first: shortcuts that bypass the stairs. */
    private static final List<Link> LADDERS = List.of(
            new Link(new Cell(1, 2, -2), new Cell(1, 3, -2)),
            new Link(new Cell(-1, 2, -1), new Cell(-1, 3, -1)),
            new Link(new Cell(-2, 1, 0), new Cell(-2, 2, 0)),
            new Link(new Cell(-2, 0, -1), new Cell(-2, 1, -1)));

    /** Only the Penitent's Rest: the stepped entrance, one antechamber and the Rest's three rooms, no dungeon. */
    private final boolean restOnly;

    public HollowedWarrenStructure(StructureSettings settings, boolean restOnly) {
        super(settings);
        this.restOnly = restOnly;
    }

    /** The standalone refuge and the three connected Penitent rooms within a full Warren. */
    public static boolean isInPenitentsRest(ServerLevel level, BlockPos pos) {
        var structures = level.structureManager();
        for (var start : structures.startsForStructure(new ChunkPos(pos), HollowedWarrenStructure.class::isInstance)) {
            if (!start.getBoundingBox().isInside(pos)) continue;
            if (((HollowedWarrenStructure) start.getStructure()).restOnly) {
                if (structures.structureHasPieceAt(pos, start)) return true;
                continue;
            }
            // These rooms are in a straight line. The box also covers the passages between them.
            var rooms = start.getPieces().stream()
                    .filter(piece -> piece instanceof WarrenModulePiece room && switch (room.module()) {
                        case "penitents_rest", "penitent_homes", "penitent_memorial", "refuge_passage", "refuge" -> true;
                        default -> false;
                    })
                    .map(StructurePiece::getBoundingBox)
                    .toList();
            if (BoundingBox.encapsulatingBoxes(rooms).filter(box -> box.isInside(pos)).isPresent()) return true;
        }
        return false;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        BlockPos biomePos = new BlockPos(x, BIOME_Y, z);
        // The Rest stands under surface biomes (Ominous Woods, the swamps), so it reads the biome at the ground.
        int biomeY = restOnly ? height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG) - 1 : BIOME_Y;
        if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(biomeY), QuartPos.fromBlock(z), context.randomState().sampler()))) {
            return Optional.empty();
        }
        // Screen the footprint for shallow land, then the upper modules for roof cover.
        int reach = restOnly ? REST_REACH : REACH;
        for (int dx : new int[]{-reach, 0, reach}) {
            for (int dz : new int[]{-reach, 0, reach}) {
                if (height(context, x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG) < 74) return Optional.empty();
            }
        }
        int ground = shaftGround(context, x, z, 3);
        if (ground == Integer.MIN_VALUE) return Optional.empty();
        Rotation rotation = Rotation.getRandom(context.random());
        // Local (25, 4) replaces the rear right pillar, clear of the nave and the stacked rooms.
        BlockPos exit = biomePos.offset(new BlockPos(11, 0, -10).rotate(rotation));
        int returnX = exit.getX(), returnZ = exit.getZ();
        int returnGround = restOnly ? ground : shaftGround(context, returnX, returnZ, 5);
        if (returnGround == Integer.MIN_VALUE) return Optional.empty();
        Cell mouth;
        int mouthY;
        if (restOnly) {
            // The Rest lies on one level just under the ladder room.
            mouth = REST_MOUTH;
            mouthY = ground - REST_DEPTH;
            if (mouthY < BOTTOM_Y) return Optional.empty();
        } else {
            int rise = ground - ENTRANCE_COVER - floorY(UPPER_FLOOR);
            if (rise < STOREY + STOREY / 2 || rise > MAX_ENTRANCE_RISE) return Optional.empty();
            int roundedRise = rise / (STOREY / 2) * (STOREY / 2);
            mouth = new Cell(0, UPPER_FLOOR + Math.ceilDiv(roundedRise, STOREY), 0);
            mouthY = floorY(UPPER_FLOOR) + roundedRise;
        }
        List<Link> links = restOnly ? planRest() : plan(context.random(), mouth);
        long decorationSeed = context.random().nextLong();
        RoomGrid grid = roomGrid(biomePos, rotation, links, RandomSource.create(decorationSeed), mouth, mouthY);
        if (!hasUpperCover(context, links, grid)) return Optional.empty();

        // Leave two blocks of clearance beneath the shaft wall at the landing.
        int shaftBase = mouthY + 3;
        return Optional.of(new GenerationStub(biomePos, builder -> {
            assemble(context, builder, links, grid, RandomSource.create(decorationSeed), restOnly);
            builder.addPiece(new Shaft(new BoundingBox(x - SHAFT_RADIUS, shaftBase, z - SHAFT_RADIUS,
                    x + SHAFT_RADIUS, ground + 4, z + SHAFT_RADIUS), false, Rotation.NONE));
            if (!restOnly) {
                Rotation shaftRotation = rotation.getRotated(Rotation.CLOCKWISE_180);
                BlockPos base = exit.atY(floorY(0) + 1);
                BoundingBox bounds = BoundingBox.fromCorners(
                        base.offset(new BlockPos(-SHAFT_RADIUS, 0, -SHAFT_RADIUS - Shaft.APPROACH).rotate(shaftRotation)),
                        base.offset(new BlockPos(SHAFT_RADIUS, 0, SHAFT_RADIUS).rotate(shaftRotation)).atY(returnGround + 4));
                builder.addPiece(new Shaft(bounds, true, shaftRotation));
            }
        }));
    }

    private static int shaftGround(GenerationContext context, int x, int z, int maxSlope) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -SHAFT_RADIUS; dx <= SHAFT_RADIUS; dx++) {
            for (int dz = -SHAFT_RADIUS; dz <= SHAFT_RADIUS; dz++) {
                long column = GroundColumn.heights(context.chunkGenerator(), x + dx, z + dz,
                        context.heightAccessor(), context.randomState());
                int surface = GroundColumn.surface(column);
                if (surface != GroundColumn.floor(column)) {
                    return Integer.MIN_VALUE;
                }
                low = Math.min(low, surface);
                high = Math.max(high, surface);
            }
        }
        return high - low <= maxSlope && high + 4 <= (context.heightAccessor().getMaxBuildHeight() - 1) ? high - 1 : Integer.MIN_VALUE;
    }

    private static int floorY(int floor) {
        return BOTTOM_Y + floor * STOREY;
    }

    private static RoomGrid roomGrid(BlockPos entrance, Rotation rotation, List<Link> links, RandomSource random,
            Cell mouth, int mouthY) {
        int minimum = mouth.equals(REST_MOUTH) ? 22 : 20;
        int[] xGaps = roomGaps(random, minimum), zGaps = roomGaps(random, minimum);
        for (Link link : links) {
            Cell a = link.from(), b = link.to();
            boolean alongX = a.x() != b.x();
            int[] gaps = alongX ? xGaps : zGaps;
            int edge = 3 + (alongX ? Math.min(a.x(), b.x()) : Math.min(a.z(), b.z()));
            if (a.floor() != b.floor()) gaps[edge] = STEP;
            else if (a.equals(THRONE) || b.equals(THRONE)) gaps[edge] = Math.max(gaps[edge], 26);
        }
        // The Rest's sides are all one length.
        if (mouth.equals(REST_MOUTH)) zGaps[3] = xGaps[3];
        return new RoomGrid(entrance, rotation, roomOffsets(xGaps), roomOffsets(zGaps), mouth, mouthY);
    }

    private static int[] roomGaps(RandomSource random, int minimum) {
        int[] gaps = new int[6];
        int phase = random.nextInt(4);
        for (int i = 0; i < gaps.length; i++) gaps[i] = minimum + 2 * ((phase + i) % 4);
        return gaps;
    }

    private static int[] roomOffsets(int[] gaps) {
        int[] offsets = new int[gaps.length + 1];
        for (int i = 2; i >= 0; i--) offsets[i] = offsets[i + 1] - gaps[i];
        for (int i = 3; i < gaps.length; i++) offsets[i + 1] = offsets[i] + gaps[i];
        return offsets;
    }

    private static boolean hasUpperCover(GenerationContext context, List<Link> links, RoomGrid grid) {
        Set<Cell> checkedRooms = new HashSet<>();
        for (Link link : links) {
            Cell a = link.from(), b = link.to();
            if (Math.max(a.floor(), b.floor()) < UPPER_FLOOR) continue;
            BlockPos start = grid.at(a), end = grid.at(b);
            for (int step = 1; step <= 3; step++) {
                int x = start.getX() + (end.getX() - start.getX()) * step / 4;
                int z = start.getZ() + (end.getZ() - start.getZ()) * step / 4;
                int y = start.getY() + (end.getY() - start.getY()) * step / 4;
                if (!hasCover(context, x, y, z)) return false;
            }
            if (a.floor() >= UPPER_FLOOR && checkedRooms.add(a) && !hasRoomCover(context, start)) return false;
            if (b.floor() >= UPPER_FLOOR && checkedRooms.add(b) && !hasRoomCover(context, end)) return false;
        }
        return true;
    }

    private static boolean hasRoomCover(GenerationContext context, BlockPos center) {
        for (int dx : new int[]{-ROOM_RADIUS, 0, ROOM_RADIUS}) {
            for (int dz : new int[]{-ROOM_RADIUS, 0, ROOM_RADIUS}) {
                if (!hasCover(context, center.getX() + dx, center.getY(), center.getZ() + dz)) return false;
            }
        }
        return true;
    }

    private static boolean hasCover(GenerationContext context, int x, int y, int z) {
        return height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG) >= y + ENTRANCE_COVER;
    }

    private static List<Link> plan(RandomSource random, Cell mouth) {
        List<Link> links = new ArrayList<>();
        route(links, ENTRY, new Cell(0, 3, -1), new Cell(-1, 3, -1), new Cell(-2, 3, -1),
                new Cell(-3, 3, -1), UPPER_GUARD, new Cell(-2, 2, -2), new Cell(-2, 2, -1),
                new Cell(-2, 2, 0), new Cell(-1, 2, 0), REFUGE, new Cell(1, 2, 0),
                new Cell(1, 2, -1), new Cell(1, 2, -2), new Cell(0, 2, -2), new Cell(0, 1, -3),
                new Cell(1, 1, -3), ALTAR, new Cell(2, 1, -2),
                new Cell(3, 1, -2), new Cell(3, 1, -1), new Cell(3, 0, 0), LOWER_GUARD,
                new Cell(2, 0, 1), new Cell(1, 0, 1), new Cell(0, 0, 1), THRONE);
        route(links, new Cell(-3, 3, -1), BURROW, new Cell(-3, 3, 1), new Cell(-2, 3, 1),
                new Cell(-2, 3, 0), new Cell(-2, 3, -1));
        route(links, REFUGE, PENITENT_HOMES, PENITENT_MEMORIAL);
        route(links, LOWER_GUARD, new Cell(3, 0, 2), new Cell(2, 0, 2), new Cell(1, 0, 2), new Cell(1, 0, 1));
        route(links, new Cell(1, 1, -3), new Cell(1, 1, -2), new Cell(2, 1, -2));
        route(links, new Cell(-2, 2, -2), new Cell(-1, 2, -2), new Cell(-1, 2, -1), new Cell(-1, 2, 0));
        // Side wings on every storey: loops, dead ends and ladders make the Warren hard to map.
        route(links, new Cell(0, 3, -1), new Cell(1, 3, -1), new Cell(2, 3, -1), new Cell(3, 3, -1),
                new Cell(3, 3, -2), new Cell(2, 3, -2), new Cell(1, 3, -2));
        route(links, new Cell(2, 3, -1), new Cell(2, 3, 0));
        route(links, new Cell(1, 2, 0), new Cell(2, 2, 0), new Cell(3, 2, 0), new Cell(3, 2, 1),
                new Cell(2, 2, 1), new Cell(2, 2, 2), new Cell(1, 2, 2));
        route(links, new Cell(2, 2, 0), new Cell(2, 2, 1));
        route(links, new Cell(-2, 2, -1), new Cell(-3, 2, -1), new Cell(-3, 2, 0), new Cell(-3, 2, 1),
                new Cell(-2, 2, 1), new Cell(-2, 2, 2));
        route(links, new Cell(-2, 2, 0), new Cell(-2, 2, 1));
        route(links, new Cell(0, 1, -3), new Cell(-1, 1, -3), new Cell(-2, 1, -3), new Cell(-2, 1, -2),
                new Cell(-3, 1, -2), new Cell(-3, 1, -1), new Cell(-3, 1, 0), new Cell(-2, 1, 0));
        route(links, new Cell(-2, 1, -2), new Cell(-2, 1, -1), new Cell(-2, 1, 0));
        route(links, new Cell(2, 1, -2), new Cell(2, 1, -1), new Cell(2, 1, 0));
        route(links, new Cell(0, 0, 1), new Cell(-1, 0, 1), new Cell(-2, 0, 1), new Cell(-2, 0, 2),
                new Cell(-1, 0, 2), new Cell(-1, 0, 3));
        route(links, new Cell(-2, 0, 1), new Cell(-2, 0, 0), new Cell(-2, 0, -1));
        int side = 1;
        for (int floor = UPPER_FLOOR + 1; floor <= mouth.floor(); floor++) {
            addEntranceFloor(links, floor, side, random.nextBoolean() ? 1 : -1);
            side = -side;
        }
        return links;
    }

    /** The Rest alone: the ladder room, refuge, memorial and quarters round a square on one level, joined
     *  by four passages. No entrance floors, stairs or dungeon. */
    private static List<Link> planRest() {
        List<Link> links = new ArrayList<>();
        route(links, REST_MOUTH, REST_REFUGE, REST_MEMORIAL, REST_HOMES, REST_MOUTH);
        return links;
    }

    private static void addEntranceFloor(List<Link> links, int floor, int side, int turn) {
        Cell arrival = new Cell(0, floor, 0);
        Cell bend = new Cell(0, floor, turn);
        Cell junction = new Cell(side, floor, turn);
        Cell descent = new Cell(side, floor, 0);
        // Keep the loop between the stair rooms and alternate the exits.
        route(links, arrival, bend, junction, descent, new Cell(0, floor - 1, 0));
        route(links, junction, new Cell(side * 2, floor, turn), new Cell(side * 2, floor, 0), descent);
    }

    private static void route(List<Link> links, Cell... cells) {
        for (int i = 1; i < cells.length; i++) links.add(new Link(cells[i - 1], cells[i]));
    }

    private static void assemble(GenerationContext context, StructurePiecesBuilder builder, List<Link> links,
            RoomGrid grid, RandomSource random, boolean restOnly) {
        Map<Cell, Integer> doors = new LinkedHashMap<>();
        for (Link link : links) {
            Cell a = link.from(), b = link.to();
            if (a.floor() > b.floor()) {
                a = link.to();
                b = link.from();
            }
            BlockPos start = grid.at(a), end = grid.at(b);
            Direction direction = direction(start, end);
            doors.merge(a, WarrenModulePiece.door(direction), (one, other) -> one | other);
            doors.merge(b, WarrenModulePiece.door(direction.getOpposite()), (one, other) -> one | other);
            addPassage(context, builder, start, end, radius(a), radius(b));
        }
        doors.forEach((cell, exits) -> {
            boolean quarters = restOnly ? cell.equals(REST_HOMES) || cell.equals(REST_MEMORIAL)
                    : cell.equals(PENITENT_HOMES) || cell.equals(PENITENT_MEMORIAL);
            Rotation rotation = quarters || cell.equals(THRONE) ? grid.rotation() : Rotation.NONE;
            builder.addPiece(WarrenModulePiece.centeredRoom(context.structureTemplateManager(),
                    restOnly ? restRoom(cell) : room(cell, grid.mouth(), random), grid.at(cell), radius(cell), rotation, exits));
        });
        if (restOnly) return;
        // Added after the rooms so the ladder cuts the lower ceiling and the upper floor.
        for (Link ladder : LADDERS) {
            builder.addPiece(new WarrenModulePiece(context.structureTemplateManager(), "ladder_shaft",
                    grid.at(ladder.from()).offset(-1, 0, -1), Rotation.NONE, 0));
        }
    }

    private static Direction direction(BlockPos start, BlockPos end) {
        return Direction.getNearest(end.getX() - start.getX(), 0, end.getZ() - start.getZ());
    }

    private static void addPassage(GenerationContext context, StructurePiecesBuilder builder, BlockPos start,
            BlockPos end, int startRadius, int endRadius) {
        Direction direction = direction(start, end);
        int length = Math.abs(end.getX() - start.getX()) + Math.abs(end.getZ() - start.getZ()) - startRadius - endRadius - 1;
        int rise = end.getY() - start.getY();
        String passage = switch (rise) {
            case STOREY -> "stair";
            case STOREY / 2 -> "stair_half";
            case 0 -> length == 17 ? "passage" : "passage_" + length;
            default -> throw new IllegalArgumentException("Invalid Warren stair rise: " + rise);
        };
        BlockPos mouth = start.relative(direction, startRadius + 1);
        builder.addPiece(new WarrenModulePiece(context.structureTemplateManager(), passage, mouth.west(3),
                WarrenModulePiece.face(direction), 0));
    }

    private static int radius(Cell cell) {
        if (cell.equals(THRONE)) return 14;
        return "great_hall".equals(WING_ROOMS.get(cell)) ? HALL_RADIUS : ROOM_RADIUS;
    }

    private static String restRoom(Cell cell) {
        if (cell.equals(REST_MOUTH)) return "entry_mouth";
        if (cell.equals(REST_REFUGE)) return "penitents_rest";
        return cell.equals(REST_HOMES) ? "penitent_homes" : "penitent_memorial";
    }

    private static String room(Cell cell, Cell mouth, RandomSource random) {
        if (cell.equals(mouth)) return "entry_mouth";
        if (cell.x() == 0 && cell.z() == 0 && cell.floor() >= UPPER_FLOOR) return "landing";
        if (cell.equals(REFUGE)) return "penitents_rest";
        if (cell.equals(PENITENT_HOMES)) return "penitent_homes";
        if (cell.equals(PENITENT_MEMORIAL)) return "penitent_memorial";
        if (cell.equals(THRONE)) return "throne";
        if (cell.equals(ALTAR)) return "altar";
        if (cell.equals(BURROW)) return "burrow";
        if (cell.equals(UPPER_GUARD) || cell.equals(LOWER_GUARD)) return "guard";
        for (Link ladder : LADDERS) {
            if (cell.equals(ladder.from()) || cell.equals(ladder.to())) return "ladder_hall";
        }
        String wing = WING_ROOMS.get(cell);
        if (wing != null) return wing;
        return random.nextBoolean() ? "ossuary" : "root_chamber";
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types heightmap) {
        return context.chunkGenerator().getBaseHeight(x, z, heightmap, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return AgarthaStructures.HOLLOWED_WARREN.get();
    }

    /** The surface entrance and the full-height return beside it. */
    public static final class Shaft extends StructurePiece {
        private static final int APPROACH = 4;
        private final boolean throneReturn;
        private final Rotation rotation;

        Shaft(BoundingBox box, boolean throneReturn, Rotation rotation) {
            super(AgarthaStructures.WARREN_SHAFT.get(), 0, box);
            this.throneReturn = throneReturn;
            this.rotation = rotation;
        }

        Shaft(CompoundTag tag) {
            super(AgarthaStructures.WARREN_SHAFT.get(), tag);
            rotation = tag.contains("ShaftRotation") ? Rotation.valueOf(tag.getString("ShaftRotation")) : Rotation.NONE;
            throneReturn = tag.getBoolean("ThroneReturn");
        }

        public boolean throneReturn() {
            return throneReturn;
        }

        public BlockPos at(int dx, int y, int dz) {
            // The approach extends only the doorway side of the bounding box.
            return getBoundingBox().getCenter().atY(y)
                    .offset(new BlockPos(dx, 0, dz + (throneReturn ? APPROACH / 2 : 0)).rotate(rotation));
        }

        public BlockPos ladderFoot() {
            return at(0, getBoundingBox().minY(), 2);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putString("ShaftRotation", rotation.name());
            if (throneReturn) tag.putBoolean("ThroneReturn", true);
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos referencePos) {
            BoundingBox box = getBoundingBox();
            int ground = box.maxY() - 4;
            BlockState wall = AgarthaBlocks.HOLLOWED_STONE.get().defaultBlockState();
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, rotation.rotate(Direction.NORTH));
            BlockState seal = AgarthaBlocks.HOLLOWED_SEAL.get().defaultBlockState()
                    .setValue(SealBlock.PUZZLE, SealBlock.Puzzle.TRIAL).setValue(SealBlock.HINT, 1);
            BlockState lamp = Blocks.SHROOMLIGHT.defaultBlockState();

            for (int dx = -SHAFT_RADIUS; dx <= SHAFT_RADIUS; dx++) {
                for (int dz = -SHAFT_RADIUS; dz <= SHAFT_RADIUS; dz++) {
                    BlockPos.MutableBlockPos pos = at(dx, box.minY(), dz).mutable();
                    boolean outer = Math.abs(dx) == SHAFT_RADIUS || Math.abs(dz) == SHAFT_RADIUS;
                    boolean inner = Math.abs(dx) < 2 && Math.abs(dz) < 2;
                    for (int y = box.minY(); y <= box.maxY(); y++) {
                        BlockState state;
                        if (y < ground) {
                            boolean doorway = throneReturn && dz == -SHAFT_RADIUS && Math.abs(dx) <= 1
                                    && y <= box.minY() + 2;
                            if (dx == 0 && dz == 2) state = ladder;
                            // The throne's way out stays sealed until the Hollow King falls.
                            else if (doorway) state = seal;
                            else if (throneReturn && dx == -SHAFT_RADIUS && dz == 0 && (y - box.minY() - 3) % 8 == 0) state = lamp;
                            else state = outer ? wall : Blocks.AIR.defaultBlockState();
                        } else if (y == ground) {
                            if (dx == 0 && dz == 2) state = ladder;
                            else state = inner ? Blocks.AIR.defaultBlockState() : wall;
                        } else if (throneReturn && y == ground + 1 && !outer) {
                            // Cover both the opening and the ladder itself so the exit cannot be entered from above.
                            state = inner || dx == 0 && dz == 2 ? seal : wall;
                        } else if (outer && Math.abs(dx) == Math.abs(dz) && y <= ground + 2) {
                            state = y == ground + 2 ? Blocks.BONE_BLOCK.defaultBlockState() : wall;
                        } else {
                            state = Blocks.AIR.defaultBlockState();
                        }
                        pos.setY(y);
                        if (chunkBox.isInside(pos)) level.setBlock(pos, state, 2);
                    }
                }
            }
            if (throneReturn) {
                for (BlockPos approach : BlockPos.betweenClosed(at(-1, box.minY(), -SHAFT_RADIUS - APPROACH),
                        at(1, box.minY() + 2, -SHAFT_RADIUS - 1))) {
                    if (chunkBox.isInside(approach)) level.setBlock(approach, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }
}
