package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Every boss verse and relic has its icon, model, text and (relics) Curios slot. */
class BossRewardsDataTest {
    private static final Path RES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Map<String, String> RELIC_SLOTS = Map.of(
            "sunwarden_signet", "ring", "threshold_ward", "necklace", "hollow_court_bracelet", "bracelet",
            "galefeather_cloak", "back", "corona_charm", "charm");
    private static final String[] VERSES = {"ember_verse", "threshold_verse", "hollow_verse", "sky_verse"};

    @Test void relicsAreTaggedForTheirCuriosSlot() throws IOException {
        for (var entry : RELIC_SLOTS.entrySet()) {
            var tag = JsonParser.parseString(Files.readString(RES.resolve("data/curios/tags/item/" + entry.getValue() + ".json")))
                    .getAsJsonObject().getAsJsonArray("values");
            assertTrue(tag.toString().contains("\"agartha:" + entry.getKey() + "\""), entry.getKey());
        }
    }

    @Test void everyVerseAndRelicHasAssetsAndText() throws IOException {
        var lang = JsonParser.parseString(Files.readString(RES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        var ids = new java.util.ArrayList<>(RELIC_SLOTS.keySet());
        ids.addAll(java.util.List.of(VERSES));
        for (String id : ids) {
            assertTrue(Files.exists(RES.resolve("assets/agartha/items/" + id + ".json")), id);
            assertTrue(Files.exists(RES.resolve("assets/agartha/models/item/" + id + ".json")), id);
            assertTrue(Files.exists(RES.resolve("assets/agartha/textures/item/" + id + ".png")), id);
            assertTrue(lang.has("item.agartha." + id) && lang.has("item.agartha." + id + ".desc"), id);
        }
        assertEquals(4, VERSES.length, "one verse per keeper of the Sun-Song");
    }
}
