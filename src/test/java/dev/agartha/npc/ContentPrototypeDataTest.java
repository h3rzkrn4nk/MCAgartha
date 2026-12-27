package dev.agartha.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.agartha.quest.Journal;
import dev.agartha.quest.QuestEvents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * Phase 5's data: NPC profiles and dialogue decode and point at real files, the chapter 3
 * advancements and the events that complete them agree, and the structure templates hold what
 * the quest needs (a dormant Wayshrine with its Kindling circle, a cache with loot).
 */
class ContentPrototypeDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path DATA = RESOURCES.resolve("data/agartha");

    private static JsonElement json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file));
    }

    private static List<Path> files(Path dir, String suffix) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(suffix)).sorted().toList();
        }
    }

    @Test void profilesAndDialoguesDecodeAndResolve() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path file : files(DATA.resolve("agartha/npc"), ".json")) {
            NpcProfile profile = NpcProfile.CODEC.parse(JsonOps.INSTANCE, json(file))
                    .getOrThrow(m -> new AssertionError(file + ": " + m));
            Path texture = RESOURCES.resolve("assets/" + profile.texture().getNamespace() + "/" + profile.texture().getPath());
            if (!Files.exists(texture)) problems.add(file.getFileName() + ": missing texture " + texture);
            Path dialogue = DATA.resolve("agartha/dialogue/" + profile.dialogue().getPath() + ".json");
            if (!Files.exists(dialogue)) problems.add(file.getFileName() + ": missing dialogue " + dialogue);
        }
        for (Path file : files(DATA.resolve("agartha/dialogue"), ".json")) {
            // The codec also checks that every opening and choice names a node that exists.
            Dialogue dialogue = Dialogue.CODEC.parse(JsonOps.INSTANCE, json(file))
                    .getOrThrow(m -> new AssertionError(file + ": " + m));
            for (Dialogue.Node node : dialogue.nodes().values()) {
                if (node.choices().size() > 16) problems.add(file.getFileName() + ": too many choices");
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test void everySpeakerHasOnePersonalAnswerPerWorldEnding() throws IOException {
        var lang = json(RESOURCES.resolve("assets/agartha/lang/en_us.json")).getAsJsonObject();
        for (Path file : files(DATA.resolve("agartha/dialogue"), ".json")) {
            var source = json(file).getAsJsonObject();
            Dialogue tree = Dialogue.CODEC.parse(JsonOps.INSTANCE, source).getOrThrow(AssertionError::new);
            Set<String> rites = new TreeSet<>();
            Set<String> answers = new TreeSet<>();
            for (var node : tree.nodes().values()) {
                for (var choice : node.choices()) {
                    for (var condition : choice.when()) {
                        if (condition instanceof DialogueCondition.Ending ending && ending.rite().isPresent()) {
                            String rite = ending.rite().get();
                            assertTrue(rites.add(rite) && !ending.invert(), file + " " + rite);
                            String target = choice.next().orElseThrow();
                            String key = source.getAsJsonObject("nodes").getAsJsonObject(target)
                                    .getAsJsonObject("text").get("translate").getAsString();
                            assertTrue(lang.has(key) && answers.add(lang.get(key).getAsString()), file + " " + key);
                        }
                    }
                }
            }
            assertEquals(Set.of("mend", "wake", "release"), rites, file.toString());
        }
    }

    @Test void ilsaGivesTheSkiffOnlyAfterTheChapter() throws IOException {
        Dialogue ilsa = Dialogue.CODEC.parse(JsonOps.INSTANCE, json(DATA.resolve("agartha/dialogue/elder_ilsa.json")))
                .getOrThrow(AssertionError::new);
        // Every choice that hands out the Skiff for the first time also reports it.
        boolean found = false;
        for (Dialogue.Node node : ilsa.nodes().values()) {
            for (Dialogue.Choice choice : node.choices()) {
                boolean reports = choice.actions().stream().anyMatch(a -> a instanceof DialogueAction.QuestEvent q
                        && q.event().equals(QuestEvents.SKIFF_RECEIVED));
                if (reports) {
                    found = true;
                    assertTrue(choice.actions().stream().anyMatch(a -> a instanceof DialogueAction.GiveItem g
                            && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(g.item().getItem()).equals(ResourceLocation.fromNamespaceAndPath("agartha", "spirit_skiff"))));
                }
            }
        }
        assertTrue(found, "Ilsa gives the Spirit Skiff");
        Dialogue.Opening reward = ilsa.openings().get(1);
        Set<String> needed = new TreeSet<>();
        for (DialogueCondition c : reward.when()) {
            if (c instanceof DialogueCondition.AdvancementDone a && !a.invert()) needed.add(a.id().getPath());
        }
        assertEquals(Set.of("keepers/choose_path", "keepers/spiritwood_staff", "keepers/three_flames"), needed,
                "the reward needs a Path, the staff and three Wayshrines (design §11)");
    }

    @Test void ilsaOnlyHintsAtTheObservatoryRouteAndOffersRecovery() throws IOException {
        Dialogue ilsa = Dialogue.CODEC.parse(JsonOps.INSTANCE, json(DATA.resolve("agartha/dialogue/elder_ilsa.json")))
                .getOrThrow(AssertionError::new);
        var choices = ilsa.nodes().get("hub").choices();
        // The Atlantis observatory opens the Astral road now (SealBlock, StarLensBlock); Ilsa only points there.
        assertTrue(choices.stream().noneMatch(c -> c.actions().stream()
                .anyMatch(a -> a instanceof DialogueAction.DreamUnlock)));
        var hint = choices.stream().filter(c -> "astral_road".equals(c.next().orElse(null))).toList();
        assertEquals(1, hint.size());
        assertTrue(hint.get(0).when().stream().anyMatch(c -> c instanceof DialogueCondition.AdvancementDone a
                && a.invert() && a.id().toString().equals("agartha:keepers/guardian_route")));
        assertTrue(choices.stream().anyMatch(c -> c.actions().stream()
                .anyMatch(a -> a instanceof DialogueAction.DreamStatus) && c.when().stream()
                .anyMatch(condition -> condition instanceof DialogueCondition.AdvancementDone a
                        && !a.invert() && a.id().toString().equals("agartha:keepers/guardian_route"))));
    }

    @Test void guardianJournalMilestonesMatchQuestEvents() throws IOException {
        List<String> names = List.of("guardian_route", "guardian_air", "guardian_mirror", "guardian_fire", "guardian_water", "guardian_victory");
        assertEquals(names, Journal.CHAPTER.subList(Journal.CHAPTER.size() - names.size(), Journal.CHAPTER.size())
                .stream().map(id -> id.getPath().substring("keepers/".length())).toList());
        String parent = "spirit_skiff";
        for (int i = 0; i < names.size(); i++) {
            JsonObject advancement = json(DATA.resolve("advancement/keepers/" + names.get(i) + ".json")).getAsJsonObject();
            assertEquals("agartha:keepers/" + parent, advancement.get("parent").getAsString());
            JsonObject criterion = advancement.getAsJsonObject("criteria").getAsJsonObject("completed");
            assertEquals("agartha:quest", criterion.get("trigger").getAsString());
            JsonObject conditions = criterion.getAsJsonObject("conditions");
            assertEquals(i == 0 ? "guardian_route" : i == 5 ? "guardian_victory" : "guardian_trial", conditions.get("event").getAsString());
            if (i > 0 && i < 5) assertEquals(i, conditions.get("value").getAsInt());
            parent = names.get(i);
        }
    }

    @Test void questEventsAndAdvancementsAgree() throws IOException {
        // Events the code fires, plus the ones dialogue fires by name.
        Set<String> fired = new TreeSet<>(Set.of(QuestEvents.MET_ILSA, QuestEvents.PATH_AWAKENED,
                QuestEvents.WAYSHRINE_KINDLED, QuestEvents.SKIFF_RECEIVED, QuestEvents.DEER_LED,
                "guardian_route", "guardian_trial", "guardian_victory", QuestEvents.SKIFF_DIVED,
                QuestEvents.AGARTHA_TRAVEL, QuestEvents.SHRINE_WOKEN_AT_NIGHT, QuestEvents.NIGHTS_AWAKE,
                QuestEvents.SOUNDING_BOTTOMLESS, QuestEvents.ROPE_DESCENT, QuestEvents.THRONE_SAT,
                "a_spectre_is_haunting_agartha", "hier_kommt_die_sonne", "history_never_ends",
                "icarus_was_right", "negatur_argumentum", "nothing_ever_happens", "past_and_present",
                "the_divine_right_of_kings", "the_gig_economy", "the_king_is_dead", "the_last_human",
                "the_man_who_sold_the_world", "world_peace", "seventh_vigil", "crowned",
                "ending_wake", "ending_release", dev.agartha.boss.SkyCastle.VICTORY_EVENT,
                dev.agartha.vril.Spells.RIDING_THE_TIGER));
        Pattern event = Pattern.compile("\"event\"\\s*:\\s*\"([a-z_]+)\"");
        for (Path file : files(DATA.resolve("agartha/dialogue"), ".json")) {
            Matcher m = event.matcher(Files.readString(file));
            while (m.find()) fired.add(m.group(1));
        }
        List<String> problems = new ArrayList<>();
        Set<String> referenced = new TreeSet<>();
        for (Path file : files(DATA.resolve("advancement/keepers"), ".json")) {
            JsonObject adv = json(file).getAsJsonObject();
            for (var criterion : adv.getAsJsonObject("criteria").entrySet()) {
                JsonObject c = criterion.getValue().getAsJsonObject();
                if (c.get("trigger").getAsString().equals("agartha:quest")) {
                    String name = c.getAsJsonObject("conditions").get("event").getAsString();
                    if (!fired.contains(name)) problems.add(file.getFileName() + ": nothing fires " + name);
                    referenced.add(name);
                }
            }
            if (adv.has("parent")) {
                String parent = adv.get("parent").getAsString().replace("agartha:", "");
                if (!Files.exists(DATA.resolve("advancement/" + parent + ".json"))) {
                    problems.add(file.getFileName() + ": missing parent " + parent);
                }
            }
        }
        for (String e : fired) if (!referenced.contains(e)) problems.add("no advancement listens for " + e);
        // The journal lists only advancements that exist.
        for (ResourceLocation id : concat(Journal.CHAPTER, Journal.DISCOVERIES)) {
            if (!Files.exists(DATA.resolve("advancement/" + id.getPath() + ".json"))) problems.add("journal: " + id);
        }
        // Dialogue conditions name advancements that exist.
        Pattern adv = Pattern.compile("\"id\"\\s*:\\s*\"agartha:(keepers/[a-z_]+)\"");
        for (Path file : files(DATA.resolve("agartha/dialogue"), ".json")) {
            Matcher m = adv.matcher(Files.readString(file));
            while (m.find()) {
                if (!Files.exists(DATA.resolve("advancement/" + m.group(1) + ".json"))) {
                    problems.add(file.getFileName() + ": unknown advancement " + m.group(1));
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    private static List<ResourceLocation> concat(List<ResourceLocation> a, List<ResourceLocation> b) {
        List<ResourceLocation> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    private static CompoundTag template(String name) throws IOException {
        return NbtIo.readCompressed(DATA.resolve("structure/" + name + "/" + name + ".nbt"), NbtAccounter.unlimitedHeap());
    }

    /** Block names (with properties, as "name[k=v,...]") at each position of a template. */
    private static List<String> blocks(CompoundTag template) {
        var palette = template.getList("palette", Tag.TAG_COMPOUND);
        List<String> out = new ArrayList<>();
        for (Tag t : template.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) t;
            CompoundTag state = palette.getCompound(block.getInt("state"));
            out.add(state.getString("Name") + state.getCompound("Properties"));
        }
        return out;
    }

    @Test void wayshrineSiteHoldsADormantShrineAndItsKindlingCircle() throws IOException {
        CompoundTag site = template("vael_wayshrine_site");
        assertEquals(4790, site.getInt("DataVersion"), "templates are saved for Minecraft 26.1.2");
        List<String> blocks = blocks(site);
        assertEquals(1, blocks.stream().filter(b -> b.startsWith("agartha:wayshrine{")).count());
        assertTrue(blocks.stream().anyMatch(b -> b.startsWith("agartha:wayshrine{") && b.contains("limit:\"0\"")
                && b.contains("lit:\"false\"")), "a dormant shrine whose Kindling limit is rolled on first use");
        assertEquals(1, blocks.stream().filter(b -> b.startsWith("agartha:offering_bowl")).count());
        assertEquals(4, blocks.stream().filter(b -> b.startsWith("minecraft:candle{")).count(), "four candles");
        assertTrue(blocks.stream().anyMatch(b -> b.startsWith("agartha:vril_crystal") && b.contains("charge:\"4\"")));
        assertCacheLoot(site, "vael_wayshrine_site");
    }

    @Test void outpostHasACacheWithItsRecord() throws IOException {
        CompoundTag outpost = template("abandoned_vael_outpost");
        assertEquals(4790, outpost.getInt("DataVersion"));
        assertCacheLoot(outpost, "abandoned_vael_outpost");
        String loot = Files.readString(DATA.resolve("loot_table/chests/abandoned_vael_outpost.json"));
        assertTrue(loot.contains("minecraft:written_book"), "a readable record");
        assertTrue(loot.contains("agartha:deepwheat_seeds"), "a few Deepwheat seeds (design §9)");
        assertTrue(blocks(outpost).stream().anyMatch(b -> b.startsWith("minecraft:furnace")), "the stove the roster mentions");
    }

    @Test void spiritDeerCanBeFedFromEarlyLoot() throws IOException {
        // The food tag names real items, and a Wayshrine site's cache always holds some.
        JsonObject tag = json(DATA.resolve("tags/item/spirit_deer_food.json")).getAsJsonObject();
        List<String> foods = new ArrayList<>();
        tag.getAsJsonArray("values").forEach(v -> foods.add(v.getAsString()));
        assertEquals(List.of("agartha:deepwheat", "agartha:spirit_bloom"), foods);
        for (String food : foods) {
            String path = food.substring("agartha:".length());
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/items/" + path + ".json")), food);
        }
        JsonObject loot = json(DATA.resolve("loot_table/chests/vael_wayshrine_site.json")).getAsJsonObject();
        boolean guaranteed = false;
        for (var pool : loot.getAsJsonArray("pools")) {
            JsonObject p = pool.getAsJsonObject();
            if (p.has("conditions") || p.getAsJsonArray("entries").size() != 1) continue;
            if (p.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString().equals("agartha:deepwheat")) {
                guaranteed = true;
            }
        }
        assertTrue(guaranteed, "every shrine-site cache holds deer food");
    }

    @Test void everyJournalEntryHasPageText() throws IOException {
        JsonObject lang = json(RESOURCES.resolve("assets/agartha/lang/en_us.json")).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        for (ResourceLocation id : concat(Journal.CHAPTER, Journal.DISCOVERIES)) {
            if (!lang.has(Journal.detailKey(id))) missing.add(Journal.detailKey(id));
        }
        for (String key : List.of("screen.agartha.journal.page", "screen.agartha.journal.state.done",
                "screen.agartha.journal.state.current", "screen.agartha.journal.state.found",
                "screen.agartha.journal.progress.shrines")) {
            if (!lang.has(key)) missing.add(key);
        }
        assertEquals(List.of(), missing);
        // "Three Flames" in the journal and the Kindling message count to the advancement's goal.
        JsonObject flames = json(DATA.resolve("advancement/keepers/three_flames.json")).getAsJsonObject();
        assertEquals(Journal.SHRINES_FOR_THREE_FLAMES, flames.getAsJsonObject("criteria").getAsJsonObject("kindled")
                .getAsJsonObject("conditions").getAsJsonObject("value").get("min").getAsInt());
    }

    private static void assertCacheLoot(CompoundTag template, String name) {
        boolean found = false;
        for (Tag t : template.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag nbt = ((CompoundTag) t).getCompound("nbt");
            String table = nbt.getString("LootTable");
            if (table.isEmpty()) continue;
            found = true;
            assertEquals("agartha:chests/" + name, table);
            assertTrue(Files.exists(DATA.resolve("loot_table/chests/" + name + ".json")));
        }
        assertTrue(found, name + " has a cache");
    }

    @Test void entityModelsExist() {
        for (String id : List.of("creature/spirit_deer", "creature/hollowed", "npc/humanoid", "vehicle/spirit_skiff")) {
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/geo/entity/" + id + ".geo.json")), id);
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/animations/entity/" + id + ".animation.json")), id);
        }
        for (String tex : List.of("creature/spirit_deer", "creature/hollowed", "creature/vril_steed", "vehicle/spirit_skiff")) {
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/textures/entity/" + tex + ".png")), tex);
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/textures/entity/" + tex + "_glow.png")), tex);
        }
    }

    @Test void compassDirectionsFollowMinecraftYaw() {
        assertEquals("south", DialogueAction.PointTo.direction(0, 10));
        assertEquals("north", DialogueAction.PointTo.direction(0, -10));
        assertEquals("east", DialogueAction.PointTo.direction(10, 0));
        assertEquals("west", DialogueAction.PointTo.direction(-10, 0));
        assertEquals("northeast", DialogueAction.PointTo.direction(10, -10));
        assertEquals("southwest", DialogueAction.PointTo.direction(-10, 10));
    }
}
