package dev.agartha.npc;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NpcTradeTablesTest {
    private static final Path DATA = Path.of(System.getProperty("agartha.resources", "src/main/resources"), "data/agartha/agartha");

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    @Test void everyNpcTradesAndNoTwoSellTheSameThing() throws IOException {
        Map<String, String> seller = new HashMap<>();
        try (var profiles = Files.list(DATA.resolve("npc"))) {
            for (Path profile : profiles.toList()) {
                String name = profile.getFileName().toString().replace(".json", "");
                JsonObject p = read(profile);
                assertTrue(p.has("trades"), name + " has no trades");
                JsonObject table = read(DATA.resolve("npc_trades").resolve(p.get("trades").getAsString().split(":")[1] + ".json"));
                int buys = 0, sells = 0;
                for (var e : table.getAsJsonArray("offers")) {
                    JsonObject o = e.getAsJsonObject();
                    String result = o.getAsJsonObject("result").get("id").getAsString();
                    if (result.equals("minecraft:emerald")) { buys++; continue; }
                    sells++;
                    assertEquals("minecraft:emerald", o.getAsJsonObject("cost").get("id").getAsString(), name + " sells " + result + " for emeralds");
                    String key = result + (o.getAsJsonObject("result").has("components") ? o.getAsJsonObject("result").get("components").toString() : "");
                    String before = seller.put(key, name);
                    assertNull(before, result + " is sold by both " + before + " and " + name);
                }
                assertTrue(buys >= 1, name + " buys nothing");
                assertTrue(sells >= 3, name + " sells too little");
            }
        }
    }

    @Test void demandRaisesPricesWithinBounds() {
        assertEquals(1, NpcTrades.price(1, 2), "a single emerald stays one");
        assertEquals(4, NpcTrades.price(4, 0));
        assertEquals(5, NpcTrades.price(4, 1));
        assertEquals(6, NpcTrades.price(4, 2));
        assertEquals(6, NpcTrades.price(4, 9), "demand is capped");
        assertEquals(1, NpcTrades.nextDemand(0, true));
        assertEquals(NpcTrades.MAX_DEMAND, NpcTrades.nextDemand(NpcTrades.MAX_DEMAND, true));
        assertEquals(0, NpcTrades.nextDemand(0, false));
    }
}
