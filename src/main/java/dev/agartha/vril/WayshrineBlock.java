package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Vael Wayshrine (design §9). Dormant until a Kindling ritual relights it ({@link #LIT});
 * a lit shrine glows, holds a small Vril pocket ({@link VrilField}) and lets a player meditate
 * there, which cleanses one corruption stage and refills Vril. Using it (empty hand) opens its
 * dialog ({@link Wayshrines}): the Kindling checklist while dormant, meditation once lit.
 * Crouching at a lit shrine meditates without the dialog.
 */
public final class WayshrineBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Times this shrine has been kindled, for life: the loot table copies it onto the dropped
     *  item, so mining and replacing the shrine keeps the count. */
    public static final IntegerProperty KINDLINGS =
            IntegerProperty.create("kindlings", 0, VrilBalance.MAX_KINDLINGS_PER_SHRINE);
    /** This shrine's own Kindling limit, rolled once (1 to 5) the first time it is used; 0 until
     *  then. Copied onto the dropped item like {@link #KINDLINGS}. */
    public static final IntegerProperty LIMIT =
            IntegerProperty.create("limit", 0, VrilBalance.MAX_KINDLINGS_PER_SHRINE);

    public WayshrineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(KINDLINGS, 0).setValue(LIMIT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, KINDLINGS, LIMIT);
    }

    /** The shrine's state at {@code pos}, rolling its Kindling limit first if it has none yet. */
    public static BlockState rolled(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WayshrineBlock) || state.getValue(LIMIT) > 0 || level.isClientSide()) {
            return state;
        }
        int limit = VrilBalance.MIN_KINDLINGS_PER_SHRINE + level.getRandom().nextInt(
                VrilBalance.MAX_KINDLINGS_PER_SHRINE - VrilBalance.MIN_KINDLINGS_PER_SHRINE + 1);
        state = state.setValue(LIMIT, limit);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return state;
    }

    /** Kindlings the shrine in {@code state} has left (its limit must be rolled). */
    public static int kindlingsLeft(BlockState state) {
        return VrilBalance.kindlingsLeft(state.getValue(KINDLINGS), state.getValue(LIMIT));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        // A dormant shrine that has used every Kindling (kindled to the end before this block
        // existed) cracks into an Exhausted Wayshrine when used.
        if (!state.getValue(LIT) && Wayshrines.exhaust(serverPlayer.level(), pos, rolled(level, pos))) {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.agartha.wayshrine.exhausted_now"));
            return InteractionResult.SUCCESS_SERVER;
        }
        // Crouching at a lit shrine meditates at once; otherwise the shrine's dialog opens.
        if (state.getValue(LIT) && player.isShiftKeyDown()) {
            VrilEvents.startMeditation(serverPlayer, pos, false);
            return InteractionResult.SUCCESS_SERVER;
        }
        Wayshrines.sendStatus(serverPlayer, pos, true);
        return InteractionResult.SUCCESS_SERVER;
    }
}
