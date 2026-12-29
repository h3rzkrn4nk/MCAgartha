package dev.agartha.world.structure;

import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/**
 * The High Archive's pendulum. This is only the top link of its chain: the block entity draws the chain, the copper
 * weight at its end and the lightning rod under that, swinging along {@link #AXIS}. Nothing below the link is solid.
 */
public final class PendulumBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Links in the chain, this block included. Below the last hang the weight and the rod. */
    public static final int LINKS = 28;
    /** How far the weight swings to each side, in blocks. The tower's stair leaves room for this and little more. */
    public static final double SWING = 2.6;
    /** What a pendulum of this length takes for a swing there and back: 10.7 seconds. */
    private static final int PERIOD = 214;
    private static final double WIDEST = Math.asin(SWING / (LINKS + 0.5));
    private static final VoxelShape LINK = Block.box(6.5, 0, 6.5, 9.5, 16, 9.5);

    public PendulumBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    /** In radians from the plumb line, after so many ticks. */
    public static float angle(long time, float partialTick) {
        return (float) (WIDEST * Math.sin((Math.floorMod(time, PERIOD) + partialTick) * Mth.TWO_PI / PERIOD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LINK;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Pivot(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide() || type != AgarthaMagic.PENDULUM_ENTITY.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Pivot>) (at, pos, block, pivot) -> {
            if (pivot.ticks++ % 20 == 0) dev.agartha.client.PendulumRenderer.keepDrawn(pivot);
        };
    }

    public static final class Pivot extends BlockEntity {
        /**
         * Counted on the client alone. The world's own clock is set anew by the server every second, a tick forward or
         * back, and the weight would jerk each time.
         */
        private long ticks;

        public Pivot(BlockPos pos, BlockState state) {
            super(AgarthaMagic.PENDULUM_ENTITY.get(), pos, state);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null && level.isClientSide()) dev.agartha.client.PendulumRenderer.forget(this);
        }

        public float angle(float partialTick) {
            return PendulumBlock.angle(ticks, partialTick);
        }
    }
}
