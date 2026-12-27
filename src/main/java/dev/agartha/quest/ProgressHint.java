package dev.agartha.quest;

import dev.agartha.Agartha;
import dev.agartha.boss.BossRewards;
import dev.agartha.boss.DreamEncounterManager;
import dev.agartha.registry.AgarthaItems;
import dev.agartha.vril.Spells;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The journal's optional "how to progress" line: a vague nudge toward the first step of the
 * survival route the player hasn't done yet. The route follows the playtest checklist's order;
 * steps done out of order are simply skipped. The client decides whether to show it.
 */
public final class ProgressHint {
    /** The route in order. Each step's text is {@code hint.agartha.progress.<id>}. */
    public enum Step {
        CROSS, ILSA, SHRINES, SKIFF, SUNWARDEN, FRAGMENT, OBSERVATORY, GUARDIAN, HOLLOW_KING, GALE, VERSES, AVATAR,
        ENDING, DONE;

        public String key() {
            return "hint.agartha.progress." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** What the player has done, as the hint sees it. */
    public record Progress(boolean crossed, boolean metIlsa, int shrines, boolean skiff, boolean sunwarden,
            boolean fragment, boolean route, boolean guardian, boolean hollowKing, boolean gale, int verses,
            int versesNeeded, boolean avatar, boolean ended) {}

    private ProgressHint() {
    }

    /** The first step on the route the player still has ahead of them. */
    public static Step next(Progress p) {
        if (p.ended()) return Step.DONE;
        if (p.avatar()) return Step.ENDING;
        if (!p.crossed()) return Step.CROSS;
        if (!p.metIlsa()) return Step.ILSA;
        if (p.shrines() < Journal.SHRINES_FOR_THREE_FLAMES) return Step.SHRINES;
        if (!p.skiff()) return Step.SKIFF;
        if (!p.sunwarden()) return Step.SUNWARDEN;
        if (!p.route() && !p.guardian()) return p.fragment() ? Step.OBSERVATORY : Step.FRAGMENT;
        if (!p.guardian()) return Step.GUARDIAN;
        if (!p.hollowKing()) return Step.HOLLOW_KING;
        if (!p.gale()) return Step.GALE;
        if (p.verses() < p.versesNeeded()) return Step.VERSES;
        return Step.AVATAR;
    }

    public static Progress progress(ServerPlayer player) {
        int verses = BossRewards.verseCount(player);
        return new Progress(done(player, "keepers/root"), done(player, "keepers/meet_ilsa"),
                done(player, "keepers/three_flames") ? Journal.SHRINES_FOR_THREE_FLAMES
                        : Spells.data(player).kindledShrineCount(),
                done(player, "keepers/spirit_skiff"),
                BossRewards.beaten(player, BossRewards.Boss.SUNWARDEN),
                player.getInventory().contains(stack -> stack.is(AgarthaItems.THRESHOLD_FRAGMENT.get())),
                DreamEncounterManager.progress(player).route,
                BossRewards.beaten(player, BossRewards.Boss.GUARDIAN) || DreamEncounterManager.progress(player).victory,
                BossRewards.beaten(player, BossRewards.Boss.HOLLOW_KING),
                BossRewards.beaten(player, BossRewards.Boss.GALE),
                verses, BossRewards.verses().size(),
                BossRewards.beaten(player, BossRewards.Boss.AVATAR),
                !Endings.sun(player.level().getServer()).isEmpty());
    }

    /** The hint for the player's next step. */
    public static Component hint(ServerPlayer player) {
        Progress p = progress(player);
        Step step = next(p);
        return switch (step) {
            case SHRINES -> Component.translatable(step.key(), Math.min(p.shrines(), Journal.SHRINES_FOR_THREE_FLAMES),
                    Journal.SHRINES_FOR_THREE_FLAMES);
            case VERSES -> Component.translatable(step.key(), p.verses(), p.versesNeeded());
            default -> Component.translatable(step.key());
        };
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }
}
