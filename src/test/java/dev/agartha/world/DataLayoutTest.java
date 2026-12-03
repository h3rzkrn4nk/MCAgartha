package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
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
}
