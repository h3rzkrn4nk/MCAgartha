package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import org.junit.jupiter.api.Test;

class AdventureAdvancementDataTest {
    private static final Path RES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static JsonObject json(Path file) throws Exception {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @Test void vanillaTamingExcludesOnlyWolvesInAgartha() throws Exception {
        var data = json(RES.resolve("data/minecraft/advancement/husbandry/tame_an_animal.json"));
        var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        assertTrue(Advancement.CODEC.parse(ops, data).isSuccess());
        assertEquals("minecraft:husbandry/root", data.get("parent").getAsString());
        var criterion = data.getAsJsonObject("criteria").getAsJsonObject("tamed_animal");
        assertEquals("minecraft:tame_animal", criterion.get("trigger").getAsString());
        var conditions = criterion.getAsJsonObject("conditions").getAsJsonArray("entity");
        assertEquals(1, conditions.size());
        var exclusion = conditions.get(0).getAsJsonObject();
        assertEquals("minecraft:inverted", exclusion.get("condition").getAsString());
        var term = exclusion.getAsJsonObject("term");
        assertEquals("minecraft:entity_properties", term.get("condition").getAsString());
        assertEquals("this", term.get("entity").getAsString());
        var predicate = term.getAsJsonObject("predicate");
        assertEquals("minecraft:wolf", predicate.get("type").getAsString());
        assertEquals("agartha:agartha", predicate.getAsJsonObject("location").get("dimension").getAsString());
    }

    @Test void newAdvancementsHaveNamesIconsAndValidCriteria() throws Exception {
        var ops = RegistryOps.create(JsonOps.INSTANCE, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        var lang = json(RES.resolve("assets/agartha/lang/en_us.json"));
        for (String name : List.of("the_boy_in_the_bubble", "a_seed_fallen_to_earth", "regained_dynamism",
                "glow_in_the_dark", "children_who_chase_lost_voices", "night_owls", "dogwhistler")) {
            var data = json(RES.resolve("data/agartha/advancement/keepers/" + name + ".json"));
            var display = data.getAsJsonObject("display");
            assertTrue(display.get("hidden").getAsBoolean(), "Unearned advancement must stay hidden: " + name);
            for (String text : List.of("title", "description")) {
                assertTrue(lang.has(display.getAsJsonObject(text).get("translate").getAsString()));
            }
            var icon = net.minecraft.resources.ResourceLocation.parse(display.getAsJsonObject("icon").get("id").getAsString());
            assertTrue(BuiltInRegistries.ITEM.containsKey(icon), "Missing icon: " + name);
            if (!name.equals("children_who_chase_lost_voices")) {
                assertTrue(Advancement.CODEC.parse(ops, data).isSuccess(), name + ": " + Advancement.CODEC.parse(ops, data));
            } else {
                // The unit-test registry has no datapack structures. Check the custom location against its resource.
                assertTrue(Files.exists(RES.resolve("data/agartha/worldgen/structure/castle_in_the_sky.json")));
                assertTrue(data.toString().contains("agartha:castle_in_the_sky"));
            }
        }
        var planted = criterion("a_seed_fallen_to_earth");
        assertEquals("minecraft:placed_block", planted.get("trigger").getAsString());
        assertEquals("agartha:deepwheat", planted.getAsJsonObject("conditions").getAsJsonArray("location")
                .get(0).getAsJsonObject().get("block").getAsString());
        var tamed = criterion("dogwhistler").getAsJsonObject("conditions");
        assertEquals("minecraft:wolf", tamed.getAsJsonObject("entity").get("type").getAsString());
        assertEquals("agartha:agartha", tamed.getAsJsonArray("player").get(0).getAsJsonObject()
                .getAsJsonObject("predicate").getAsJsonObject("location").get("dimension").getAsString());
        assertEquals(20_000, minimum("regained_dynamism"));
        assertEquals(14, minimum("night_owls"));
    }

    private static JsonObject criterion(String name) throws Exception {
        return json(RES.resolve("data/agartha/advancement/keepers/" + name + ".json"))
                .getAsJsonObject("criteria").getAsJsonObject("completed");
    }
    private static int minimum(String name) throws Exception {
        return criterion(name).getAsJsonObject("conditions").getAsJsonObject("value").get("min").getAsInt();
    }
}
