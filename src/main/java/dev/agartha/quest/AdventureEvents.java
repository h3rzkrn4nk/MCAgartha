package dev.agartha.quest;

import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.vril.HollowSleep;
import dev.agartha.vril.VrilField;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Advancement events that need cumulative movement or a complete, unskipped night. */
public final class AdventureEvents {
    private AdventureEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AdventureEvents::tick);
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                player.getData(AgarthaAttachments.ADVENTURE).interruptMovement();
            }
        });
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        var progress = player.getData(AgarthaAttachments.ADVENTURE);
        double beforeDistance = progress.distance();
        int beforeNights = progress.nights();
        boolean playing = !player.isSpectator() && player.isAlive() && !DreamEncounterManager.inDream(player);
        progress.sample(level.dimension().identifier().toString(), player.position(), level.getGameTime(),
                level.getOverworldClockTime(), playing && level.dimension().equals(VrilField.AGARTHA),
                playing && !level.dimensionType().hasFixedTime(), player.isSleeping(), HollowSleep.daySleeper(player));
        if (beforeDistance < AdventureProgress.TRAVEL_GOAL && progress.distance() >= AdventureProgress.TRAVEL_GOAL) {
            QuestEvents.fire(player, QuestEvents.AGARTHA_TRAVEL, (int) progress.distance());
        }
        if (progress.nights() > beforeNights) QuestEvents.fire(player, QuestEvents.NIGHTS_AWAKE, progress.nights());
    }
}
