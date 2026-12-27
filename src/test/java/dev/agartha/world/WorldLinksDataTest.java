package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Strongholds and Overworld traders in Agartha. */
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

    @Test void everyTradeOfTheOverworldTraderExists() throws Exception {
        for (String set : List.of("saplings", "plants", "materials")) {
            JsonObject trades = json("agartha/trade_set/overworld_trader/" + set + ".json");
            assertEquals("#agartha:overworld_trader/" + set, trades.get("trades").getAsString());
            var pool = json("agartha/tags/villager_trade/overworld_trader/" + set + ".json").getAsJsonArray("values");
            assertTrue(pool.size() > trades.get("amount").getAsInt(), "a choice of " + set);
            for (var trade : pool) {
                String id = trade.getAsString();
                if (id.startsWith("agartha:")) assertTrue(Files.exists(DATA.resolve("agartha/villager_trade/" + id.substring(8) + ".json")), id);
            }
        }
    }
}
