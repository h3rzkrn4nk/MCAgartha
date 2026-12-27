package dev.agartha.mill;

import com.mojang.serialization.MapCodec;
import dev.agartha.registry.AgarthaMills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An iron-bound timber shaft. In line with a turning waterwheel it turns too, and drives what stands on the line. */
public final class MillShaftBlock extends RotatedPillarBlock implements EntityBlock {
    public static final MapCodec<MillShaftBlock> CODEC = simpleCodec(MillShaftBlock::new);
    private static final VoxelShape X = Block.box(0, 5, 5, 16, 11, 11), Y = Block.box(5, 0, 5, 11, 16, 11), Z = Block.box(5, 5, 0, 11, 11, 16);

    public MillShaftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(MillPower.TURNING, false));
    }

    @Override
    public MapCodec<MillShaftBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MillPower.TURNING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    /** A turning shaft is drawn by its block entity. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(MillPower.TURNING) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction.getAxis() == state.getValue(AXIS)) ticks.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean turning = state.getValue(MillPower.TURNING), driven = MillPower.driven(level, pos, state.getValue(AXIS), turning);
        if (driven == turning) return;
        level.setBlock(pos, state.setValue(MillPower.TURNING, driven), Block.UPDATE_ALL);
        MillPower.tellPast(level, pos, state.getValue(AXIS));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        super.affectNeighborsAfterRemoval(state, level, pos, moved);
        MillPower.tellPast(level, pos, state.getValue(AXIS));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    /** Holds nothing; it is there to be drawn. */
    public static final class Entity extends BlockEntity {
        public Entity(BlockPos pos, BlockState state) {
            super(AgarthaMills.MILL_SHAFT_ENTITY.get(), pos, state);
        }
    }
}
