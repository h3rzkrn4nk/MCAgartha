package dev.agartha.item;

import dev.agartha.entity.VaelTidefarer;
import dev.agartha.registry.AgarthaSeafaring;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Launches a {@link VaelTidefarer} on open water. */
public final class VaelTidefarerItem extends Item {
    /** How far around the aimed spot it looks for room; the ship is three blocks wide. */
    private static final double[] SEARCH_RINGS = {0.0, 1.0, 2.0, 3.0};

    public VaelTidefarerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        if (!level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return InteractionResultHolder.pass(stack);
        VaelTidefarer tidefarer = AgarthaSeafaring.VAEL_TIDEFARER.get().create(level);
        if (tidefarer == null) return InteractionResultHolder.fail(stack);
        tidefarer.setYRot(player.getYRot());
        Vec3 at = SpiritSkiffItem.findRoom(level, tidefarer, hit.getLocation(), SEARCH_RINGS);
        if (at == null) {
            if (player instanceof ServerPlayer sailor) sailor.displayClientMessage(Component.translatable("message.agartha.tidefarer.no_room"), true);
            return InteractionResultHolder.fail(stack);
        }
        tidefarer.setPos(at.x, at.y, at.z);
        if (level instanceof ServerLevel server) {
            EntityType.createDefaultStackConfig(server, stack, player).accept(tidefarer);
            server.addFreshEntity(tidefarer);
            server.gameEvent(player, GameEvent.ENTITY_PLACE, at);
            stack.consume(1, player);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.agartha.vael_tidefarer.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.agartha.vael_tidefarer.sail").withStyle(ChatFormatting.DARK_GRAY));
    }
}
