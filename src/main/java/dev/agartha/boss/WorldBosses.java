package dev.agartha.boss;

import dev.agartha.entity.CrystalColossus;
import dev.agartha.entity.DrownedWarden;
import dev.agartha.quest.Quests;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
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

    /** How near a roaming boss counts as fought. */
    private static final double ROAMING_RANGE = 48;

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
                if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && !fight.fallen(player)) fight.use(player, event.getPos(), false);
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
                if (event.getAction() == net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START && !fight.fallen(player))
                    fight.use(player, event.getPos(), true);
                event.setCanceled(true);
                return;
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, event -> {
            for (ArenaBossFight fight : ACTIVE)
                if (event.getLevel() == fight.level() && fight.guards(event.getPos())) { event.setCanceled(true); return; }
            // Mining Fatigue is lifted from the fighters, so the walls hold by themselves. What breaks at a touch still does.
            if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()
                    && event.getState().getDestroySpeed(event.getLevel(), event.getPos()) != 0
                    && fightFor(player) != null && dev.agartha.world.structure.MegastructureFatigue.sealedAt(player)) event.setCanceled(true);
        });
        // A boss whose chunk unloads is saved with it, after which its fight can't take it away any more. No fight ever goes on with one from
        // disk, so it would hang in its arena for good.
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, event -> {
            if (!event.loadedFromDisk()) return;
            var tags = event.getEntity().entityTags();
            if (tags.contains(ArenaBossFight.BOSS_TAG)
                    || tags.contains(ArenaBossFight.ADD_TAG) && ACTIVE.stream().noneMatch(fight -> fight.level() == event.getLevel())) event.setCanceled(true);
        });
        // The bosses that roam have no arena, but dying to them loses the fight as well: they are whole again unless someone else is at it.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, LivingDeathEvent.class, event -> {
            if (!(event.getEntity() instanceof ServerPlayer player)) return;
            for (Mob boss : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ROAMING_RANGE), WorldBosses::roaming)) {
                if (player.level().players().stream().anyMatch(p -> p != player && p.isAlive() && !p.isCreative() && !p.isSpectator()
                        && p.closerThan(boss, ROAMING_RANGE))) continue;
                boss.setHealth(boss.getMaxHealth());
                if (boss.getTarget() == player) boss.setTarget(null);
            }
        });
        NeoForge.EVENT_BUS.addListener(LivingDropsEvent.class, event -> {
            var tags = event.getEntity().entityTags();
            if (tags.contains(ArenaBossFight.BOSS_TAG) || tags.contains(ArenaBossFight.ADD_TAG)) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(LivingExperienceDropEvent.class, event -> {
            if (event.getEntity().entityTags().contains(ArenaBossFight.ADD_TAG)) event.setCanceled(true);
        });
    }

    private static boolean roaming(Mob mob) {
        return mob.isAlive() && (mob instanceof DrownedWarden || mob instanceof CrystalColossus || Quests.boss(mob));
    }

    /** Whether {@code entity} is an arena boss that can't be touched right now. */
    public static boolean shielded(net.minecraft.world.entity.Entity entity) {
        for (ArenaBossFight fight : ACTIVE) if (fight.owns(entity)) return fight.shielded();
        return false;
    }

    /** The fight whose arena holds this player, if any. */
    public static ArenaBossFight fightFor(ServerPlayer player) {
        for (ArenaBossFight fight : ACTIVE)
            if (fight.level() == player.level() && fight.inArena(player)) return fight;
        return null;
    }

    static List<ArenaBossFight> active() { return ACTIVE; }
}
