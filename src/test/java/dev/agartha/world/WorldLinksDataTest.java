package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Strongholds in Agartha. The traders' offers are Java on 1.21.1: WorldLinksValidation checks them. */
class WorldLinksDataTest {
    private static final Path DATA = Path.of(System.getProperty("agartha.resources", "src/main/resources")).resolve("data");

    private static JsonObject json(String path) throws Exception {
        return JsonParser.parseString(Files.readString(DATA.resolve(path))).getAsJsonObject();
    }

    /** A biome of the Overworld in this tag would start Agartha's strongholds there as well. */
    @Test void strongholdsStandOnlyInAgarthasOwnBiomes() throws Exception {
        for (var biome : json("agartha/tags/worldgen/biome/has_structure/stronghold.json").getAsJsonArray("values")) {
            assertTrue(biome.getAsString().startsWith("agartha:"), biome.getAsString());
            assertTrue(Files.exists(DATA.resolve("agartha/worldgen/biome/" + biome.getAsString().substring(8) + ".json")), biome.getAsString());
        }
        for (var other : json("agartha/worldgen/structure/stronghold.json").getAsJsonArray("avoid")) {
            String set = other.getAsJsonObject().get("set").getAsString();
            assertTrue(Files.exists(DATA.resolve("agartha/worldgen/structure_set/" + set.substring(8) + ".json")), set);
        }
    }

    @Test void eyesOfEnderFindThem() throws Exception {
        assertTrue(json("minecraft/tags/worldgen/structure/eye_of_ender_located.json").getAsJsonArray("values").toString().contains("agartha:stronghold"));
    }
}
