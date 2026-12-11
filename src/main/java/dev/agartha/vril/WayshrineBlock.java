package dev.agartha.vril;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
public class WayshrineBlock extends Block {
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

    /** Whether this shrine can be kindled without end (the creative-only Debug Wayshrine). */
    public boolean unlimited() {
        return false;
    }

    /** Which faction's shrine this is: the Wayshrine itself, or a Hollow Altar, Waystone or Star
     *  Lens, which share its states, limits and dialog. */
    public ShrineType shrineType() {
        return ShrineType.WAYSHRINE;
    }

    /** The kind of shrine in {@code state}, or null if it is no shrine. */
    public static @javax.annotation.Nullable ShrineType typeOf(BlockState state) {
        return state.getBlock() instanceof WayshrineBlock shrine ? shrine.shrineType() : null;
    }

    /** Whether the shrine in {@code state} never runs out of Kindlings. */
    public static boolean unlimited(BlockState state) {
        return state.getBlock() instanceof WayshrineBlock shrine && shrine.unlimited();
    }

    /** Whether the shrine in {@code state} has its Kindling limit yet. A shrine rolls its limit at
     *  its first Kindling, once per offered item ({@link #rollLimit}). */
    public static boolean limitRolled(BlockState state) {
        return state.getValue(LIMIT) > 0;
    }

    /** Rolls the Kindling limit of the shrine at {@code pos} if it has none yet, {@code rolls} times
     *  (one per offered item), keeping the best. Returns the shrine's state. */
    public static BlockState rollLimit(Level level, BlockPos pos, int rolls) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WayshrineBlock) || unlimited(state) || limitRolled(state)
                || level.isClientSide()) {
            return state;
        }
        int limit = VrilBalance.bestLimit(rolls, () -> VrilBalance.MIN_KINDLINGS_PER_SHRINE + level.getRandom().nextInt(
                VrilBalance.MAX_KINDLINGS_PER_SHRINE - VrilBalance.MIN_KINDLINGS_PER_SHRINE + 1));
        state = state.setValue(LIMIT, limit);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return state;
    }

    /** Kindlings the shrine in {@code state} has left; an unrolled shrine has at least one. */
    public static int kindlingsLeft(BlockState state) {
        if (unlimited(state)) return Integer.MAX_VALUE;
        if (!limitRolled(state)) return Math.max(1, VrilBalance.MAX_KINDLINGS_PER_SHRINE - state.getValue(KINDLINGS));
        return VrilBalance.kindlingsLeft(state.getValue(KINDLINGS), state.getValue(LIMIT));
    }

    /**
     * A focus with Gate prepared casts at a lit shrine instead of opening its dialog: the use
     * passes on to the focus, whose Touch then lands on this shrine.
     */
    @Override
    protected ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (state.getValue(LIT) && !player.isShiftKeyDown() && stack.is(dev.agartha.registry.AgarthaMagic.VRIL_FOCUS)) {
            var kind = dev.agartha.item.VrilFocusItem.kindOf(stack);
            if (kind != null && kind != dev.agartha.item.VrilFocusItem.Kind.GAUNTLET
                    && preparesGate(Spells.data(player).prepared(kind))) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    static boolean preparesGate(java.util.List<net.minecraft.resources.ResourceLocation> prepared) {
        return prepared.size() >= 2 && prepared.get(1).getPath().equals("gate")
                && prepared.get(1).getNamespace().equals(dev.agartha.Agartha.MOD_ID);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        // A dormant shrine that has used every Kindling (kindled to the end before this block
        // existed) cracks into an Exhausted Wayshrine when used.
        if (!state.getValue(LIT) && Wayshrines.exhaust(serverPlayer.serverLevel(), pos, state)) {
            serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.agartha.wayshrine.exhausted_now"));
            return InteractionResult.SUCCESS;
        }
        // Crouching at a lit shrine meditates at once; otherwise the shrine's dialog opens.
        if (state.getValue(LIT) && player.isShiftKeyDown()) {
            VrilEvents.startMeditation(serverPlayer, pos, false);
            return InteractionResult.SUCCESS;
        }
        Wayshrines.sendStatus(serverPlayer, pos, true);
        return InteractionResult.SUCCESS;
    }
}
