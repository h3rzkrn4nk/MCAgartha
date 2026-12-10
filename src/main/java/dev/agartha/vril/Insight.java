package dev.agartha.vril;

import dev.agartha.Agartha;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Where Insight comes from (see {@code docs/magic/Paths and Progression.md#insight}): story
 * chapters, bosses and named side quests, each once, through the advancements that already mark
 * them; and each Path tier bought above the first ({@link Spells#levelUp}). Insight is fixed per
 * playthrough, so a save from before Insight existed is topped up at login to what it has earned.
 */
public final class Insight {
    /** Insight per advancement. The Guardian's victory both ends chapter 3 and beats a boss. */
    public static final Map<ResourceLocation, Integer> ADVANCEMENTS = Map.of(
            id("keepers/guardian_victory"), VrilBalance.CHAPTER_INSIGHT + VrilBalance.BOSS_INSIGHT,
            id("keepers/a_land_down_under"), 2,
            id("keepers/empedocles"), 2,
            id("keepers/first_light"), VrilBalance.SIDE_QUEST_INSIGHT,
            id("keepers/deers_path"), VrilBalance.SIDE_QUEST_INSIGHT);

    private Insight() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Insight::onEarn);
        NeoForge.EVENT_BUS.addListener(Insight::onLogin);
    }

    private static void onEarn(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Integer amount = ADVANCEMENTS.get(event.getAdvancement().id());
        if (amount != null) Spells.insight(player, amount);
    }

    /** Tops up a save's Insight to what its advancements and tiers have earned (never lowers it). */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int owed = earned(player) - Spells.data(player).insight();
        if (owed > 0) Spells.insight(player, owed);
        int refunded = Spells.data(player).takeRefundedInsight();
        if (refunded > 0) {
            player.sendSystemMessage(Component.translatable("message.agartha.mastery.special_refunded", refunded));
            Spells.sync(player);
        }
    }

    /** All the Insight this player's progress has earned. */
    public static int earned(ServerPlayer player) {
        int total = 0;
        for (Map.Entry<ResourceLocation, Integer> e : ADVANCEMENTS.entrySet()) {
            AdvancementHolder holder = player.serverLevel().getServer().getAdvancements().get(e.getKey());
            if (holder != null && player.getAdvancements().getOrStartProgress(holder).isDone()) total += e.getValue();
        }
        return total + tierInsight(Spells.data(player));
    }

    /** Insight from Path tiers: one for each tier a Path holds above the first (up to four a Path). */
    public static int tierInsight(VrilData data) {
        int total = 0;
        for (VrilPath path : VrilPath.AWAKENABLE) {
            total += Math.max(0, data.tier(path) - 1) * VrilBalance.HIGH_TIER_INSIGHT;
        }
        return total;
    }
}
