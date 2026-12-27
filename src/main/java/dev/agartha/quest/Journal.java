package dev.agartha.quest;

import dev.agartha.Agartha;
import dev.agartha.network.JournalPayload;
import dev.agartha.vril.Spells;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The in-mod journal (design §11; quest state lives in advancements, §15.7). Chapter 3's steps
 * show up to the first one not yet done, which is the current goal; side discoveries show once
 * found. Built on the server, which knows the player's advancement progress, and sent on request.
 */
public final class Journal {
    /** Chapter 3, "The Keepers", in story order. */
    public static final List<ResourceLocation> CHAPTER = List.of(
            id("keepers/root"), id("keepers/meet_ilsa"), id("keepers/first_light"), id("keepers/choose_path"),
            id("keepers/spiritwood_staff"), id("keepers/three_flames"), id("keepers/spirit_skiff"),
            id("keepers/guardian_route"), id("keepers/guardian_air"), id("keepers/guardian_mirror"),
            id("keepers/guardian_fire"), id("keepers/guardian_water"), id("keepers/guardian_victory"));
    static final ResourceLocation ROOT = id("keepers/root");
    static final ResourceLocation THREE_FLAMES = id("keepers/three_flames");
    /** How many different Wayshrines "Three Flames" asks for (its advancement's {@code min}). */
    public static final int SHRINES_FOR_THREE_FLAMES = 3;
    /** Things found along the way, shown once done. */
    public static final List<ResourceLocation> DISCOVERIES = List.of(
            id("keepers/on_rope"), id("keepers/no_bottom"), id("keepers/a_land_down_under"),
            id("keepers/steiners_gate"), id("keepers/empedocles"),
            id("keepers/wayshrine_site"), id("keepers/vael_outpost"), id("keepers/frostspire_monastery"), id("keepers/untersberg"), id("keepers/kritias"), id("keepers/reversed_reveries"), id("keepers/sun_lens"),
            id("keepers/armor_of_contempt"), id("keepers/sun_and_steel"),
            id("keepers/reject_modernity"), id("keepers/ship_without_a_rudder"),
            id("keepers/whispering_cairn"), id("keepers/ilsa_lesson"),
            id("keepers/deers_path"), id("keepers/emptied"),
            id("keepers/the_boy_in_the_bubble"), id("keepers/a_seed_fallen_to_earth"),
            id("keepers/regained_dynamism"), id("keepers/glow_in_the_dark"),
            id("keepers/children_who_chase_lost_voices"), id("keepers/night_owls"), id("keepers/dogwhistler"),
            id("keepers/nothing_ever_happens"),
            id("keepers/as_above_so_below"),
            id("keepers/icarus_was_right"),
            id("keepers/the_man_who_sold_the_world"),
            id("keepers/a_spectre_is_haunting_agartha"),
            id("keepers/the_king_is_dead"),
            id("keepers/the_divine_right_of_kings"),
            id("keepers/world_peace"),
            id("keepers/the_last_human"),
            id("keepers/the_gig_economy"),
            id("keepers/sentinels_of_the_starry_skies"),
            id("keepers/past_and_present"),
            id("keepers/negatur_argumentum"),
            id("keepers/hier_kommt_die_sonne"),
            id("keepers/history_never_ends"),
            id("keepers/riding_the_tiger"),
            id("keepers/the_sound_of_silence"),
            id("keepers/the_once_and_future_king"),
            id("keepers/the_return_of_the_king"),
            id("keepers/zeitenwende"),
            id("keepers/gotterdammerung"),
            id("keepers/paradise_lost"));

    private Journal() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, path);
    }

    /** Sends {@code player} their journal. */
    public static void send(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new JournalPayload(entries(player), ProgressHint.hint(player),
                dev.agartha.vril.RitualKnowledge.known(player)));
    }

    public static List<JournalPayload.Entry> entries(ServerPlayer player) {
        List<JournalPayload.Entry> entries = new ArrayList<>();
        for (ResourceLocation id : CHAPTER) {
            JournalPayload.Entry entry = entry(player, id, false);
            if (entry == null) continue;
            entries.add(entry);
            if (entry.state() == JournalPayload.Entry.CURRENT) break; // later steps stay unknown
        }
        for (ResourceLocation id : DISCOVERIES) {
            JournalPayload.Entry entry = entry(player, id, true);
            if (entry != null && entry.state() == JournalPayload.Entry.FOUND) entries.add(entry);
        }
        FieldGuide.entries(player, entries);
        if (Quests.enabled()) quests(player, entries);
        return entries;
    }

    /** The quests under way, with their current step, then the finished ones. */
    private static void quests(ServerPlayer player, List<JournalPayload.Entry> entries) {
        QuestLog log = Quests.log(player);
        log.active.forEach((id, active) -> Quests.get(player, id).ifPresent(quest -> {
            if (active.step >= quest.steps().size()) return;
            QuestDef.Step step = quest.steps().get(active.step);
            Component progress = switch (step.type()) {
                case KILL, USE, INTERACT, EVENT, TRAVEL ->
                        Component.translatable("screen.agartha.journal.progress.count", active.count, step.count());
                case DEFEND -> Component.translatable("message.agartha.quest.wave", active.count, step.waves().size());
                default -> Component.empty();
            };
            entries.add(new JournalPayload.Entry(Quests.title(id), Quests.text(id, "step." + active.step),
                    Quests.text(id, "offer"), progress, ResourceLocation.parse(quest.icon()), JournalPayload.Entry.QUEST_ACTIVE));
        }));
        log.done.keySet().stream().sorted().forEach(id -> Quests.get(player, id).ifPresent(quest -> entries.add(
                new JournalPayload.Entry(Quests.title(id), Quests.text(id, "done"), Quests.text(id, "offer"),
                        Component.empty(), ResourceLocation.parse(quest.icon()), JournalPayload.Entry.QUEST_DONE))));
    }

    private static JournalPayload.Entry entry(ServerPlayer player, ResourceLocation id, boolean discovery) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
        if (holder == null || holder.value().display().isEmpty()) return null;
        DisplayInfo display = holder.value().display().get();
        boolean done = player.getAdvancements().getOrStartProgress(holder).isDone();
        int state = discovery ? (done ? JournalPayload.Entry.FOUND : -1)
                : done ? JournalPayload.Entry.DONE : JournalPayload.Entry.CURRENT;
        if (state < 0) return null;
        ResourceLocation icon = BuiltInRegistries.ITEM.getKey(display.getIcon().getItem());
        return new JournalPayload.Entry(display.getTitle(), display.getDescription(),
                Component.translatable(done ? detailKey(id) : pendingDetailKey(id)), done ? Component.empty() : progress(player, id), icon, state);
    }

    /** The lang key of an entry's page text: {@code journal.agartha.keepers.meet_ilsa}. */
    public static String detailKey(ResourceLocation id) {
        return "journal." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    /** Page text of a step not yet done. The first step's own page tells of the crossing, so
     *  before it the journal gives a hint instead: {@code journal.agartha.keepers.root.pending}. */
    public static String pendingDetailKey(ResourceLocation id) {
        return id.equals(ROOT) ? detailKey(id) + ".pending" : detailKey(id);
    }

    /** A live count toward a step that takes several actions; empty for the others. */
    private static Component progress(ServerPlayer player, ResourceLocation id) {
        if (id.equals(THREE_FLAMES)) {
            int kindled = Math.min(Spells.data(player).kindledShrineCount(), SHRINES_FOR_THREE_FLAMES);
            return Component.translatable("screen.agartha.journal.progress.shrines", kindled, SHRINES_FOR_THREE_FLAMES);
        }
        return Component.empty();
    }
}
