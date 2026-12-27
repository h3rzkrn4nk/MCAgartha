package dev.agartha.world.structure;

import dev.agartha.mill.MillPower;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import dev.agartha.compat.ValueInput;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/**
 * A waterwheel, nine blocks across, drawn round this one block: its axle. It turns while water stands or runs at its
 * foot and nothing solid is in its way, and drives the {@link dev.agartha.mill.MillShaftBlock shafts} on its axis.
 */
public final class MillWheelBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int LOOK_INTERVAL = 20;
    private static final VoxelShape AXLE_X = Block.box(0, 5, 5, 16, 11, 11);
    private static final VoxelShape AXLE_Z = Block.box(5, 5, 0, 11, 11, 16);

    public MillWheelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(MillPower.TURNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MillPower.TURNING);
    }

    /** Its axle lies along the shaft or wall it is set against, or else along the player's view. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        if (!state.is(now.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server) MillPower.tellPast(server, pos, state.getValue(FACING).getAxis());
    }

    /** Its block entity draws all of it; the block's own model is only the hub, for that. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != AgarthaMagic.MILL_WHEEL_ENTITY.get()) return null;
        return (BlockEntityTicker<T>) (BlockEntityTicker<Axle>) Axle::look;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? AXLE_X : AXLE_Z;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Axle(pos, state);
    }

    public static final class Axle extends BlockEntity {
        /** Saved by older versions, which drew the mill's shaft here instead of placing it. It becomes blocks on the next look. */
        private boolean hasShaft;

        public Axle(BlockPos pos, BlockState state) {
            super(AgarthaMagic.MILL_WHEEL_ENTITY.get(), pos, state);
        }

        private static void look(Level level, BlockPos pos, BlockState state, Axle wheel) {
            if (Math.floorMod(level.getGameTime() + pos.hashCode(), LOOK_INTERVAL) != 0) return;
            if (wheel.hasShaft && level instanceof net.minecraft.server.level.ServerLevel server && MillWheel.layShaft(server, pos, state)) {
                wheel.hasShaft = false;
                wheel.setChanged();
            }
            boolean turns = MillWheel.turns(level, pos, state);
            if (turns == state.getValue(MillPower.TURNING)) return;
            level.setBlock(pos, state.setValue(MillPower.TURNING, turns), Block.UPDATE_ALL);
            if (level instanceof net.minecraft.server.level.ServerLevel server) MillPower.tellPast(server, pos, state.getValue(FACING).getAxis());
        }

        @Override
        protected void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            ValueInput input = new ValueInput(tag, registries);
            hasShaft = input.getBooleanOr("has_shaft", false);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (hasShaft) tag.putBoolean("has_shaft", true);
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveCustomOnly(registries);
        }

        @Override
        public ClientboundBlockEntityDataPacket getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
