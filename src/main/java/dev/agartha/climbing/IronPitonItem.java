package dev.agartha.climbing;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * An Iron Piton is screwed in, not placed: hold use on a spot within arm's reach for
 * {@link #SET_TICKS} ticks, turning it in with a click every quarter turn (the hand turns with it,
 * {@code dev.agartha.client.PitonTurnLook}). Let go early, or move out of reach, and nothing is set.
 * Creative places at once. Pulling one out is quick by hand (see {@code AgarthaBlocks.IRON_PITON}).
 */
public class IronPitonItem extends BlockItem {
    /** Ticks to screw a piton in. */
    public static final int SET_TICKS = 16;

    private record Pending(BlockHitResult hit, InteractionHand hand, BlockPos target, int support) {
    }

    /** Pitons being screwed in, per side (the client and server have their own players). */
    private static final Map<Player, Pending> CLIENT = new WeakHashMap<>(), SERVER = new WeakHashMap<>();

    public IronPitonItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display,
            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        var props = stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
        Integer wear = props.get(IronPitonBlock.WEAR);
        if (wear != null && wear > 0) tooltip.accept(net.minecraft.network.chat.Component.translatable("item.agartha.iron_piton.wear", wear, IronPitonBlock.MAX_WEAR));
    }

    private static Map<Player, Pending> pending(Level level) {
        return level.isClientSide() ? CLIENT : SERVER;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.getAbilities().instabuild) return super.useOn(context);
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(),
                context.getClickedPos(), context.isInside());
        BlockPlaceContext place = updatePlacementContext(new BlockPlaceContext(context));
        // getPlacementState checks the wall and arm's reach (and says when it is too far).
        if (place == null || !place.canPlace()) return InteractionResult.FAIL;
        var state = getPlacementState(place);
        if (state == null) return InteractionResult.FAIL;
        // The support is read from the wall now: the target is still air until the piton is set.
        int support = IronPitonBlock.supportStrengthRating(context.getLevel().getBlockState(
                IronPitonBlock.supportPos(state, place.getClickedPos())));
        pending(context.getLevel()).put(player, new Pending(hit, context.getHand(), place.getClickedPos(), support));
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return SET_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        Pending pending = pending(level).get(player);
        if (pending == null || !IronPitonBlock.withinReach(player, pending.target()) || !open(level, pending.target())) {
            pending(level).remove(player);
            player.stopUsingItem();
            return;
        }
        int turned = SET_TICKS - remaining;
        if (turned % 4 == 0 && level instanceof ServerLevel server) {
            // A click a quarter turn, tighter as it bites, higher on hard rock.
            BlockPos at = pending.target();
            float pitch = 0.55F + (pending.support() - 12) / 36F * 0.45F + turned / (float) SET_TICKS * 0.5F;
            server.playSound(null, at, SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.7F, pitch);
            var face = pending.hit().getDirection();
            server.sendParticles(ParticleTypes.CRIT, at.getX() + 0.5 - face.getStepX() * 0.4,
                    at.getY() + 0.55, at.getZ() + 0.5 - face.getStepZ() * 0.4, 2, 0.05, 0.05, 0.05, 0.02);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof Player player) {
            Pending pending = pending(level).remove(player);
            if (pending != null) {
                BlockPlaceContext placement = updatePlacementContext(new BlockPlaceContext(level, player, pending.hand(), stack, pending.hit()));
                if (placement == null || !placement.getClickedPos().equals(pending.target())
                        || !IronPitonBlock.withinReach(player, pending.target()) || !open(level, pending.target())) return stack;
                place(placement);
            }
        }
        return stack;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        // Let go before it bites: nothing is set.
        if (entity instanceof Player player) pending(level).remove(player);
        return false;
    }

    /** Air (or the like) where a piton can be set. Existing rope stays in place. */
    private static boolean open(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.canBeReplaced();
    }

    /** Validation: whether {@code player} is screwing a piton in, and where. */
    public static @Nullable BlockPos turningAt(Player player) {
        Pending pending = pending(player.level()).get(player);
        return pending == null ? null : pending.target();
    }
}
