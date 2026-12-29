package dev.agartha.climbing;

import dev.agartha.registry.AgarthaSounds;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * An iron piton hammered into a wall: an anchor for {@link ExpeditionRopeBlock}, which runs through
 * its eye. Use rope on it to pay the rope out straight down the wall, as far as the coil and the drop allow. {@link #FACING}
 * points away from the wall it is driven into. Set on top of a block instead ({@link #FLOOR}), for
 * going down from a ledge, it stands in the ground and {@link #FACING} points toward the drop: the
 * rope runs over the edge and hangs down the face from the block below the one in front.
 */
public class IronPitonBlock extends Block {
    public static final MapCodec<IronPitonBlock> CODEC = simpleCodec(IronPitonBlock::new);
    public static final int MAX_WEAR = 3;
    public static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, MAX_WEAR);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Rope runs through the eye (drawn threaded and knotted). */
    public static final BooleanProperty ROPED = BooleanProperty.create("roped");
    /** Rope comes down into the eye from above (the end of the pitch over this one): with ROPED too it
     *  runs straight through, unknotted; alone it is tied off under the eye. */
    public static final BooleanProperty THROUGH = BooleanProperty.create("through");
    /** A traverse runs sideways through the eye ({@link Traverse}). */
    public static final BooleanProperty LINED = BooleanProperty.create("lined");
    /** Which side of the eye has rope, including a direct link between adjacent pitons. */
    public static final BooleanProperty LINE_CW = BooleanProperty.create("line_cw");
    public static final BooleanProperty LINE_CCW = BooleanProperty.create("line_ccw");
    /** A wall piton's eye turned a quarter turn, for a rope run sideways ({@link Traverse}) rather than
     *  hung down: clicked to turn it, with no rope in it. */
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    /** Set on top of a block (for going down from a ledge), not in a wall. On a floor piton THROUGH
     *  means a length of rope tied into its eye (to clip into where there is no drop in front). */
    public static final BooleanProperty FLOOR = BooleanProperty.create("floor");
    /** Screwed into a sturdy underside, with its eye hanging beneath the ceiling. */
    public static final BooleanProperty CEILING = BooleanProperty.create("ceiling");

    /** The paid length inside this eye survives changes to the neighboring connections. */
    public enum Strand implements net.minecraft.util.StringRepresentable {
        NONE, VERTICAL, TRAVERSE;

        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final EnumProperty<Strand> STRAND =
            EnumProperty.create("strand", Strand.class);

    public static boolean wallMounted(BlockState state) {
        return !state.getValue(FLOOR) && !state.getValue(CEILING);
    }

    /** A wall piton above this one has rope hanging from its eye: a rope set through its eye
     *  threads straight down into this one (the join). */
    private static boolean joinsUp(BlockState above, Direction facing) {
        return above.getBlock() instanceof IronPitonBlock && wallMounted(above)
                && above.getValue(FACING) == facing && above.getValue(ROPED);
    }

    /** A wall piton below this one has rope through its eye: the rope from this one's eye
     *  threads straight down into it (the join). */
    private static boolean joinsDown(BlockState below, Direction facing) {
        return below.getBlock() instanceof IronPitonBlock && wallMounted(below)
                && below.getValue(FACING) == facing && below.getValue(THROUGH);
    }

    private static boolean tiedLength(BlockState state) {
        return !wallMounted(state) && state.getValue(THROUGH);
    }

    /** Rope set in the eye, any way: hanging below, coming down from above or running sideways. */
    public static boolean hasRope(BlockState state) {
        return state.getValue(STRAND) != Strand.NONE || state.getValue(ROPED) || state.getValue(THROUGH) || state.getValue(LINED);
    }
    /** How far from the body a piton can be set: only blocks touching it or right beside it (half a
     *  block), not the usual building reach. */
    public static final double REACH = 0.5;
    /** Spike and horizontal eye, facing north (driven into the wall on the south). */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(
            Shapes.or(Block.box(6.0, 7.0, 6.0, 10.0, 10.0, 11.0), Block.box(7.0, 7.0, 11.0, 9.0, 10.0, 16.0)));
    private static final VoxelShape FLOOR_SHAPE = Block.box(6.0, 0.0, 6.0, 10.0, 10.0, 10.0);
    private static final VoxelShape CEILING_SHAPE = Block.box(6.0, 6.0, 6.0, 10.0, 16.0, 10.0);

    public IronPitonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STRAND, Strand.NONE).setValue(WEAR, 0).setValue(FACING, Direction.NORTH).setValue(ROPED, false).setValue(THROUGH, false).setValue(LINED, false).setValue(LINE_CW, false).setValue(LINE_CCW, false).setValue(FLOOR, false).setValue(CEILING, false).setValue(TURNED, false));
    }

    @Override
    public MapCodec<IronPitonBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STRAND, WEAR, FACING, ROPED, THROUGH, LINED, LINE_CW, LINE_CCW, FLOOR, CEILING, TURNED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(CEILING) ? CEILING_SHAPE : state.getValue(FLOOR) ? FLOOR_SHAPE : SHAPES.get(state.getValue(FACING));
    }

    public static BlockPos supportPos(BlockState state, BlockPos pos) {
        if (state.getValue(FLOOR)) return pos.below();
        if (state.getValue(CEILING)) return pos.above();
        return pos.relative(state.getValue(FACING).getOpposite());
    }

    /** Material of the supporting block sets the maximum new rope pitch.
     *  3 soft (snow, dirt, sand, ...), 4 ice, 6 cobblestone, 10 blue ice, 12 deepslate and above,
     *  {@link Climbing#MAX_PITCH} everything else. */
    public static int supportCapacity(BlockState support) {
        if (support.is(Blocks.SNOW_BLOCK) || support.is(Blocks.DIRT) || support.is(Blocks.GRASS_BLOCK)
                || support.is(Blocks.COARSE_DIRT) || support.is(Blocks.SAND) || support.is(Blocks.GRAVEL)) return 3;
        if (support.is(Blocks.ICE) || support.is(Blocks.FROSTED_ICE)) return 4;
        if (support.is(Blocks.COBBLESTONE) || support.is(Blocks.MOSSY_COBBLESTONE)) return 6;
        if (support.is(Blocks.BLUE_ICE)) return 10;
        if (support.is(Blocks.DEEPSLATE) || support.is(Blocks.COBBLED_DEEPSLATE)
                || support.is(Blocks.OBSIDIAN) || support.is(Blocks.BEDROCK)) return 12;
        return Climbing.MAX_PITCH;
    }

    /** The original material rating remains the basis for fall strength and screw-in sound. */
    public static int supportStrengthRating(BlockState support) {
        return switch (supportCapacity(support)) {
            case 3 -> 12;
            case 4 -> 16;
            case 6 -> 24;
            case 10 -> 40;
            case 12 -> 48;
            default -> 32;
        };
    }

    /** Pitons use shorter pitches; a bare sturdy underside keeps its original rope capacity. */
    public static int ropeCapacity(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof IronPitonBlock
                ? supportCapacity(level.getBlockState(supportPos(state, pos)))
                : supportStrengthRating(state);
    }

    /** Gameplay shock-load limit, retaining the existing material strength despite shorter pitches. */
    public static double shockLimit(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        int wear = state.getBlock() instanceof IronPitonBlock ? state.getValue(WEAR) : 0;
        BlockState support = state.getBlock() instanceof IronPitonBlock
                ? level.getBlockState(supportPos(state, pos)) : state;
        return (4.0 + supportStrengthRating(support) * 0.4) * 0.65 * (1 - 0.12 * wear);
    }

    public static boolean lineOn(BlockState state, Direction side) {
        if (!(state.getBlock() instanceof IronPitonBlock) || !wallMounted(state)) return false;
        Direction clockwise = state.getValue(FACING).getClockWise();
        if (side == clockwise) return state.getValue(LINE_CW);
        if (side == clockwise.getOpposite()) return state.getValue(LINE_CCW);
        return false;
    }

    public static BlockState withLine(BlockState state, Direction side, boolean connected) {
        Direction clockwise = state.getValue(FACING).getClockWise();
        if (side != clockwise && side != clockwise.getOpposite()) return state;
        BlockState result = state.setValue(side == clockwise ? LINE_CW : LINE_CCW, connected);
        return result.setValue(LINED, result.getValue(LINE_CW) || result.getValue(LINE_CCW));
    }

    static BlockState refreshLines(BlockState state, LevelReader level, BlockPos pos) {
        Direction side = state.getValue(FACING).getClockWise();
        for (Direction way : new Direction[]{side, side.getOpposite()}) {
            BlockState adjacent = level.getBlockState(pos.relative(way));
            boolean connected = Traverse.matchesLine(adjacent, state.getValue(FACING))
                    || Traverse.directLink(state, adjacent, way);
            state = withLine(state, way, connected);
        }
        return state;
    }

    /** Where the rope from this piton starts hanging: under its eye, or for a floor piton over the
     *  edge, below the block in front. */
    public static BlockPos ropeTop(BlockState state, BlockPos pos) {
        return state.getValue(FLOOR) ? pos.relative(state.getValue(FACING)).below() : pos.below();
    }

    /** The facing of the floor piton whose rope hangs over the edge into {@code ropePos} (the piton
     *  is up one and beside it, facing it), or null. */
    public static @Nullable Direction floorFacing(LevelReader level, BlockPos ropePos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState state = level.getBlockState(ropePos.above().relative(direction.getOpposite()));
            if (state.getBlock() instanceof IronPitonBlock && state.getValue(FLOOR) && state.getValue(FACING) == direction) {
                return direction;
            }
        }
        return null;
    }

    /** Rope came or went over the edge at {@code ropePos}: the floor piton it hangs from shows it. */
    public static void refreshFloor(Level level, BlockPos ropePos) {
        Direction facing = floorFacing(level, ropePos);
        if (facing == null) return;
        BlockPos piton = ropePos.above().relative(facing.getOpposite());
        BlockState state = level.getBlockState(piton), rope = level.getBlockState(ropePos);
        boolean roped = rope.getBlock() instanceof ExpeditionRopeBlock && !Traverse.isTraverse(rope);
        if (state.getValue(ROPED) != roped) level.setBlock(piton, state.setValue(ROPED, roped), Block.UPDATE_CLIENTS);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(FLOOR)) return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        if (state.getValue(CEILING)) return level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN);
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (state.getValue(FLOOR)) {
            // Its rope is over the edge, not beside it: kept by refreshFloor.
            return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
        }
        if (state.getValue(CEILING)) {
            if (direction == Direction.UP && !state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
            // The rope hangs straight down. THROUGH records a paid-for tied length, not a rope above.
            if (direction == Direction.DOWN) return state.setValue(ROPED, Climbing.verticalRope(neighbourState));
            return state;
        }
        if (direction.getOpposite() == state.getValue(FACING) && !state.canSurvive(level, pos)) {
            return remainingRope(state, level, pos);
        }
        if (direction == Direction.DOWN) return state.setValue(ROPED,
                neighbourState.getBlock() instanceof ExpeditionRopeBlock && !Traverse.isTraverse(neighbourState)
                        || joinsDown(neighbourState, state.getValue(FACING)));
        if (direction == Direction.UP) return state.setValue(THROUGH,
                neighbourState.getBlock() instanceof ExpeditionRopeBlock && !Traverse.isTraverse(neighbourState)
                        || joinsUp(neighbourState, state.getValue(FACING)));
        if (direction.getAxis() == state.getValue(FACING).getClockWise().getAxis()) {
            return refreshLines(state, level, pos);
        }
        return state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        if (player != null && !player.getAbilities().instabuild && !withinReach(player, pos)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.agartha.piton.too_far"));
            }
            return null;
        }
        BlockState replacing = context.getLevel().getBlockState(pos);
        if (replacing.is(Climbing.ropeBlock())) {
            boolean traverse = Traverse.isTraverse(replacing);
            var side = replacing.getValue(ExpeditionRopeBlock.SIDE);
            if (side != ExpeditionRopeBlock.Side.NONE) {
                BlockState state = wallPlacement(context, pos, side.facing(), traverse);
                if (state != null) return state.setValue(STRAND, traverse ? Strand.TRAVERSE : Strand.VERTICAL);
                if (traverse) return null; // must preserve the horizontal rope's aligned wall
            }
            // A centered vertical rope can be threaded into the first neighboring sturdy wall.
            for (Direction direction : context.getNearestLookingDirections()) {
                if (!direction.getAxis().isHorizontal()) continue;
                BlockState state = wallPlacement(context, pos, direction.getOpposite(), traverse);
                if (state != null) return state.setValue(STRAND, Strand.VERTICAL);
            }
            return null;
        }
        if (context.getClickedFace() == Direction.DOWN) {
            BlockState state = defaultBlockState().setValue(CEILING, true)
                    .setValue(FACING, context.getHorizontalDirection())
                    .setValue(ROPED, Climbing.verticalRope(context.getLevel().getBlockState(pos.below())));
            return state.canSurvive(context.getLevel(), pos) ? state : null;
        }
        if (context.getClickedFace() == Direction.UP) {
            // On top of a block, for going down: facing the way the climber looks, toward the drop.
            Direction toward = context.getHorizontalDirection();
            BlockState over = context.getLevel().getBlockState(pos.relative(toward).below());
            BlockState state = defaultBlockState().setValue(FLOOR, true).setValue(FACING, toward)
                    .setValue(ROPED, over.getBlock() instanceof ExpeditionRopeBlock && !Traverse.isTraverse(over));
            if (state.canSurvive(context.getLevel(), pos)) return state;
        }
        // A clicked horizontal support determines the actual wall rather than a nearby corner.
        if (context.getClickedFace().getAxis().isHorizontal()) {
            BlockState state = wallPlacement(context, pos, context.getClickedFace(), false);
            if (state != null) return state;
        }
        for (Direction direction : context.getNearestLookingDirections()) {
            if (!direction.getAxis().isHorizontal()) continue;
            BlockState state = wallPlacement(context, pos, direction.getOpposite(), false);
            if (state != null) return state;
        }
        return null;
    }

    private BlockState wallPlacement(BlockPlaceContext context, BlockPos pos, Direction facing, boolean traverse) {
        BlockState above = context.getLevel().getBlockState(pos.above());
        BlockState state = defaultBlockState().setValue(FACING, facing)
                .setValue(THROUGH, Climbing.verticalRope(above) || joinsUp(above, facing))
                .setValue(ROPED, Climbing.verticalRope(context.getLevel().getBlockState(pos.below())))
                .setValue(TURNED, traverse);
        state = refreshLines(state, context.getLevel(), pos);
        if (traverse) {
            Direction along = facing.getClockWise();
            for (Direction way : new Direction[]{along, along.getOpposite()}) {
                if (Traverse.alignedPiton(context.getLevel().getBlockState(pos.relative(way)), facing)) state = withLine(state, way, true);
            }
        }
        if (state.getValue(LINED)) state = state.setValue(TURNED, true);
        return state.canSurvive(context.getLevel(), pos) ? state : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide() || !wallMounted(state) || !Traverse.isTraverse(oldState)) return;
        Direction clockwise = state.getValue(FACING).getClockWise();
        for (Direction way : new Direction[]{clockwise, clockwise.getOpposite()}) {
            BlockPos neighbor = pos.relative(way);
            BlockState adjacent = level.getBlockState(neighbor);
            if (!Traverse.alignedPiton(adjacent, state.getValue(FACING))) continue;
            int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(neighbor, withLine(adjacent, way.getOpposite(), true).setValue(TURNED, true), quiet);
            level.setBlock(pos, withLine(level.getBlockState(pos), way, true), quiet);
        }
    }

    /** Whether {@code pos} is within arm's reach ({@link #REACH}) of the player's body. */
    public static boolean withinReach(Player player, BlockPos pos) {
        return player.getBoundingBox().inflate(REACH).intersects(new net.minecraft.world.phys.AABB(pos));
    }

    /** Clipped in, rope used on a piton not on the rope yet: clips the rope through it (sneaking or
     *  not: the rope item calls this too, as sneaking skips the block). Whether it did. */
    public static boolean clipThrough(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockState(pos).getBlock() instanceof IronPitonBlock) || !RopeClip.canClipThrough(player, pos)) return false;
        if (player instanceof net.minecraft.server.level.ServerPlayer server) {
            RopeClip.pitonPlaced(server, pos);
            level.playSound(null, pos, AgarthaSounds.cue("climb.clip"), net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1F);
        }
        return true;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Climbing.ropeItem())) {
            // Rope in the other hand (an ice axe in this one, to hang on): leave the click to the
            // rope instead of turning the piton.
            InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            return player.getItemInHand(other).is(Climbing.ropeItem()) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        return useRope(stack, state, level, pos, player, hit.getDirection());
    }

    /** Use the same interaction when sneaking skips the block's normal item-use hook. */
    public static InteractionResult useRope(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, Direction clickedFace) {
        // Attach the personal lead and thread a previously empty eye with the same click.
        // Clipping into an already roped anchor leaves the existing line alone.
        boolean clipped = clipThrough(level, pos, player);
        // Clipping into a piton that already has rope in it only attaches the lead: the existing line
        // is not extended (a second click, now on the rope, pays out).
        if (clipped && (stack.isEmpty() || hasRope(state))) return InteractionResult.SUCCESS;
        // Turned: stretch a traverse along the wall to the next piton (one each way at a junction),
        // then, with every side done, pay out downward. Upright: pay out downward (a floor piton:
        // over the edge).
        Direction along = !wallMounted(state) || !state.getValue(TURNED) || clickedFace == Direction.DOWN ? null
                : Traverse.sideways(level, pos, state.getValue(FACING), player);
        if (along != null) {
            return Traverse.stretch(level, pos, along, state.getValue(FACING), player, stack) || clipped
                    ? InteractionResult.SUCCESS : InteractionResult.FAIL;
        }
        BlockPos end = ropeTop(state, pos);
        BlockState below = level.getBlockState(end);
        boolean joinBelow = wallMounted(state) && below.getBlock() instanceof IronPitonBlock && wallMounted(below)
                && below.getValue(FACING) == state.getValue(FACING) && !hasRope(below);
        if (joinBelow) {
            // A piton right under the eye: the rope ties into its eye, and that length's place
            // is the piton itself, so the pay-out continues beneath it. Only mark the join after
            // a length was actually placed; a blocked or exhausted pitch must leave both empty.
            end = end.below();
        }
        boolean noDrop = (state.getValue(FLOOR) || state.getValue(CEILING)) && !Climbing.ropeOpen(below);
        if (noDrop && !below.is(Climbing.ropeBlock())) {
            // No drop in front: a length is tied into the eye, so there is rope to clip into.
            if (state.getValue(THROUGH)) return InteractionResult.PASS;
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(THROUGH, true), Block.UPDATE_ALL);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, AgarthaSounds.cue("climb.rope_tie"), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1F);
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.agartha.piton.tied"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        while (Climbing.verticalRope(level.getBlockState(end))) end = end.below();
        boolean paid = Climbing.payOut(level, end, player, stack, Climbing.MAX_PAY_OUT);
        if (paid && joinBelow && !level.isClientSide()) {
            BlockPos lower = ropeTop(state, pos);
            level.setBlock(lower, level.getBlockState(lower).setValue(THROUGH, true), Block.UPDATE_ALL);
        }
        return paid || clipped ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** Clicked: a wall piton with no rope in it turns its eye a quarter turn (rope hung down, or run
     *  sideways along the wall). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.getMainHandItem().getItem() instanceof IronPitonItem
                || player.getOffhandItem().getItem() instanceof IronPitonItem) return InteractionResult.PASS;
        if (state.getValue(CEILING)) return InteractionResult.PASS;
        if (wallMounted(state) && player.isShiftKeyDown() && Traverse.retrieveAdjacent(level, pos, state, player))
            return InteractionResult.SUCCESS;
        if (state.getValue(FLOOR)) {
            // A floor piton turns toward another edge, while no rope is in it.
            if (state.getValue(ROPED) || state.getValue(THROUGH)) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.agartha.piton.turn_roped"));
                }
                return InteractionResult.SUCCESS;
            }
            if (!level.isClientSide()) {
                Direction facing = state.getValue(FACING).getClockWise();
                BlockPos over = pos.relative(facing).below();
                BlockState rope = level.getBlockState(over);
                level.setBlock(pos, state.setValue(FACING, facing).setValue(ROPED,
                        rope.getBlock() instanceof ExpeditionRopeBlock && !Traverse.isTraverse(rope)), Block.UPDATE_ALL);
                level.playSound(null, pos, AgarthaSounds.cue("climb.piton_turn"), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1F);
            }
            return InteractionResult.SUCCESS;
        }
        // A wall piton turns with a vertical rope in it (a junction), not with a traverse through it.
        if (state.getValue(LINED)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.agartha.piton.turn_roped"));
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            boolean turned = !state.getValue(TURNED);
            level.setBlock(pos, state.setValue(TURNED, turned), Block.UPDATE_ALL);
            level.playSound(null, pos, AgarthaSounds.cue("climb.piton_turn"), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, turned ? 1.2F : 1.0F);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        turned ? "message.agartha.piton.turned_sideways" : "message.agartha.piton.turned_down"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Preserve the original axis only while the strand can still stand without this eye.
        Strand keep = remainingRope(state, level, pos).isAir() ? Strand.NONE : state.getValue(STRAND);
        if (keep != Strand.VERTICAL) Climbing.reelIn(level, ropeTop(state, pos), player);
        if (tiedLength(state) && !level.isClientSide() && !player.getAbilities().instabuild) {
            // The length tied into the eye comes back.
            ItemStack length = new ItemStack(Climbing.ropeItem());
            if (!player.getInventory().add(length)) player.drop(length, false);
        }
        if (wallMounted(state) && keep != Strand.TRAVERSE) {
            Traverse.detachAdjacent(level, pos, state, player);
            Direction along = state.getValue(FACING).getClockWise();
            Traverse.reelIn(level, pos.relative(along), player, false);
            Traverse.reelIn(level, pos.relative(along.getOpposite()), player, false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static BlockState remainingRope(BlockState state, LevelReader level, BlockPos pos) {
        BlockState strand = switch (state.getValue(STRAND)) {
            case NONE -> Blocks.AIR.defaultBlockState();
            case VERTICAL -> ((ExpeditionRopeBlock) Climbing.ropeBlock()).stateAt(level, pos);
            case TRAVERSE -> Traverse.strand(state.getValue(FACING));
        };
        return strand.canSurvive(level, pos) ? strand : Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            ItemStack tool, boolean harvest, net.minecraft.world.level.material.FluidState fluid) {
        if (state.getValue(STRAND) == Strand.NONE) {
            return super.onDestroyedByPlayer(state, level, pos, player, tool, harvest, fluid);
        }
        BlockState rope = remainingRope(state, level, pos);
        if (!level.setBlock(pos, rope, level.isClientSide() ? 11 : Block.UPDATE_ALL)) return false;
        if (rope.isAir() && !level.isClientSide() && !player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(new ItemStack(Climbing.ropeItem()));
        }
        return true;
    }

    /** A floor piton gone some other way (its ground mined out): the rope over the edge drops. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (wallMounted(state) && state.getValue(STRAND) != Strand.TRAVERSE) Traverse.detachAdjacent(level, pos, state, null);
        if (!state.getValue(FLOOR)) return;
        BlockPos top = ropeTop(state, pos);
        BlockState rope = level.getBlockState(top);
        if (rope.getBlock() instanceof ExpeditionRopeBlock && !rope.canSurvive(level, top)) {
            level.setBlock(top, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** With rope through its eye it is climbed past like the rope. */
    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, net.minecraft.world.entity.LivingEntity entity) {
        return Climbing.isRope(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
