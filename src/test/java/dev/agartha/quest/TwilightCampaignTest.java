package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.agartha.boss.AvatarFight;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.Test;

class TwilightCampaignTest {
    private static final Path RES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static final RegistryOps<com.google.gson.JsonElement> OPS = RegistryOps.create(JsonOps.INSTANCE, VanillaRegistries.createLookup());

    private static QuestDef quest(String id) throws Exception {
        var data = JsonParser.parseString(Files.readString(RES.resolve("data/agartha/agartha/quest/" + id + ".json")));
        return QuestDef.CODEC.parse(OPS, data).getOrThrow(message -> new IllegalStateException(id + ": " + message));
    }

    @Test void eachSponsorLeadsToTheMatchingTrialAndPermanentVigil() throws Exception {
        for (var ending : AvatarFight.Ending.values()) {
            var route = quest(ending.id);
            assertEquals(2, route.steps().size());
            assertEquals(QuestDef.Type.EVENT, route.steps().getFirst().type());
            assertEquals("avatar_" + ending.id, route.steps().getFirst().target());
            var vigil = route.steps().getLast();
            assertEquals(QuestDef.Type.VIGIL, vigil.type());
            assertEquals(300, vigil.count());
            assertEquals("agartha:heart_of_the_sun", vigil.at().orElseThrow());
            assertEquals(ending.id, route.rewards().ending().orElseThrow());
            assertEquals(switch (ending) {
                case MEND -> "elder_ilsa";
                case WAKE -> "brann";
                case RELEASE -> "penitent";
            }, route.giver().orElseThrow().getPath());
        }
    }

    @Test void inheritanceIsOptionalAndTheJournalClosesOnAnOrdinaryCompass() throws Exception {
        var oath = quest("the_seventh_vigil");
        assertEquals("seventh_vigil", oath.steps().getFirst().target());
        assertTrue(oath.rewards().flags().contains("seventh_vigil"));
        assertTrue(oath.rewards().ending().isEmpty());
        assertEquals(3, quest("the_three_proofs").requires().size());
        var last = quest("the_next_sounding").steps().getFirst();
        assertEquals(QuestDef.Type.HAVE, last.type());
        assertEquals("minecraft:compass", last.target());
    }

    @Test void allQuestPagesAndIconsResolve() throws Exception {
        var lang = JsonParser.parseString(Files.readString(RES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        try (var files = Files.list(RES.resolve("data/agartha/agartha/quest"))) {
            for (var file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String id = file.getFileName().toString().replace(".json", "");
                var data = quest(id);
                String prefix = "quest.agartha." + id + ".";
                for (String part : new String[]{"title", "offer", "done"})
                    assertTrue(lang.has(prefix + part), prefix + part);
                for (int i = 0; i < data.steps().size(); i++) {
                    var step = data.steps().get(i);
                    assertTrue(lang.has(prefix + "step." + i), id);
                    if (step.type() == QuestDef.Type.TALK) {
                        for (var npc : step.npc()) {
                            String key = prefix + "talk." + i + "." + npc.getPath();
                            assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), key);
                        }
                    }
                    for (String option : step.options()) {
                        assertTrue(lang.has(prefix + "option." + option), id);
                        assertTrue(lang.has(prefix + "reply." + option), id);
                    }
                }
                assertTrue(BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(data.icon())), id);
            }
        }
    }
}
