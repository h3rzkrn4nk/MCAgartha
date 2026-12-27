package dev.agartha.boss;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The structure bosses being fought right now ({@link ArenaBossFight}): routes hits on a boss through its
 * fight, and keeps bosses and their summons from dropping loot. Each boss's own manager (the Sun Temple
 * trial, the Hollow throne) starts, ticks and ends its fights.
 */
public final class WorldBosses {
    private static final List<ArenaBossFight> ACTIVE = new ArrayList<>();

    private WorldBosses() {}

    static void add(ArenaBossFight fight) { if (!ACTIVE.contains(fight)) ACTIVE.add(fight); }
    static void remove(ArenaBossFight fight) { ACTIVE.remove(fight); }

    public static void register() {
        // Last of all, so the floor caps the hit after every bonus (Mark, Bane, Slumber) has been applied.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, LivingIncomingDamageEvent.class, event -> {
            for (ArenaBossFight fight : ACTIVE) {
                if (!fight.owns(event.getEntity())) continue;
                // Only a player's hit counts: the boss can't be worn down by fire, falls or its own summons.
                if (!(event.getSource().getEntity() instanceof Player)) { event.setCanceled(true); return; }
                float dealt = fight.incoming(event.getSource(), event.getAmount());
                if (dealt <= 0) event.setCanceled(true);
                else event.setAmount(dealt);
                return;
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH,
                net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            for (ArenaBossFight fight : ACTIVE) {
                if (fight.level() != player.level() || !fight.protects(event.getPos())) continue;
                if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) fight.use(player, event.getPos(), false);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS_SERVER);
                event.setCanceled(true);
                return;
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH,
                net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            for (ArenaBossFight fight : ACTIVE) {
                if (fight.level() != player.level() || !fight.protects(event.getPos())) continue;
                if (event.getAction() == net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START)
                    fight.use(player, event.getPos(), true);
                event.setCanceled(true);
                return;
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, event -> {
            for (ArenaBossFight fight : ACTIVE)
                if (event.getLevel() == fight.level() && fight.guards(event.getPos())) { event.setCanceled(true); return; }
        });
        NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, event -> {
            var tags = event.getEntity().entityTags();
            if (tags.contains(ArenaBossFight.BOSS_TAG) || tags.contains(ArenaBossFight.ADD_TAG)) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(LivingExperienceDropEvent.class, event -> {
            if (event.getEntity().entityTags().contains(ArenaBossFight.ADD_TAG)) event.setCanceled(true);
        });
    }

    /** The fight whose arena holds this player, if any. */
    /** Whether {@code entity} is an arena boss that can't be touched right now. */
    public static boolean shielded(net.minecraft.world.entity.Entity entity) {
        for (ArenaBossFight fight : ACTIVE) if (fight.owns(entity)) return fight.shielded();
        return false;
    }

    public static ArenaBossFight fightFor(ServerPlayer player) {
        for (ArenaBossFight fight : ACTIVE)
            if (fight.level() == player.level() && fight.inArena(player)) return fight;
        return null;
    }

    static List<ArenaBossFight> active() { return ACTIVE; }
}
