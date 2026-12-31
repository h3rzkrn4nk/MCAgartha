package dev.agartha.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A copper pointer on a pivot, one of the three on the observation court of the Castle in the Sky. An empty hand turns
 * it an eighth clockwise, sneaking an eighth back. Where the three have to point is {@link SkyArchive}'s business.
 */
public final class SightingMarkerBlock extends Block {
    /** Eighths clockwise from south, as {@link MirrorHeadings} counts them. */
    public static final IntegerProperty HEADING = IntegerProperty.create("heading", 0, 7);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

    public SightingMarkerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEADING, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEADING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HEADING, (state.getValue(HEADING) + rotation.ordinal() * 2) % 8);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        int heading = state.getValue(HEADING);
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> state.setValue(HEADING, Math.floorMod(4 - heading, 8));
            case FRONT_BACK -> state.setValue(HEADING, Math.floorMod(-heading, 8));
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) SkyArchive.turn(serverPlayer, pos, state);
        return InteractionResult.SUCCESS;
    }
}
