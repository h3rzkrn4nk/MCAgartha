package dev.agartha.climbing;

import dev.agartha.registry.AgarthaSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A traverse: Expedition Rope stretched sideways along a wall between two Iron Pitons set at the
 * same height. Use rope on one piton while looking along the wall toward the other (looking down
 * pays rope out downward instead); one length a block. With the rope at head height a climber hangs
 * from it and moves hand over hand along it; sneaking lets go. It costs stamina like hanging on rope.
 * Pulling out either piton, or breaking a length, reels the whole line into the inventory.
 */
public final class Traverse {
    /** The farthest one traverse reaches, piton to piton. */
    public static final int MAX_SPAN = 6;
    /** Hand over hand: the fastest along the rope, blocks a tick. */
    private static final double HAND_SPEED = 0.15;

    private Traverse() {
    }

    static BlockState strand(Direction facing) {
        return Climbing.ropeBlock().defaultBlockState().setValue(ExpeditionRopeBlock.TRAVERSE, true)
                .setValue(ExpeditionRopeBlock.BOTTOM, false)
                .setValue(ExpeditionRopeBlock.SIDE, ExpeditionRopeBlock.Side.of(facing));
    }

    public static boolean isTraverse(BlockState state) {
        return state.getBlock() instanceof ExpeditionRopeBlock && state.getValue(ExpeditionRopeBlock.TRAVERSE);
    }

    /** A descending fixed line meets a traverse: thread the crossing through a piton eye. */
    static boolean autoJunction(Level level, BlockPos pos, Player player) {
        BlockState crossing = level.getBlockState(pos);
        if (!isTraverse(crossing) || !Climbing.verticalRope(level.getBlockState(pos.above()))) return false;
        Direction facing = crossing.getValue(ExpeditionRopeBlock.SIDE).facing();
        BlockState piton = dev.agartha.registry.AgarthaBlocks.IRON_PITON.get().defaultBlockState()
                .setValue(IronPitonBlock.FACING, facing)
                .setValue(IronPitonBlock.STRAND, IronPitonBlock.Strand.TRAVERSE)
                .setValue(IronPitonBlock.THROUGH, true)
                .setValue(IronPitonBlock.TURNED, true);
        piton = IronPitonBlock.refreshLines(piton, level, pos);
        if (!piton.canSurvive(level, pos)) return say(player, "message.agartha.rope.junction_support");
        boolean free = player.getAbilities().instabuild;
        ItemStack supplied = ItemStack.EMPTY;
        if (!free) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack candidate = player.getInventory().getItem(slot);
                if (candidate.is(dev.agartha.registry.AgarthaBlocks.IRON_PITON.get().asItem())) {
                    supplied = candidate;
                    break;
                }
            }
            if (supplied.isEmpty()) return say(player, "message.agartha.rope.junction_piton");
            var properties = supplied.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                    net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
            Integer wear = properties.get(IronPitonBlock.WEAR);
            if (wear != null) piton = piton.setValue(IronPitonBlock.WEAR, Math.clamp(wear, 0, IronPitonBlock.MAX_WEAR));
        }
        if (!level.isClientSide()) {
            if (!level.setBlock(pos, piton, Block.UPDATE_ALL)) return false;
            if (!free) supplied.shrink(1);
            IronPitonBlock.clipThrough(level, pos, player);
            level.playSound(null, pos, AgarthaSounds.cue("climb.piton_set"), SoundSource.BLOCKS, 0.9F, 1F);
            if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("message.agartha.rope.junction"));
        }
        return true;
    }

    /** Rope through a piton's eye sideways, or a traverse length. */
    /** A vertical rope goes up from where the climber hangs: the junction piton held has rope above. */
    private static boolean ropeAbove(Player player) {
        Level level = player.level();
        BlockPos head = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        for (BlockPos pos : new BlockPos[] {head, head.above()}) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof IronPitonBlock && state.getValue(IronPitonBlock.THROUGH)
                    || state.is(Climbing.ropeBlock()) && !isTraverse(state)) return true;
        }
        return false;
    }

    private static boolean holdsLine(BlockState state) {
        return isTraverse(state) || state.getBlock() instanceof IronPitonBlock && state.getValue(IronPitonBlock.LINED);
    }

    public static boolean matchesLine(BlockState state, Direction facing) {
        return isTraverse(state) && state.getValue(ExpeditionRopeBlock.SIDE).facing() == facing;
    }

    public static boolean alignedPiton(BlockState state, Direction facing) {
        return state.getBlock() instanceof IronPitonBlock && IronPitonBlock.wallMounted(state)
                && state.getValue(IronPitonBlock.FACING) == facing;
    }

    static boolean directLink(BlockState from, BlockState to, Direction side) {
        return from.getBlock() instanceof IronPitonBlock && IronPitonBlock.wallMounted(from)
                && alignedPiton(to, from.getValue(IronPitonBlock.FACING))
                && IronPitonBlock.lineOn(from, side) && IronPitonBlock.lineOn(to, side.getOpposite());
    }

    /** Find a reachable, unconnected eye. Prefer the side the player is looking toward.
     * With no usable horizontal endpoint, allow rope to hang down from the junction. */
    public static @org.jspecify.annotations.Nullable Direction sideways(Level level, BlockPos from, Direction facing, Player player) {
        Vec3 look = player.getLookAngle();
        Direction clockwise = facing.getClockWise();
        Direction looked = look.x * clockwise.getStepX() + look.z * clockwise.getStepZ() >= 0 ? clockwise : clockwise.getOpposite();
        BlockState source = level.getBlockState(from);
        for (Direction side : new Direction[] {looked, looked.getOpposite()}) {
            BlockState adjacent = level.getBlockState(from.relative(side));
            if (matchesLine(adjacent, facing) || directLink(source, adjacent, side)) continue;
            if (endpoint(level, from, side, facing) > 0) return side;
        }
        return null;
    }

    private static int endpoint(Level level, BlockPos from, Direction along, Direction facing) {
        int limit = Math.min(MAX_SPAN, IronPitonBlock.ropeCapacity(level, from) / 2);
        for (int n = 1; n <= limit; n++) {
            BlockPos pos = from.relative(along, n);
            if (!level.isLoaded(pos)) break;
            BlockState state = level.getBlockState(pos);
            if (alignedPiton(state, facing))
                return n <= IronPitonBlock.ropeCapacity(level, pos) / 2 ? n : -1;
            if (!state.isAir()) break;
        }
        return -1;
    }

    /** Two neighboring eyes can meet directly (there is no separate rope block to pay for).
     * Longer lines consume one length for every gap block. */
    public static boolean stretch(Level level, BlockPos from, Direction along, Direction facing, Player player, ItemStack stack) {
        int end = endpoint(level, from, along, facing);
        if (end < 0) return say(player, "message.agartha.traverse.no_end", Math.min(MAX_SPAN, IronPitonBlock.ropeCapacity(level, from) / 2));
        int lengths = end - 1;
        boolean free = player.getAbilities().instabuild;
        if (!free && (stack.isEmpty() || stack.getCount() < lengths)) return say(player, "message.agartha.traverse.need", Math.max(1, lengths));
        if (!level.isClientSide()) {
            BlockState rope = strand(facing);
            int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            for (int n = 1; n <= lengths; n++) level.setBlock(from.relative(along, n), rope, quiet);
            BlockPos far = from.relative(along, end);
            BlockState nearState = IronPitonBlock.refreshLines(level.getBlockState(from), level, from);
            BlockState farState = IronPitonBlock.refreshLines(level.getBlockState(far), level, far);
            level.setBlock(from, IronPitonBlock.withLine(nearState, along, true).setValue(IronPitonBlock.TURNED, true), quiet);
            level.setBlock(far, IronPitonBlock.withLine(farState, along.getOpposite(), true).setValue(IronPitonBlock.TURNED, true), quiet);
            if (!free) stack.shrink(lengths);
            level.playSound(null, from, AgarthaSounds.cue("climb.rope_tie"), SoundSource.BLOCKS, 1.0F, 1F);
            say(player, lengths == 0 ? "message.agartha.traverse.adjacent" : "message.agartha.traverse.stretched", lengths);
        }
        return true;
    }

    /** Unlinks directly neighboring pitons without returning fictitious rope blocks. */
    static void detachAdjacent(Level level, BlockPos pos, BlockState state, @org.jspecify.annotations.Nullable Player player) {
        if (level.isClientSide() || !IronPitonBlock.wallMounted(state)) return;
        Direction side = state.getValue(IronPitonBlock.FACING).getClockWise();
        for (Direction way : new Direction[]{side, side.getOpposite()}) {
            BlockPos neighbor = pos.relative(way);
            BlockState other = level.getBlockState(neighbor);
            if (!directLink(state, other, way)) continue;
            level.setBlock(neighbor, IronPitonBlock.withLine(other, way.getOpposite(), false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            BlockState current = level.getBlockState(pos);
            if (current.getBlock() instanceof IronPitonBlock)
                level.setBlock(pos, IronPitonBlock.withLine(current, way, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** Sneak-click an eye to disconnect an unoccupied direct link. */
    static boolean retrieveAdjacent(Level level, BlockPos pos, BlockState state, Player player) {
        Direction clockwise = state.getValue(IronPitonBlock.FACING).getClockWise();
        Vec3 look = player.getLookAngle();
        Direction preferred = look.x * clockwise.getStepX() + look.z * clockwise.getStepZ() >= 0 ? clockwise : clockwise.getOpposite();
        for (Direction way : new Direction[]{preferred, preferred.getOpposite()}) {
            BlockPos neighbor = pos.relative(way);
            if (!directLink(state, level.getBlockState(neighbor), way)) continue;
            if (level.isClientSide()) return true;
            if (RopeClip.usesAny(level, java.util.Set.of(pos, neighbor))
                    || level.players().stream().anyMatch(p -> holding(p) && (p.getBoundingBox().inflate(.2).intersects(new net.minecraft.world.phys.AABB(pos))
                    || p.getBoundingBox().inflate(.2).intersects(new net.minecraft.world.phys.AABB(neighbor))))
                    || holding(player)) {
                say(player, "message.agartha.climbing.occupied");
                return true;
            }
            level.setBlock(neighbor, IronPitonBlock.withLine(level.getBlockState(neighbor), way.getOpposite(), false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.setBlock(pos, IronPitonBlock.withLine(level.getBlockState(pos), way, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.playSound(null, pos, AgarthaSounds.cue("climb.unclip"), SoundSource.BLOCKS, 0.8F, 1F);
            return true;
        }
        return false;
    }

    /** All contiguous rope lengths in the clicked traverse. */
    static List<BlockPos> line(Level level, BlockPos start) {
        Direction facing = level.getBlockState(start).getValue(ExpeditionRopeBlock.SIDE).facing();
        Direction.Axis axis = facing.getClockWise().getAxis();
        List<BlockPos> line = new ArrayList<>();
        line.add(start);
        for (Direction way : new Direction[] {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE),
                Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE)}) {
            for (BlockPos pos = start.relative(way); level.isLoaded(pos) && matchesLine(level.getBlockState(pos), facing); pos = pos.relative(way)) line.add(pos);
        }
        return line;
    }

    /** Continue a traverse from either endpoint to another piton while holding or clicking its rope. */
    public static boolean extendFromLine(Level level, BlockPos start, Player player, ItemStack stack) {
        BlockState rope = level.getBlockState(start);
        if (!isTraverse(rope)) return false;
        Direction facing = rope.getValue(ExpeditionRopeBlock.SIDE).facing();
        Direction clockwise = facing.getClockWise();
        Vec3 look = player.getLookAngle();
        Direction preferred = look.x * clockwise.getStepX() + look.z * clockwise.getStepZ() >= 0
                ? clockwise : clockwise.getOpposite();
        for (Direction way : new Direction[]{preferred, preferred.getOpposite()}) {
            BlockPos edge = start;
            while (matchesLine(level.getBlockState(edge.relative(way)), facing)) edge = edge.relative(way);
            BlockPos anchor = edge.relative(way);
            if (alignedPiton(level.getBlockState(anchor), facing) && endpoint(level, anchor, way, facing) > 0) {
                return stretch(level, anchor, way, facing, player, stack);
            }
        }
        return say(player, "message.agartha.traverse.no_end", Math.min(MAX_SPAN, IronPitonBlock.ropeCapacity(level, start) / 2));
    }

    /** Takes the whole traverse through {@code start} down into the player's inventory, all but
     *  {@code start} itself when {@code keepStart} (a length the player is breaking drops as usual). */
    public static void reelIn(Level level, BlockPos start, Player player, boolean keepStart) {
        if (level.isClientSide() || !isTraverse(level.getBlockState(start))) return;
        List<BlockPos> line = line(level, start);
        int count = 0;
        for (BlockPos pos : line) {
            if (keepStart && pos.equals(start)) continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            count++;
        }
        if (!player.getAbilities().instabuild) {
            while (count > 0) {
                ItemStack coil = new ItemStack(Climbing.ropeItem(), Math.min(count, 64));
                count -= coil.getCount();
                player.getInventory().placeItemBackInInventory(coil);
            }
        }
        level.playSound(null, start, AgarthaSounds.cue("climb.unclip"), SoundSource.BLOCKS, 0.8F, 1F);
    }

    /** Hanging from a traverse: the rope at head height, off the ground, not letting go (sneak),
     *  strength left. */
    public static boolean holding(Player player) {
        if (player.onGround() || player.isShiftKeyDown() || player.getAbilities().flying || player.isPassenger()
                || !Climbing.hasStamina(player)) return false;
        // In a column of hanging rope (where a vertical rope crosses the traverse): climbed like rope.
        if (Climbing.onRope(player)) return false;
        Level level = player.level();
        BlockPos head = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
        return holdsLine(level.getBlockState(head)) || holdsLine(level.getBlockState(head.above()))
                && player.getEyeY() > head.getY() + 0.6;
    }

    /** Before moving: hanging from a traverse, the fall is stopped and the hands move only so fast. */
    public static void hold(Player player) {
        if (!player.onGround() && !Climbing.onRope(player) && Climbing.holdsJump(player) && Climbing.hasStamina(player)
                && !player.getAbilities().flying && ropeAbove(player)) {
            // Rope going up just above the head (a junction's, or any hanging rope in reach): jump
            // pulls up onto it, until the feet are on it and it is climbed like rope.
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(Math.clamp(v.x, -HAND_SPEED, HAND_SPEED), 0.2, Math.clamp(v.z, -HAND_SPEED, HAND_SPEED));
            // Grabbing rope overhead out of a fall still hurts, as on rope or a wall.
            Climbing.catchFall(player);
            player.resetFallDistance();
            return;
        }
        if (!holding(player)) return;
        Vec3 v = player.getDeltaMovement();
        double x = Math.clamp(v.x, -HAND_SPEED, HAND_SPEED), z = Math.clamp(v.z, -HAND_SPEED, HAND_SPEED);
        player.setDeltaMovement(x, 0.0, z);
        Climbing.catchFall(player);
        player.resetFallDistance();
    }

    private static boolean say(Player player, String key, Object... args) {
        if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.translatable(key, args));
        return false;
    }
}
