package dev.agartha.item;

import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Vril focus (design §6 "Focuses"): use it to cast the prepared spell, or on an Offering Bowl
 * to begin a ritual (handled by the bowl). Casting and rituals wear it; Vril crystal repairs it. The Spiritwood Staff is the prototype's focus; the
 * {@code agartha:vril_focus} item tag marks every focus.
 */
public final class VrilFocusItem extends Item {
    public VrilFocusItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return repairCandidate.is(AgarthaMagic.REPAIRS_SPIRITWOOD_STAFF);
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (!Spells.cast(serverPlayer)) return InteractionResultHolder.fail(stack);
            // Each cast wears the focus; it breaks at the end of its durability.
            if (!dev.agartha.boss.DreamEncounterManager.inDream(serverPlayer)) {
                EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
                stack.hurtAndBreak(VrilBalance.STAFF_CAST_WEAR, serverPlayer, slot);
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.success(stack);
    }
}
