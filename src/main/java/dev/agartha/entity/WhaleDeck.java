package dev.agartha.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * What a harnessed whale carries on its back: a flat deck over the harness, and the blocks built on it.
 * Everything here is in the whale's own frame ("local"): x across (its left), y up from the deck's
 * surface, z along (ahead). Cell (x, y, z) fills [x, x+1] × [DECK_Y+y, DECK_Y+y+1] × [z, z+1]; the
 * deck itself is the row of cells at y = −1, which cannot be removed.
 *
 * <p>This is the deck as it is seen, walked on and aimed at, on both sides. The blocks themselves stand and
 * tick in the whale's plot ({@link WhalePlot}), which keeps this copy up to date.
 */
public final class WhaleDeck {
    /** The harness plate's top above the whale's belly line (the model's back plate, 62 px at scale 6). */
    public static final double DECK_Y = 23.25;
    /**
     * The harness plate as the model draws it (48 × 58 px at scale 6, from the tail end to the head end):
     * what is walked on is exactly what is seen.
     */
    public static final double PLATE_MIN_X = -9, PLATE_MAX_X = 9, PLATE_MIN_Z = -10.5, PLATE_MAX_Z = 11.25;
    /** The dorsal fin standing up out of the plate's tail end: solid, and nothing is built into it. */
    public static final AABB FIN = new AABB(-1.125, DECK_Y, -12, 1.125, DECK_Y + 4.5, -5.25);
    /** Where building is allowed: across [MIN_X, MAX_X), along [MIN_Z, MAX_Z), up to HEIGHT cells. */
    public static final int MIN_X = -9, MAX_X = 9, MIN_Z = -10, MAX_Z = 11, HEIGHT = 8;
    public static final int MAX_BLOCKS = 1024;
    /** The helm's place on a freshly harnessed whale: centred, near the head. */
    public static final BlockPos DEFAULT_HELM = new BlockPos(0, 0, 8);

    public record Cell(BlockPos pos, BlockState state) {
        public static final Codec<Cell> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Cell::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Cell::state)).apply(i, Cell::new));
        public static final StreamCodec<ByteBuf, Cell> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Cell::pos,
                ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY), Cell::state,
                Cell::new);
    }

    /** 1.21.1 has no Vec3.STREAM_CODEC. */
    public static final StreamCodec<ByteBuf, Vec3> VEC3_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

    public static final Codec<List<Cell>> CODEC = Cell.CODEC.listOf();

    /** What the chests and barrels of a deck saved before decks had plots held: read once, never written. */
    public record Slot(int slot, net.minecraft.world.item.ItemStack stack) {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("slot").forGetter(Slot::slot),
                net.minecraft.world.item.ItemStack.CODEC.fieldOf("item").forGetter(Slot::stack)).apply(i, Slot::new));
    }

    public record Store(BlockPos pos, List<Slot> slots) {
        static final Codec<Store> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Store::pos),
                Slot.CODEC.listOf().fieldOf("slots").forGetter(Store::slots)).apply(i, Store::new));
    }

    public static final Codec<List<Store>> STORES_CODEC = Store.CODEC.listOf();

    private final Map<BlockPos, BlockState> cells = new LinkedHashMap<>();

    public static WhaleDeck of(List<Cell> list) {
        WhaleDeck deck = new WhaleDeck();
        for (Cell cell : list) if (inBounds(cell.pos())) deck.cells.put(cell.pos().immutable(), cell.state());
        return deck;
    }

    public List<Cell> cells() {
        List<Cell> out = new ArrayList<>(cells.size());
        cells.forEach((pos, state) -> out.add(new Cell(pos, state)));
        return out;
    }

    public int size() {
        return cells.size();
    }

    public @Nullable BlockState get(BlockPos pos) {
        return cells.get(pos);
    }

    public void put(BlockPos pos, BlockState state) {
        cells.put(pos.immutable(), state);
    }

    public @Nullable BlockState remove(BlockPos pos) {
        return cells.remove(pos);
    }

    public void clear() {
        cells.clear();
    }

    // ---- What goes on a deck ----

    /** Blocks that need a place in the world (or its players around them), which a moving deck is not. */
    private static final java.util.Set<Block> PLACE_BOUND = java.util.Set.of(Blocks.RESPAWN_ANCHOR, Blocks.BEACON, Blocks.CONDUIT,
            Blocks.SPAWNER, Blocks.TRIAL_SPAWNER, Blocks.VAULT, Blocks.END_PORTAL_FRAME, Blocks.END_PORTAL, Blocks.END_GATEWAY,
            Blocks.NETHER_PORTAL, Blocks.COMMAND_BLOCK, Blocks.CHAIN_COMMAND_BLOCK, Blocks.REPEATING_COMMAND_BLOCK, Blocks.STRUCTURE_BLOCK,
            Blocks.STRUCTURE_VOID, Blocks.JIGSAW, Blocks.BARRIER, Blocks.LIGHT, Blocks.MOVING_PISTON);

    /** Whether a block can be set on a deck: anything but fluids and what is bound to a place in the world. */
    public static boolean buildable(BlockState state) {
        Block block = state.getBlock();
        if (state.isAir() || !state.getFluidState().isEmpty() || PLACE_BOUND.contains(block)) return false;
        // The mod's own machines and ritual blocks work on the land around them.
        return !(block instanceof EntityBlock)
                || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(dev.agartha.Agartha.MOD_ID);
    }

    /** Items other than blocks that are used on the blocks of a deck. */
    public static boolean worksOnBlocks(net.minecraft.world.item.ItemStack stack) {
        var item = stack.getItem();
        return item instanceof net.minecraft.world.item.AxeItem || item instanceof net.minecraft.world.item.ShovelItem
                || item instanceof net.minecraft.world.item.HoeItem || item instanceof net.minecraft.world.item.BoneMealItem
                || item instanceof net.minecraft.world.item.FlintAndSteelItem || item instanceof net.minecraft.world.item.FireChargeItem
                || item instanceof net.minecraft.world.item.HoneycombItem;
    }

    private static final Map<Block, Boolean> USABLE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether using the block may do something: it has an answer of its own to being used. */
    public static boolean usable(@Nullable BlockState state, Block helm) {
        if (state == null) return false;
        Block block = state.getBlock();
        // These only mind leads and miners.
        if (block instanceof net.minecraft.world.level.block.FenceBlock || block instanceof net.minecraft.world.level.block.RedStoneOreBlock) return false;
        return block == helm || USABLE.computeIfAbsent(block, WhaleDeck::answersUse);
    }

    private static boolean answersUse(Block block) {
        for (Class<?> type = block.getClass(); type != null && type != Block.class; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (method.getName().equals("useWithoutItem") || method.getName().equals("useItemOn")) return true;
            }
        }
        return false;
    }

    public Optional<BlockPos> helm(Block helmBlock) {
        for (var e : cells.entrySet()) if (e.getValue().is(helmBlock)) return Optional.of(e.getKey());
        return Optional.empty();
    }

    public static boolean inBounds(BlockPos pos) {
        return pos.getX() >= MIN_X && pos.getX() < MAX_X && pos.getZ() >= MIN_Z && pos.getZ() < MAX_Z
                && pos.getY() >= 0 && pos.getY() < HEIGHT
                && !FIN.intersects(pos.getX(), DECK_Y + pos.getY(), pos.getZ(), pos.getX() + 1, DECK_Y + pos.getY() + 1, pos.getZ() + 1);
    }

    // ---- Frames ----

    /** Where a whale's deck is: its position and yaw (degrees, as {@code getYRot}). */
    public record Frame(double x, double y, double z, float yaw) {
        public Vec3 toLocal(Vec3 world) {
            return direction(world.subtract(x, y, z), true);
        }

        public Vec3 toWorld(Vec3 local) {
            return direction(local, false).add(x, y, z);
        }

        /**
         * A direction (or movement) between frames, without the offset. Exact trigonometry, not Vec3.yRot's
         * lookup table: a deck carries its walkers by going there and back every tick, and the table's
         * rounding would walk them slowly off it.
         */
        public Vec3 direction(Vec3 v, boolean toLocal) {
            double angle = Math.toRadians((toLocal ? 1 : -1) * (double) yaw);
            double cos = Math.cos(angle), sin = Math.sin(angle);
            return new Vec3(v.x * cos + v.z * sin, v.y, v.z * cos - v.x * sin);
        }
    }

    /** Whether a local position (an entity's feet) is over the deck and low enough to stand on it. */
    public static boolean aboard(Vec3 local) {
        return local.x >= PLATE_MIN_X - 0.3 && local.x <= PLATE_MAX_X + 0.3 && local.z >= PLATE_MIN_Z - 0.3 && local.z <= PLATE_MAX_Z + 0.3
                && local.y >= DECK_Y - 0.6 && local.y <= DECK_Y + HEIGHT + 3;
    }

    // ---- Collision ----

    private static final AABB FLOOR = new AABB(PLATE_MIN_X, DECK_Y - 1, PLATE_MIN_Z, PLATE_MAX_X, DECK_Y, PLATE_MAX_Z);

    /** The deck's solid shapes near a local box. */
    public List<VoxelShape> shapes(AABB near) {
        List<VoxelShape> out = new ArrayList<>();
        if (near.intersects(FLOOR)) out.add(Shapes.create(FLOOR));
        if (near.intersects(FIN)) out.add(Shapes.create(FIN));
        int x0 = Mth.floor(near.minX), x1 = Mth.floor(near.maxX), z0 = Mth.floor(near.minZ), z1 = Mth.floor(near.maxZ);
        int y0 = Mth.floor(near.minY - DECK_Y), y1 = Mth.floor(near.maxY - DECK_Y);
        for (int x = x0; x <= x1; x++)
            for (int y = Math.max(0, y0); y <= Math.min(HEIGHT - 1, y1); y++)
                for (int z = z0; z <= z1; z++) {
                    BlockState state = cells.get(new BlockPos(x, y, z));
                    if (state == null) continue;
                    VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                    if (!shape.isEmpty()) out.add(shape.move(x, DECK_Y + y, z));
                }
        return out;
    }

    /** Whether something solid on the deck is in the way of a local box. */
    public boolean blocks(AABB box) {
        for (VoxelShape shape : shapes(box)) {
            for (AABB solid : shape.toAabbs()) if (solid.intersects(box)) return true;
        }
        return false;
    }

    /**
     * Movement of a box through the deck, as vanilla collides an entity with blocks: axis by axis, and
     * stepping up a slab or stair when it walks into one.
     */
    public Vec3 collide(AABB box, Vec3 movement, float maxUpStep, boolean onGround) {
        List<VoxelShape> shapes = shapes(box.expandTowards(movement).inflate(1));
        if (shapes.isEmpty()) return movement;
        double sunk = sunk(box, shapes);
        if (sunk > 0) return collide(box.move(0, sunk, 0), movement, maxUpStep, true).add(0, sunk, 0);
        Vec3 step = collideWithShapes(movement, box, shapes);
        boolean xCol = movement.x != step.x, zCol = movement.z != step.z, yCol = movement.y != step.y;
        boolean landed = yCol && movement.y < 0;
        if (maxUpStep > 0 && (landed || onGround) && (xCol || zCol)) {
            AABB grounded = landed ? box.move(0, step.y, 0) : box;
            List<Float> heights = new ArrayList<>();
            for (VoxelShape shape : shapes) {
                for (double coord : shape.getCoords(Direction.Axis.Y)) {
                    float h = (float) (coord - grounded.minY);
                    if (h > 0 && h <= maxUpStep && !heights.contains(h)) heights.add(h);
                }
            }
            heights.sort(Float::compare);
            for (float h : heights) {
                Vec3 up = collideWithShapes(new Vec3(movement.x, h, movement.z), grounded, shapes);
                if (up.horizontalDistanceSqr() > step.horizontalDistanceSqr()) {
                    return up.subtract(0, box.minY - grounded.minY, 0);
                }
            }
        }
        return step;
    }

    /** How deep feet may be in the deck and still be lifted back onto it. */
    private static final double SINK = 0.25;

    /**
     * How far a box's feet are inside what it should be standing on, 0 if they aren't or there is no room above.
     * The two sides never have the whale in quite the same place (its position is rounded on the way to the client), so
     * someone the server puts on the deck can arrive a hair inside it, and nothing stops a box that is already inside.
     */
    private double sunk(AABB box, List<VoxelShape> shapes) {
        AABB inner = box.deflate(1e-7);
        double up = 0;
        for (VoxelShape shape : shapes) {
            for (AABB solid : shape.toAabbs()) {
                if (solid.intersects(inner) && solid.maxY - box.minY <= SINK) up = Math.max(up, solid.maxY - box.minY);
            }
        }
        return up > 0 && !blocks(box.move(0, up, 0).deflate(1e-7)) ? up : 0;
    }

    private static Vec3 collideWithShapes(Vec3 movement, AABB box, List<VoxelShape> shapes) {
        Vec3 resolved = Vec3.ZERO;
        for (Direction.Axis axis : axisStepOrder(movement)) {
            double along = movement.get(axis);
            if (along != 0) resolved = resolved.with(axis, Shapes.collide(axis, box.move(resolved), shapes, along));
        }
        return resolved;
    }

    // ---- Aiming ----

    /** A ray's hit on the deck: the cell struck (y = −1 for the deck itself), the face, and where. */
    public record Hit(BlockPos cell, Direction face, Vec3 location) {
        public boolean floor() {
            return cell.getY() < 0;
        }
    }

    /** The first deck cell a local ray strikes, or null. */
    public @Nullable Hit clip(Vec3 from, Vec3 to) {
        // Shifted so that cells sit on whole numbers and AABB.clip can name the face.
        Vec3 a = from.subtract(0, DECK_Y, 0), b = to.subtract(0, DECK_Y, 0);
        Hit best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockHitResult floor = AABB.clip(List.of(FLOOR.move(0, -DECK_Y, 0)), a, b, BlockPos.ZERO);
        if (floor != null && floor.getType() == HitResult.Type.BLOCK) {
            Vec3 at = floor.getLocation();
            BlockPos cell = BlockPos.containing(at.subtract(Vec3.atLowerCornerOf(floor.getDirection().getNormal()).scale(1e-4)));
            best = new Hit(new BlockPos(cell.getX(), -1, cell.getZ()), floor.getDirection(), at.add(0, DECK_Y, 0));
            bestDistance = at.distanceToSqr(a);
        }
        // The fin stops a ray, though nothing can be built against it.
        BlockHitResult fin = AABB.clip(List.of(FIN.move(0, -DECK_Y, 0)), a, b, BlockPos.ZERO);
        if (fin != null && fin.getType() == HitResult.Type.BLOCK && fin.getLocation().distanceToSqr(a) < bestDistance) {
            best = null;
            bestDistance = fin.getLocation().distanceToSqr(a);
        }
        for (var e : cells.entrySet()) {
            VoxelShape shape = e.getValue().getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (shape.isEmpty()) shape = Shapes.block();
            BlockHitResult hit = AABB.clip(shape.toAabbs(), a, b, e.getKey());
            if (hit == null || hit.getType() != HitResult.Type.BLOCK) continue;
            double distance = hit.getLocation().distanceToSqr(a);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = new Hit(e.getKey(), hit.getDirection(), hit.getLocation().add(0, DECK_Y, 0));
            }
        }
        return best;
    }

    /** Entity#collide's axis order (1.21.1 has no Direction.axisStepOrder): Y first, then the larger horizontal step last. */
    private static java.util.List<Direction.Axis> axisStepOrder(Vec3 movement) {
        return Math.abs(movement.x) < Math.abs(movement.z)
                ? java.util.List.of(Direction.Axis.Y, Direction.Axis.Z, Direction.Axis.X)
                : java.util.List.of(Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z);
    }
}
