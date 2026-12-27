package dev.agartha.boss;

import dev.agartha.registry.AgarthaItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The empty chime frame at the heart of the Broken Ring. Hanging the Windcaller Chime in it (crafted from the
 * three parts hidden in the Castle in the Sky's chests) calls the Unsung Gale; see {@link SkyCastle#hang}.
 * Once hung, the chime stays: using the frame calls the Gale again after a lost fight, sneaking takes it down.
 */
public final class ChimeStandBlock extends Block {
    public static final BooleanProperty HUNG = BooleanProperty.create("hung");
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 2, 14),
            Block.box(2, 2, 7, 4, 22, 9), Block.box(12, 2, 7, 14, 22, 9), Block.box(2, 20, 7, 14, 22, 9));
    private static final VoxelShape COLLISION = Shapes.or(Block.box(2, 0, 2, 14, 2, 14),
            Block.box(2, 2, 7, 4, 16, 9), Block.box(12, 2, 7, 14, 16, 9));

    public ChimeStandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HUNG, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HUNG);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(AgarthaItems.WINDCALLER_CHIME.get()) || state.getValue(HUNG)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer serverPlayer) SkyCastle.hang(serverPlayer, pos, stack);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) SkyCastle.ring(serverPlayer, pos, state);
        return InteractionResult.SUCCESS;
    }
}
