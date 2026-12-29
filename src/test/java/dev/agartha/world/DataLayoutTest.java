package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.tags.BlockTags;
import org.junit.jupiter.api.Test;

/** Since Minecraft 1.21 data folders are singular (tags/block, recipe, advancement...). The
 *  old plural folders still load without error but are silently ignored. */
class DataLayoutTest {
    private static final Set<String> LEGACY = Set.of("blocks", "items", "entity_types", "fluids", "game_events",
            "functions", "recipes", "advancements", "loot_tables", "predicates", "item_modifiers", "structures");

    @Test void noLegacyPluralDataFolders() throws IOException {
        Path data = BiomeTestData.RESOURCES.resolve("data");
        try (Stream<Path> dirs = Files.walk(data)) {
            List<String> legacy = dirs.filter(Files::isDirectory)
                    .filter(d -> LEGACY.contains(d.getFileName().toString()))
                    // Only data-pack folders: data/<namespace>/<folder> or data/<namespace>/tags/<folder>.
                    .filter(d -> data.relativize(d).getNameCount() == 2
                            || data.relativize(d).getNameCount() == 3 && d.getParent().getFileName().toString().equals("tags"))
                    .map(d -> data.relativize(d).toString()).sorted().toList();
            assertEquals(List.of(), legacy);
        }
    }

    /** Snow asks one list which blocks it can't lie on. If the game renames that list, the old file loads and does nothing. */
    @Test void snowDoesNotSettleOnGlass() throws IOException {
        String list = BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON.location().getPath();
        Path file = BiomeTestData.RESOURCES.resolve("data/minecraft/tags/block/" + list + ".json");
        assertTrue(Files.readString(file).contains("\"#c:glass_blocks\""));
    }

    @Test void returnPlatformPadsDropNothingSinceTheyRespawn() throws java.io.IOException {
        var loot=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(
                System.getProperty("agartha.resources","src/main/resources"),"data/agartha/loot_table/blocks/seam_ring_rim.json"))).getAsJsonObject();
        var pool=loot.getAsJsonArray("pools").get(0).getAsJsonObject();
        var condition=pool.getAsJsonArray("conditions").get(0).getAsJsonObject();
        org.junit.jupiter.api.Assertions.assertEquals("minecraft:block_state_property",condition.get("condition").getAsString());
        org.junit.jupiter.api.Assertions.assertEquals("false",condition.getAsJsonObject("properties").get("is_pad").getAsString(),
                "only a rim the player placed drops itself; the return platform pad is rebuilt and drops nothing");
    }
}
