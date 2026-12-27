package dev.agartha.climbing;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hanging length of expedition rope. It hangs from a block's underside, an {@link IronPitonBlock}
 * or more rope, and it is climbable (tag {@code minecraft:climbable}): jump to climb, sneak to hold,
 * sneak to slide ({@link Climbing}). Used with more rope, it pays
 * out from its bottom end. Broken by a player, the rope below is reeled in with it; retrieved from
 * below, the whole rope comes down and its anchor stays. Stretched sideways between pitons it is
 * a {@link Traverse} ({@link #TRAVERSE}), hung from rather than climbed.
 */
public class ExpeditionRopeBlock extends Block {
    public static final MapCodec<ExpeditionRopeBlock> CODEC = simpleCodec(ExpeditionRopeBlock::new);
    /** True on the last length, which is drawn with a knot. */
    public static final BooleanProperty BOTTOM = BlockStateProperties.BOTTOM;
    /** Which piton the rope runs through (it hangs a pixel toward that piton's wall, in line with
     *  the eye), or {@code none} under a plain underside. Passed down the rope. */
    public static final EnumProperty<Side> SIDE = EnumProperty.create("side", Side.class);
    /** Stretched sideways along a wall between two pitons ({@link Traverse}); SIDE is then the pitons' facing. */
    public static final BooleanProperty TRAVERSE = BooleanProperty.create("traverse");
    /** Sideways through the eyes of north-facing pitons (wall to the south), along x. */
    private static final VoxelShape SIDEWAY_SHAPE = Block.box(0.0, 4.0, 4.0, 16.0, 13.0, 13.0);
    private static final Map<Direction, VoxelShape> SIDEWAYS = Map.of(
            Direction.NORTH, SIDEWAY_SHAPE, Direction.SOUTH, SIDEWAY_SHAPE,
            Direction.EAST, SIDEWAY_SHAPE, Direction.WEST, SIDEWAY_SHAPE);
    private static final VoxelShape CENTRE = Block.box(4.0, 0.0, 4.0, 12.0, 16.0, 12.0);
    /** Through the eye of a north-facing piton (wall to the south). */
    private static final VoxelShape THREADED_SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 16.0, 13.0);
    private static final Map<Direction, VoxelShape> THREADED = Map.of(
            Direction.NORTH, THREADED_SHAPE, Direction.SOUTH, THREADED_SHAPE,
            Direction.EAST, THREADED_SHAPE, Direction.WEST, THREADED_SHAPE);

    public enum Side implements StringRepresentable {
        NONE("none", null), NORTH("north", Direction.NORTH), EAST("east", Direction.EAST),
        SOUTH("south", Direction.SOUTH), WEST("west", Direction.WEST);

        private final String name;
        private final Direction facing;

        Side(String name, Direction facing) {
            this.name = name;
            this.facing = facing;
        }

        public Direction facing() {
            return facing == null ? Direction.NORTH : facing;
        }

        public static Side of(Direction facing) {
            for (Side side : values()) if (side.facing == facing) return side;
            return NONE;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public ExpeditionRopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BOTTOM, true).setValue(SIDE, Side.NONE).setValue(TRAVERSE, false));
    }

    @Override
    public MapCodec<ExpeditionRopeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BOTTOM, SIDE, TRAVERSE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Side side = state.getValue(SIDE);
        if (state.getValue(TRAVERSE)) return SIDEWAYS.get(side.facing());
        return side == Side.NONE ? CENTRE : THREADED.get(side.facing);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(TRAVERSE)) {
            // Held at both ends: more of the traverse or a piton, either way along it.
            Direction along = state.getValue(SIDE).facing().getClockWise();
            return holdsTraverse(level.getBlockState(pos.relative(along)), state.getValue(SIDE).facing())
                    && holdsTraverse(level.getBlockState(pos.relative(along.getOpposite())), state.getValue(SIDE).facing());
        }
        return Climbing.canHoldRope(level, pos.above()) || IronPitonBlock.floorFacing(level, pos) != null;
    }

    /** The side the length at {@code pos} hangs toward: from what is above it, or over the edge from a
     *  floor piton (toward the face it hangs down). */
    static Side sideAt(BlockGetter level, BlockPos pos) {
        Side side = sideBelow(level.getBlockState(pos.above()));
        if (side == Side.NONE && level instanceof LevelReader reader) {
            Direction over = IronPitonBlock.floorFacing(reader, pos);
            if (over != null) return Side.of(over);
        }
        return side;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && !oldState.is(this)) IronPitonBlock.refreshFloor(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        IronPitonBlock.refreshFloor(server, pos);
    }

    private static boolean holdsTraverse(BlockState state, Direction facing) {
        return Traverse.matchesLine(state, facing) || Traverse.alignedPiton(state, facing);
    }

    /** Hanging rope is climbed like a ladder; a traverse is hung from instead ({@link Traverse}). */
    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, net.minecraft.world.entity.LivingEntity entity) {
        return !state.getValue(TRAVERSE);
    }

    /** Only an anchor can take a fixed length's place without breaking the line. */
    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.item.context.BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof IronPitonItem;
    }

    /** The side a length hanging below {@code above} takes: its piton's, or the rope's above it. */
    static Side sideBelow(BlockState above) {
        if (above.getBlock() instanceof IronPitonBlock) return above.getValue(IronPitonBlock.CEILING) ? Side.NONE : Side.of(above.getValue(IronPitonBlock.FACING));
        if (above.getBlock() instanceof ExpeditionRopeBlock) return above.getValue(SIDE);
        return Side.NONE;
    }

    /** The rope runs on into more rope, or into the eye of a piton set under it (the next pitch): no end knot. */
    private boolean continuesInto(BlockState below) {
        return Climbing.verticalRope(below) || below.getBlock() instanceof IronPitonBlock && IronPitonBlock.wallMounted(below);
    }

    /** The state for a new length at {@code pos}. */
    public BlockState stateAt(BlockGetter level, BlockPos pos) {
        return defaultBlockState().setValue(SIDE, sideAt(level, pos))
                .setValue(BOTTOM, !continuesInto(level.getBlockState(pos.below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(TRAVERSE)) return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
        if (direction == Direction.UP) {
            if (!state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
            return state.setValue(SIDE, sideAt(level, pos));
        }
        if (direction == Direction.DOWN) return state.setValue(BOTTOM, !continuesInto(neighbourState));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return stateAt(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        // Let the piton item handle timed insertion without reeling in the pitch.
        if (stack.getItem() instanceof IronPitonItem) return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!stack.is(asItem())) return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        InteractionResult result = state.getValue(TRAVERSE)
                ? (Traverse.extendFromLine(level, pos, player, stack) ? InteractionResult.SUCCESS : InteractionResult.FAIL)
                : extend(level, pos, player, stack);
        return result.consumesAction() ? net.minecraft.world.ItemInteractionResult.SUCCESS : net.minecraft.world.ItemInteractionResult.FAIL;
    }

    static InteractionResult extend(Level level, BlockPos pos, Player player, ItemStack stack) {
        BlockPos end = pos;
        while (Climbing.verticalRope(level.getBlockState(end.below()))) end = end.below();
        return Climbing.payOut(level, end.below(), player, stack, Climbing.MAX_PAY_OUT)
                ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /** Right-click retrieves an unoccupied fixed line. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        // Leave placement and extension to the held gear, including the offhand.
        if (player.getMainHandItem().getItem() instanceof IronPitonItem
                || player.getOffhandItem().getItem() instanceof IronPitonItem
                || player.getMainHandItem().is(Climbing.ropeItem())
                || player.getOffhandItem().is(Climbing.ropeItem())) return InteractionResult.PASS;
        return Climbing.retrieve(level, pos, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (state.getValue(TRAVERSE)) Traverse.reelIn(level, pos, player, true);
        else Climbing.reelIn(level, pos.below(), player);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
