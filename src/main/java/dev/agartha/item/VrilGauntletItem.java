package dev.agartha.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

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

    /** Where an equipped Gauntlet is: a hand, or a Curios slot ({@code hand} null). */
    public record Worn(ItemStack stack, @javax.annotation.Nullable net.minecraft.world.InteractionHand hand) {
        /** In a Curios slot rather than a hand. */
        public boolean curiosSlot() {
            return hand == null;
        }
    }

    private static boolean curios() {
        return net.neoforged.fml.ModList.get().isLoaded("curios");
    }

    /** The Gauntlet the player has equipped: the off hand first, then the main hand, then a Curios
     *  slot. Null when none. (A focus held in either hand takes precedence for casting; callers check.) */
    public static @javax.annotation.Nullable Worn worn(Player player) {
        if (player.getOffhandItem().getItem() instanceof VrilGauntletItem)
            return new Worn(player.getOffhandItem(), net.minecraft.world.InteractionHand.OFF_HAND);
        if (player.getMainHandItem().getItem() instanceof VrilGauntletItem)
            return new Worn(player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
        if (curios()) {
            Item gauntlet = dev.agartha.registry.AgarthaVrilItems.VRIL_GAUNTLET.get();
            ItemStack stack = dev.agartha.compat.CuriosCompat.stack(player, gauntlet);
            if (!stack.isEmpty()) return new Worn(stack, null);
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
        if (worn.hand() != null) worn.stack().hurtAndBreak(amount, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(worn.hand()));
        else dev.agartha.compat.CuriosCompat.hurt(player, worn.stack().getItem(), amount);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return repairCandidate.is(dev.agartha.registry.AgarthaVrilItems.REPAIRS_GAUNTLET);
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.agartha.vril_gauntlet.tooltip")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
