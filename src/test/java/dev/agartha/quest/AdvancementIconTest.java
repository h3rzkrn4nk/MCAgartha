package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Every advancement has an icon of its own (dev/asset-generators/advancement_icons.py), shown by the hidden item
 *  agartha:advancement_icon (tools/port_to_1_21_1.py). */
class AdvancementIconTest {
    private static final Path RES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    @Test void everyAdvancementHasItsOwnIcon() throws Exception {
        var seen = new HashMap<String, String>();
        var models = new HashMap<Integer, String>();
        for (var override : JsonParser.parseString(Files.readString(RES.resolve("assets/agartha/models/item/advancement_icon.json")))
                .getAsJsonObject().getAsJsonArray("overrides")) {
            JsonObject entry = override.getAsJsonObject();
            models.put(entry.getAsJsonObject("predicate").get("minecraft:custom_model_data").getAsInt(), entry.get("model").getAsString());
        }
        try (var files = Files.walk(RES.resolve("data/agartha/advancement"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json") && !f.toString().contains("recipes")).sorted().toList()) {
                JsonObject data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (!data.has("display")) continue;
                String id = file.getFileName().toString().replace(".json", "");
                JsonObject icon = data.getAsJsonObject("display").getAsJsonObject("icon");
                assertTrue(icon.has("components"), id + " has a plain item for an icon: run tools/port_to_1_21_1.py");
                assertEquals("agartha:advancement_icon", icon.get("id").getAsString(), id);
                assertEquals("agartha:item/advancement/" + id,
                        models.get(icon.getAsJsonObject("components").get("minecraft:custom_model_data").getAsInt()), id);
                Path assets = RES.resolve("assets/agartha");
                assertTrue(Files.readString(assets.resolve("models/item/advancement/" + id + ".json")).contains("agartha:item/advancement/" + id), id);
                var image = ImageIO.read(assets.resolve("textures/item/advancement/" + id + ".png").toFile());
                assertEquals(16, image.getWidth(), id);
                assertEquals(16, image.getHeight(), id);
                var pixels = java.util.Arrays.toString(image.getRGB(0, 0, 16, 16, null, 0, 16));
                assertNull(seen.put(pixels, id), id + " looks like another icon");
            }
        }
        assertTrue(seen.size() >= 62, seen.size() + " icons");
    }
}
