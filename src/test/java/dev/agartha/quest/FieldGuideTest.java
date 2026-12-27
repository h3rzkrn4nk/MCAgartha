package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The journal's guide knows every biome and creature and has something to say about each. */
class FieldGuideTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
    }

    @Test void everyBiomeHasAPage() throws IOException {
        Set<String> biomes;
        try (var files = Files.list(RESOURCES.resolve("data/agartha/worldgen/biome"))) {
            biomes = files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".json"))
                    .map(name -> name.substring(0, name.length() - 5)).collect(Collectors.toCollection(TreeSet::new));
        }
        var dimension = JsonParser.parseString(Files.readString(RESOURCES.resolve("data/agartha/dimension/agartha.json"))).getAsJsonObject();
        Set<String> used = new TreeSet<>();
        for (var entry : dimension.getAsJsonObject("generator").getAsJsonObject("biome_source").getAsJsonArray("biomes")) {
            String id = entry.getAsJsonObject().get("biome").getAsString();
            if (id.startsWith("agartha:")) used.add(id.substring(8));
        }
        assertEquals(used, new TreeSet<>(FieldGuide.BIOMES.keySet()));
        assertTrue(biomes.containsAll(used));
    }

    @Test void everyPageHasItsTexts() throws IOException {
        var lang = lang();
        for (String biome : FieldGuide.BIOMES.keySet()) {
            assertTrue(lang.has("biome.agartha." + biome), biome);
            assertTrue(lang.has("guide.agartha.biome." + biome), biome);
        }
        for (String creature : FieldGuide.CREATURES.keySet()) {
            assertTrue(lang.has("entity.agartha." + creature), creature);
            assertTrue(lang.has("guide.agartha.creature." + creature), creature);
        }
    }

    @Test void iconsAreRealItems() {
        for (var icons : java.util.List.of(FieldGuide.BIOMES, FieldGuide.CREATURES)) for (String icon : icons.values()) {
            if (!icon.startsWith("agartha:")) continue;
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/items/" + icon.substring(8) + ".json")), icon);
        }
    }
}
