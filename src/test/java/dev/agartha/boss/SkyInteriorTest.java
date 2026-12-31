package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

class SkyInteriorTest {
    /** A cell as text, and its loot table ("" without one). */
    private record Cell(String state, String loot) {}

    private static java.io.InputStream open(String path) { return SkyInteriorTest.class.getResourceAsStream(path); }

    private static Map<BlockPos, Cell> template(String name, BlockPos corner) throws IOException {
        try (var in = open("/data/agartha/structure/castle_in_the_sky/" + name + ".nbt")) {
            assertNotNull(in, name + ".nbt is missing");
            var tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            var palette = tag.getListOrEmpty("palette");
            var states = new java.util.ArrayList<String>();
            for (int i = 0; i < palette.size(); i++) {
                var entry = palette.getCompoundOrEmpty(i);
                var properties = entry.getCompoundOrEmpty("Properties");
                states.add(entry.getStringOr("Name", "") + properties.keySet().stream().sorted()
                        .map(k -> k + "=" + properties.getStringOr(k, "")).collect(Collectors.joining(",", "[", "]")));
            }
            var out = new HashMap<BlockPos, Cell>();
            for (var entry : tag.getListOrEmpty("blocks")) {
                var block = (CompoundTag) entry;
                var pos = block.getListOrEmpty("pos");
                out.put(new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0)).offset(corner),
                        new Cell(states.get(block.getIntOr("state", 0)), block.getCompoundOrEmpty("nbt").getStringOr("LootTable", "")));
            }
            return out;
        }
    }

    private static boolean container(String state) {
        return state.startsWith("minecraft:chest[") || state.startsWith("minecraft:trapped_chest[") || state.startsWith("minecraft:barrel[");
    }

    /** The tiles hold the interior, none of the builder's command blocks is left, and every chest and barrel has loot. */
    @Test void tilesHoldTheInterior() throws Exception {
        var interior = template("interior", BlockPos.ZERO);
        assertEquals(interior.keySet(), template("under_interior", BlockPos.ZERO).keySet());
        var tiles = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(open("/data/agartha/structure/castle_in_the_sky/tiles.json")))
                .getAsJsonObject().getAsJsonArray("tiles");
        int found = 0, commands = 0;
        var bare = new HashSet<BlockPos>();
        var unknown = new java.util.TreeSet<String>();  // the game places a block it doesn't know as air
        for (var entry : tiles) {
            int x = entry.getAsJsonArray().get(0).getAsInt(), z = entry.getAsJsonArray().get(1).getAsInt();
            for (var cell : template("tile_" + x + "_" + z, new BlockPos(x * 16, 0, z * 16)).entrySet()) {
                String state = cell.getValue().state();
                if (state.contains("command_block")) commands++;
                String block = state.substring(0, state.indexOf('['));
                if (block.startsWith("minecraft:") && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.parse(block))) unknown.add(block);
                if (container(state) && cell.getValue().loot().isEmpty()) bare.add(cell.getKey());
                Cell built = interior.get(cell.getKey());
                if (built == null) continue;
                assertEquals(built, cell.getValue(), cell.getKey().toString());
                found++;
            }
        }
        assertEquals(interior.size(), found);
        assertEquals(0, commands, "command blocks");
        assertEquals(Set.of(), unknown, "blocks this version of the game doesn't have");
        assertEquals(Set.of(), bare, "chests and barrels without loot");
    }

    @Test void theInteriorLeavesTheRingAndTheArchiveAlone() throws Exception {
        var interior = template("interior", BlockPos.ZERO).keySet();
        assertTrue(java.util.Collections.disjoint(interior, template("sky_archive", SkyArchive.CORNER).keySet()));
        for (var cache : SkyCastle.CACHES) assertFalse(interior.contains(cache.offset()), cache.name());
    }

    /** Every loot table a chest names is there, gives something, and names only items the mod or the game has. */
    @Test void everyLootTableIsThere() throws Exception {
        var tables = template("interior", BlockPos.ZERO).values().stream().map(Cell::loot).filter(t -> !t.isEmpty()).collect(Collectors.toSet());
        assertTrue(tables.size() > 20, tables.toString());
        for (String table : tables) {
            String path = "/data/agartha/loot_table/" + table.replace("agartha:", "") + ".json";
            try (var in = open(path)) {
                assertNotNull(in, path);
                var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
                assertEquals(table, json.get("random_sequence").getAsString());
                for (var pool : json.getAsJsonArray("pools")) for (var entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                    if (!entry.getAsJsonObject().has("name")) continue;
                    String item = entry.getAsJsonObject().get("name").getAsString();
                    if (item.startsWith("minecraft:")) assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.Identifier.parse(item)), table + ": " + item);
                    if (item.startsWith("agartha:")) assertNotNull(open("/assets/agartha/items/" + item.substring(8) + ".json"), table + ": " + item);
                }
            }
        }
        assertEquals(List.of(), tables.stream().filter(t -> !t.startsWith("agartha:chests/castle_in_the_sky/")).toList());
    }
}
