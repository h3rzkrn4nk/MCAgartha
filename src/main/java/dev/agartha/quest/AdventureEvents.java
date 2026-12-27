package dev.agartha.quest;

import dev.agartha.Agartha;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.compat.CuriosCompat;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.Faction;
import dev.agartha.vril.HollowSleep;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilField;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Player milestones for the discovery pages in the journal. */
public final class AdventureEvents {
    private AdventureEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AdventureEvents::tick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                checkQuests(player);
                checkStanding(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.Clone.class, event -> {
            if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player)
                player.getData(AgarthaAttachments.ADVENTURE).resetQuietDays();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, LivingDeathEvent.class, event -> {
            var source = event.getSource();
            if (event.getEntity().getType() == AgarthaEntities.HOLLOWED_CASTER.get()
                    && source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer player
                    && player.getMainHandItem().is(AgarthaItems.KINGS_EXECUTIONER.get())) {
                QuestEvents.fire(player, "negatur_argumentum");
            }
        });
        NeoForge.EVENT_BUS.addListener(EntityTeleportEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                player.getData(AgarthaAttachments.ADVENTURE).interruptMovement();
            }
        });
    }

    static void checkQuests(ServerPlayer player) {
        var completed = Quests.log(player).done.keySet();
        if (completed.contains(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "the_missing_voices"))
                && completed.contains(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "a_city_below_the_reflection")))
            QuestEvents.QUEST.get().trigger(player, "past_and_present", 1);
        // The log is keyed by quest id, so repeating the same daily never counts twice.
        if (completed.size() >= 25 && completed.stream()
                .filter(id -> Quests.get(player, id).filter(q -> !q.chain().equals("campaign")).isPresent())
                .limit(25).count() == 25)
            QuestEvents.QUEST.get().trigger(player, "the_gig_economy", 1);
    }

    static String standingMilestone(VrilData data) {
        boolean peace = true, hostile = true;
        for (Faction faction : Faction.values()) {
            int standing = data.standing(faction);
            peace &= standing >= VrilBalance.TRUSTED;
            hostile &= standing <= VrilBalance.HOSTILE;
        }
        return peace ? "world_peace" : hostile ? "a_spectre_is_haunting_agartha" : "";
    }

    public static void checkStanding(ServerPlayer player) {
        String milestone = standingMilestone(Spells.data(player));
        if (!milestone.isEmpty()) QuestEvents.QUEST.get().trigger(player, milestone, 1);
    }

    public static boolean wearsRegalia(ServerPlayer player) {
        if (!player.getMainHandItem().is(AgarthaItems.KINGS_EXECUTIONER.get()) || !player.getOffhandItem().isEmpty())
            return false;
        var crown = AgarthaItems.HOLLOW_CROWN.get();
        return player.getItemBySlot(EquipmentSlot.HEAD).is(crown)
                || (ModList.get().isLoaded("curios") && !CuriosCompat.stack(player, crown).isEmpty());
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.level();
        var progress = player.getData(AgarthaAttachments.ADVENTURE);
        double beforeDistance = progress.distance();
        int beforeNights = progress.nights();
        boolean playing = !player.isSpectator() && player.isAlive() && !DreamEncounterManager.inDream(player);
        if (playing && level.dimension().equals(VrilField.AGARTHA)) {
            if (progress.quietTick()) QuestEvents.fire(player, "nothing_ever_happens");
            if (player.getY() >= level.getMaxBuildHeight()) QuestEvents.QUEST.get().trigger(player, "icarus_was_right", 1);
        }
        if (playing && wearsRegalia(player))
            QuestEvents.QUEST.get().trigger(player, "the_divine_right_of_kings", 1);
        progress.sample(level.dimension().location().toString(), player.position(), level.getGameTime(),
                level.getDayTime(), playing && level.dimension().equals(VrilField.AGARTHA),
                playing && !level.dimensionType().hasFixedTime(), player.isSleeping(), HollowSleep.daySleeper(player));
        if (beforeDistance < AdventureProgress.TRAVEL_GOAL && progress.distance() >= AdventureProgress.TRAVEL_GOAL) {
            QuestEvents.fire(player, QuestEvents.AGARTHA_TRAVEL, (int) progress.distance());
        }
        if (progress.nights() > beforeNights) QuestEvents.fire(player, QuestEvents.NIGHTS_AWAKE, progress.nights());
    }
}
