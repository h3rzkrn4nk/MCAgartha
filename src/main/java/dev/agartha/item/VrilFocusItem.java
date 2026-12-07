package dev.agartha.item;

import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (!Spells.cast(serverPlayer)) return InteractionResult.FAIL;
            // Each cast wears the focus; it breaks at the end of its durability.
            if (!dev.agartha.boss.DreamEncounterManager.inDream(serverPlayer))
                serverPlayer.getItemInHand(hand).hurtAndBreak(VrilBalance.STAFF_CAST_WEAR, serverPlayer, hand);
            // The server swings the arm (for everyone, the caster included) only when the spell went off.
            return InteractionResult.SUCCESS_SERVER;
        }
        // The client can't tell whether the cast will go off, so it doesn't swing on its own.
        return InteractionResult.CONSUME;
    }
}
