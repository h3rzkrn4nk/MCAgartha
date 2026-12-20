package dev.agartha.climbing;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A coil of expedition rope. Placed, it hangs one length and pays out the rest of the stack
 *  below it (sneak to place a single length). */
public class ExpeditionRopeItem extends BlockItem {
    public ExpeditionRopeItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Sneaking skips the block's own use: rope on a piton still clips the rope through it. */
    @Override
    public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        var player = context.getPlayer();
        var state = context.getLevel().getBlockState(context.getClickedPos());
        if (player != null && state.getBlock() instanceof IronPitonBlock) {
            return IronPitonBlock.useRope(context.getItemInHand(), state, context.getLevel(), context.getClickedPos(), player, context.getClickedFace());
        }
        if (player != null && state.getBlock() instanceof ExpeditionRopeBlock) {
            return state.getValue(ExpeditionRopeBlock.TRAVERSE)
                    ? (Traverse.extendFromLine(context.getLevel(), context.getClickedPos(), player, context.getItemInHand())
                            ? InteractionResult.SUCCESS : InteractionResult.FAIL)
                    : ExpeditionRopeBlock.extend(context.getLevel(), context.getClickedPos(), player, context.getItemInHand());
        }
        if (player != null) {
            InteractionResult extending = extendFromPlayer(context.getLevel(), player, context.getItemInHand());
            if (extending != InteractionResult.PASS) return extending;
        }
        return super.useOn(context);
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        InteractionResult extending = extendFromPlayer(level, player, player.getItemInHand(hand));
        if (extending != InteractionResult.PASS) {
            return net.minecraft.world.InteractionResultHolder.success(player.getItemInHand(hand));
        }
        return super.use(level, player, hand);
    }

    private static InteractionResult extendFromPlayer(Level level, Player player, ItemStack stack) {
        if (Climbing.onRope(player)) {
            BlockPos feet = player.blockPosition();
            for (BlockPos pos : new BlockPos[]{feet, feet.above(), feet.below()}) {
                var state = level.getBlockState(pos);
                if (Climbing.verticalRope(state)) return ExpeditionRopeBlock.extend(level, pos, player, stack);
                if (state.getBlock() instanceof IronPitonBlock && Climbing.isRope(state))
                    return IronPitonBlock.useRope(stack, state, level, pos, player, state.getValue(IronPitonBlock.FACING));
            }
        }
        if (Traverse.holding(player)) {
            BlockPos head = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
            for (BlockPos pos : new BlockPos[]{head, head.above()}) {
                if (Traverse.isTraverse(level.getBlockState(pos)))
                    return Traverse.extendFromLine(level, pos, player, stack) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        var pitch = Climbing.pitchAt(context.getLevel(), context.getClickedPos());
        if (pitch.remaining() <= 0) {
            if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer server)
                server.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.agartha.rope.pitch_full", pitch.capacity()));
            return InteractionResult.FAIL;
        }
        InteractionResult result = super.place(context);
        var player = context.getPlayer();
        if (result.consumesAction() && player != null && !player.isSecondaryUseActive() && !stack.isEmpty()) {
            Climbing.payOut(context.getLevel(), context.getClickedPos().below(), player, stack, Climbing.MAX_PAY_OUT - 1);
        }
        return result;
    }
}
