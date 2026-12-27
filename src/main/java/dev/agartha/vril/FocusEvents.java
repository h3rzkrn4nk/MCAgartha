package dev.agartha.vril;

import dev.agartha.item.VrilFocusItem;
import dev.agartha.item.VrilGauntletItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Feeds the focus signatures ({@link FocusSignatures}) from the world: stillness, weapon hits, being hit. */
public final class FocusEvents {
    private FocusEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(FocusEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(FocusEvents::onDamage);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) return;
        FocusSignatures.State s = Spells.data(player).signature();
        boolean still = FocusSignatures.still(s, player.getX(), player.getY(), player.getZ());
        boolean changed = FocusSignatures.tickRooted(s, VrilFocusItem.held(player) == VrilFocusItem.Kind.STAFF,
                still && player.onGround());
        if (changed) {
            if (s.rooted()) {
                player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        player.getX(), player.getY() + 0.1, player.getZ(), 8, 0.4, 0.05, 0.4, 0);
            }
            Spells.sync(player);
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0F) return;
        long now = event.getEntity().level().getGameTime();
        // Charge: a weapon hit with a Vril Rod in either hand.
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && event.getSource().getDirectEntity() == attacker
                && event.getSource().is(DamageTypes.PLAYER_ATTACK) && event.getEntity() != attacker
                && (VrilFocusItem.kindOf(attacker.getMainHandItem()) == VrilFocusItem.Kind.ROD
                || VrilFocusItem.kindOf(attacker.getOffhandItem()) == VrilFocusItem.Kind.ROD)) {
            FocusSignatures.addCharge(Spells.data(attacker).signature(), now);
            Spells.sync(attacker);
        }
        // Reflex: the Gauntlet's wearer is hit.
        if (event.getEntity() instanceof ServerPlayer victim && VrilGauntletItem.worn(victim) != null
                && FocusSignatures.onHurt(Spells.data(victim).signature(), now)) {
            Spells.sync(victim);
        }
    }
}
