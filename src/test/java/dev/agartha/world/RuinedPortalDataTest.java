package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class RuinedPortalDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path DATA = RESOURCES.resolve("data/agartha");

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    @Test void allPoolVariantsHaveBrokenPaleArchesAndOvergrowth() throws Exception {
        var pool = json(DATA.resolve("worldgen/template_pool/ruined_portal.json"));
        assertEquals(2, pool.getAsJsonArray("elements").size());
        for (var entry : pool.getAsJsonArray("elements")) {
            var location = entry.getAsJsonObject().getAsJsonObject("element").get("location").getAsString();
            var template = NbtIo.readCompressed(DATA.resolve("structure/" + location.split(":")[1] + ".nbt"),
                    NbtAccounter.unlimitedHeap());
            var palette = template.getList("palette", Tag.TAG_COMPOUND);
            var materials = new HashSet<String>();
            var occupied = new HashSet<String>();
            for (var tag : template.getList("blocks", Tag.TAG_COMPOUND)) {
                var block = (CompoundTag) tag;
                var name = palette.getCompound(block.getInt("state")).getString("Name");
                materials.add(name);
                if (!name.equals("minecraft:air")) occupied.add(block.getList("pos", Tag.TAG_INT).toString());
            }
            assertTrue(materials.containsAll(java.util.Set.of("minecraft:quartz_pillar", "minecraft:moss_block",
                    "agartha:vael_stone_mossy", "minecraft:vine", "minecraft:azalea_leaves")));
            assertFalse(materials.contains("minecraft:nether_portal"));
            assertFalse(occupied.contains("[6,3,6]"), "Opening must remain passable");
            assertFalse(occupied.contains("[9,7,6]"), "Upper corner must remain broken");
        }
    }

    @Test void discoveryTargetsTheGeneratedStructureInAgartha() throws Exception {
        var advancement = json(DATA.resolve("advancement/keepers/steiners_gate.json"));
        var found = advancement.getAsJsonObject("criteria").getAsJsonObject("found");
        assertEquals("minecraft:location", found.get("trigger").getAsString());
        var location = found.getAsJsonObject("conditions").getAsJsonArray("player").get(0)
                .getAsJsonObject().getAsJsonObject("predicate").getAsJsonObject("location");
        assertEquals("agartha:ruined_portal", location.get("structures").getAsString());
        assertEquals("agartha:agartha", location.get("dimension").getAsString());
        var lang = json(RESOURCES.resolve("assets/agartha/lang/en_us.json"));
        assertEquals("Steiners;Gate", lang.get("advancement.agartha.keepers.steiners_gate.title").getAsString());
        var structure = json(DATA.resolve("worldgen/structure/ruined_portal.json"));
        assertTrue(structure.get("grounded").getAsBoolean());
        var biomes = json(DATA.resolve("tags/worldgen/biome/has_structure/ruined_portal.json"));
        for (var biome : biomes.getAsJsonArray("values")) {
            assertTrue(Files.exists(DATA.resolve("worldgen/biome/" + biome.getAsString().split(":")[1] + ".json")));
        }
    }
}
