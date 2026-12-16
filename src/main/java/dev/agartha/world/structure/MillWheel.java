package dev.agartha.world.structure;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The original waterwheel and its fence shaft in the river mill template. */
public final class MillWheel {
    private static final ResourceKey<Structure> INTACT_MILL =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "vael_mill_intact"));
    private static final BlockPos TEMPLATE_AXLE = new BlockPos(19, 4, 15);
    private static final Set<Pending> PENDING = ConcurrentHashMap.newKeySet();

    public record Part(BlockPos offset, BlockState state) {}

    private record Pending(ServerLevel level, ChunkPos start) {}

    private MillWheel() {}

    public static List<Part> parts() {
        return Parts.WHEEL;
    }

    public static List<Part> shaftParts() {
        return Parts.SHAFT;
    }

    private static final class Parts {
        private static final List<Part> WHEEL = buildWheel();
        private static final List<Part> SHAFT = buildShaft();

        private static List<Part> buildWheel() {
            String[] rows = {
                    "....s....", "...SPN...", "..SnFsN..", ".Sn.F.sN.", "nPGGHGGPS",
                    ".sN.F.Sn.", "..sNFSn..", "...sPn...", "....N...."
            };
            var parts = new ArrayList<Part>();
            for (int y = 0; y < rows.length; y++) {
                for (int z = 0; z < rows[y].length(); z++) {
                    char cell = rows[y].charAt(z);
                    if (cell == '.') continue;
                    BlockState state = switch (cell) {
                        case 'P' -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
                        case 'G' -> Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.WEST);
                        case 'F' -> Blocks.OAK_FENCE.defaultBlockState();
                        case 'H' -> fenceHub(true);
                        default -> Blocks.DARK_OAK_STAIRS.defaultBlockState()
                                .setValue(HORIZONTAL_FACING, Character.toLowerCase(cell) == 'n' ? Direction.NORTH : Direction.SOUTH)
                                .setValue(BlockStateProperties.HALF, Character.isUpperCase(cell) ? Half.TOP : Half.BOTTOM);
                    };
                    parts.add(new Part(new BlockPos(0, y - 4, z - 4), state));
                }
            }
            return List.copyOf(parts);
        }

        private static List<Part> buildShaft() {
            // Template x 9 through 22. The grindstone and the wheel hub occupy the two gaps.
            String shaft = "N.NHSSSHNN.SSE";
            var parts = new ArrayList<Part>();
            for (int i = 0; i < shaft.length(); i++) {
                char cell = shaft.charAt(i);
                if (cell == '.') continue;
                BlockState state = switch (cell) {
                    case 'H' -> fenceHub(true);
                    case 'E' -> fenceHub(false);
                    case 'N' -> Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH);
                    case 'S' -> Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(HORIZONTAL_FACING, Direction.SOUTH);
                    default -> throw new IllegalStateException("Unknown mill shaft part: " + cell);
                };
                parts.add(new Part(new BlockPos(9 + i - TEMPLATE_AXLE.getX(), 0, 0), state));
            }
            return List.copyOf(parts);
        }

        private static BlockState fenceHub(boolean eastConnected) {
            return Blocks.OAK_FENCE.defaultBlockState().setValue(BlockStateProperties.NORTH, true)
                    .setValue(BlockStateProperties.SOUTH, true).setValue(BlockStateProperties.EAST, eastConnected)
                    .setValue(BlockStateProperties.WEST, true);
        }
    }

    public static BlockPos axle(PoolElementStructurePiece piece) {
        return piece.getPosition().offset(TEMPLATE_AXLE.rotate(piece.getRotation()));
    }

    /** Old intact wheels can cross a chunk edge. Defer the conversion until their chunks are fully loaded. */
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getChunk().getAllReferences().isEmpty()) return;
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(INTACT_MILL).orElse(null);
        if (structure == null) return;
        for (long reference : event.getChunk().getReferencesForStructure(structure.value())) {
            PENDING.add(new Pending(level, new ChunkPos(reference)));
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Pending pending : PENDING) {
            if (!PENDING.remove(pending) || pending.level().getServer() != event.getServer()) continue;
            ServerLevel level = pending.level();
            var chunk = level.getChunkSource().getChunkNow(pending.start().x, pending.start().z);
            if (chunk == null) continue;
            var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(INTACT_MILL).orElse(null);
            if (structure == null) continue;
            var start = chunk.getStartForStructure(structure.value());
            if (start != null && start.isValid() && start.getPieces().getFirst() instanceof PoolElementStructurePiece piece) {
                tryUpgrade(level, piece);
            }
        }
    }

    /** Convert the complete original wheel and attach the shaft if all its original pieces are present. */
    public static boolean tryUpgrade(ServerLevel level, PoolElementStructurePiece piece) {
        BlockPos axle = axle(piece);
        Rotation rotation = piece.getRotation();
        if (!loaded(level, axle)) return false;
        Direction facing = rotation.rotate(Direction.EAST);
        if (level.getBlockEntity(axle) instanceof MillWheelBlock.Axle wheel) {
            return wheel.getBlockState().getValue(MillWheelBlock.FACING) == facing && attachShaft(level, rotation, wheel);
        }
        for (Part part : parts()) {
            BlockPos pos = axle.offset(part.offset().rotate(rotation));
            if (!loaded(level, pos) || !matchesWood(level.getBlockState(pos), part.state().rotate(rotation))) return false;
        }
        // Keep the millrace flooded where the lower rim used to displace the water.
        boolean wetRace = level.getFluidState(axle.below(3).relative(rotation.rotate(Direction.SOUTH), 3)).is(FluidTags.WATER);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (!level.setBlock(axle, AgarthaBlocks.MILL_WHEEL.get().defaultBlockState()
                .setValue(MillWheelBlock.FACING, facing), flags)) return false;
        for (Part part : parts()) {
            if (part.offset().equals(BlockPos.ZERO)) continue;
            BlockPos pos = axle.offset(part.offset().rotate(rotation));
            level.setBlock(pos, wetRace && part.offset().getY() <= -3
                    ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), flags);
        }
        if (level.getBlockEntity(axle) instanceof MillWheelBlock.Axle wheel) attachShaft(level, rotation, wheel);
        return true;
    }

    private static boolean attachShaft(ServerLevel level, Rotation rotation, MillWheelBlock.Axle wheel) {
        if (wheel.hasShaft()) return false;
        BlockPos axle = wheel.getBlockPos();
        for (Part part : shaftParts()) {
            BlockPos pos = axle.offset(part.offset().rotate(rotation));
            if (!loaded(level, pos) || !matchesWood(level.getBlockState(pos), part.state().rotate(rotation))) return false;
        }
        for (Part part : shaftParts()) {
            BlockPos pos = axle.offset(part.offset().rotate(rotation));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        wheel.attachShaft();
        return true;
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static boolean matchesWood(BlockState actual, BlockState expected) {
        if (!actual.is(expected.getBlock())) return false;
        // Fence connections, stair shape and waterlogging can settle differently after a chunk loads.
        if (expected.is(Blocks.DARK_OAK_STAIRS)) {
            return actual.getValue(HORIZONTAL_FACING) == expected.getValue(HORIZONTAL_FACING)
                    && actual.getValue(BlockStateProperties.HALF) == expected.getValue(BlockStateProperties.HALF);
        }
        return !expected.is(Blocks.OAK_FENCE_GATE)
                || actual.getValue(HORIZONTAL_FACING) == expected.getValue(HORIZONTAL_FACING)
                && !actual.getValue(BlockStateProperties.OPEN);
    }
}
