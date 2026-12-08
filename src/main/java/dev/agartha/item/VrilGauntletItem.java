package dev.agartha.item;

import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * The Vril Gauntlet (Focuses and Items.md): worn in the off hand (or, with Curios, a hands slot), it holds a loadout of three
 * spells set at a lit shrine's Inscribe tab, cast with quick-cast keys 1–3 while no focus is in
 * either hand. One Modifier per spell; no Beams, Runes or rituals; its casts cost 10% more. It is
 * no {@code vril_focus}: it neither casts on use nor starts rituals.
 */
public final class VrilGauntletItem extends Item {
    public VrilGauntletItem(Properties properties) {
        super(properties);
    }

    /** Where a worn Gauntlet is: the off hand, or a Curios slot (then {@code offHand} is false). */
    public record Worn(ItemStack stack, boolean offHand) {
    }

    private static boolean curios() {
        return net.neoforged.fml.ModList.get().isLoaded("curios");
    }

    /** The Gauntlet the player wears: the off hand first, then a Curios slot. Null when none. */
    public static @org.jspecify.annotations.Nullable Worn worn(Player player) {
        if (player.getOffhandItem().getItem() instanceof VrilGauntletItem) return new Worn(player.getOffhandItem(), true);
        if (curios()) {
            Item gauntlet = dev.agartha.registry.AgarthaVrilItems.VRIL_GAUNTLET.get();
            ItemStack stack = dev.agartha.compat.CuriosCompat.stack(player, gauntlet);
            if (!stack.isEmpty()) return new Worn(stack, false);
        }
        return null;
    }

    /** Whether the player has a Gauntlet anywhere: inventory or a Curios slot. */
    public static boolean owned(Player player) {
        Item gauntlet = dev.agartha.registry.AgarthaVrilItems.VRIL_GAUNTLET.get();
        return player.getInventory().contains(s -> s.is(gauntlet))
                || (curios() && !dev.agartha.compat.CuriosCompat.stack(player, gauntlet).isEmpty());
    }

    /** A cast wears the worn Gauntlet by {@code amount}, wherever it is worn. */
    public static void wear(net.minecraft.server.level.ServerPlayer player, Worn worn, int amount) {
        if (worn.offHand()) worn.stack().hurtAndBreak(amount, player, net.minecraft.world.InteractionHand.OFF_HAND);
        else dev.agartha.compat.CuriosCompat.hurt(player, worn.stack().getItem(), amount);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.agartha.vril_gauntlet.tooltip")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
