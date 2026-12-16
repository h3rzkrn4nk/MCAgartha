package dev.agartha.vril;

import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/**
 * The Offering Bowl is the focus block of a ritual. Add its ingredients, build the circle,
 * then use a Vril focus on the bowl. An empty hand takes back the last stack while the bowl is idle.
 */
public final class OfferingBowlBlock extends Block implements EntityBlock {
    /** Whether an offering lies in the bowl (model only; the block entity holds the item). */
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 5, 13);

    public OfferingBowlBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILLED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OfferingBowlBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != AgarthaMagic.OFFERING_BOWL_ENTITY.get()) return null;
        return (lvl, pos, st, be) -> ((OfferingBowlBlockEntity) be).serverTick((ServerLevel) lvl);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl) {
            bowl.dropOffering(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(AgarthaMagic.VRIL_FOCUS)) {
            dev.agartha.item.VrilFocusItem.Kind kind = dev.agartha.item.VrilFocusItem.kindOf(stack);
            if (kind != null && !kind.rituals()) {
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.agartha.ritual.focus_cannot"), true);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
            if (player instanceof ServerPlayer serverPlayer && bowl.tryBegin(serverPlayer)) {
                stack.hurtAndBreak(VrilBalance.STAFF_RITUAL_WEAR, serverPlayer, LivingEntity.getSlotForHand(hand));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Component itemName = stack.getHoverName();
            if (bowl.running()) {
                serverPlayer.displayClientMessage(Component.translatable("message.agartha.ritual.running"), true);
            } else {
                int count = bowl.add(stack);
                if (count > 0) {
                    stack.consume(1, player);
                    serverPlayer.displayClientMessage(Component.translatable("message.agartha.ritual.offering_stored",
                            itemName, count), true);
                    dev.agartha.world.structure.SunkenSanctuary.onOffering(serverPlayer.serverLevel(), pos);
                    dev.agartha.world.puzzle.PuzzleDoors.check(serverPlayer.serverLevel(), pos);
                } else {
                    serverPlayer.displayClientMessage(Component.translatable("message.agartha.ritual.offering_full",
                            itemName), true);
                }
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A left click knocks the offering out of the bowl (not while a ritual runs on it). */
    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl)
                || bowl.offering().isEmpty() || bowl.running()) {
            super.attack(state, level, pos, player);
            return;
        }
        ItemStack taken = bowl.takeOffering();
        net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(level,
                pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, taken);
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 0.8F);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!(level.getBlockEntity(pos) instanceof OfferingBowlBlockEntity bowl)
                || bowl.offering().isEmpty() || bowl.running()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            ItemStack taken = bowl.takeOffering();
            if (!player.addItem(taken)) player.drop(taken, false);
        }
        return InteractionResult.SUCCESS;
    }
}
