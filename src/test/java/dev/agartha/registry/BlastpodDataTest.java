package dev.agartha.registry;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.CropBlock;
import org.junit.jupiter.api.Test;

/** The Blastpod has every file it needs, and they agree with {@link BlastpodBlock}. */
class BlastpodDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(path))).getAsJsonObject();
    }

    @Test void everyAgeHasAModelAndATexture() throws IOException {
        var variants = read("assets/agartha/blockstates/blastpod.json").getAsJsonObject("variants");
        assertEquals(BlastpodBlock.RIPE + 1, variants.size());
        for (int age = 0; age <= BlastpodBlock.RIPE; age++) {
            assertEquals("agartha:block/blastpod_stage" + age,
                    variants.getAsJsonObject("age=" + age).get("model").getAsString());
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/models/block/blastpod_stage" + age + ".json")));
            var image = ImageIO.read(RESOURCES.resolve("assets/agartha/textures/block/blastpod_stage" + age + ".png").toFile());
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
        }
        assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/items/blastpod_seeds.json")));
        assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/textures/item/blastpod_seeds.png")));
    }

    @Test void ripensAtTheLastAgeAndKeepsGrowingAfterAHarvest() {
        var crop = (CropBlock) AgarthaBlocks.BLASTPOD.get();
        assertEquals(BlastpodBlock.RIPE, crop.getMaxAge());
        assertTrue(crop.isMaxAge(crop.getStateForAge(BlastpodBlock.RIPE)));
        assertFalse(crop.isMaxAge(crop.getStateForAge(BlastpodBlock.SHORN)));
        assertTrue(crop.getStateForAge(BlastpodBlock.RIPE).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
    }

    /** Shears must pay better than letting the plant burst. */
    @Test void shearsGiveMoreThanABurst() throws IOException {
        int[] shorn = powder(read("data/agartha/loot_table/harvest/blastpod.json"));
        int[] burst = powder(read("data/agartha/loot_table/harvest/blastpod_burst.json"));
        assertArrayEquals(new int[] {2, 3}, shorn);
        assertArrayEquals(new int[] {1, 2}, burst);
        assertTrue(Files.readString(RESOURCES.resolve("data/agartha/loot_table/blocks/blastpod.json")).contains("agartha:blastpod_seeds"));
    }

    private static int[] powder(JsonObject table) {
        var entry = table.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("minecraft:gunpowder", entry.get("name").getAsString());
        var count = entry.getAsJsonArray("functions").get(0).getAsJsonObject().getAsJsonObject("count");
        return new int[] {count.get("min").getAsInt(), count.get("max").getAsInt()};
    }

    @Test void growsWildInBiomesThatExist() throws IOException {
        var modifier = read("data/agartha/neoforge/biome_modifier/blastpod.json");
        assertEquals("agartha:blastpod", modifier.get("features").getAsString());
        assertTrue(Files.exists(RESOURCES.resolve("data/agartha/worldgen/placed_feature/blastpod.json")));
        assertTrue(Files.exists(RESOURCES.resolve("data/agartha/worldgen/configured_feature/blastpod.json")));
        for (var biome : modifier.getAsJsonArray("biomes")) {
            String path = biome.getAsString().substring("agartha:".length());
            assertTrue(Files.exists(RESOURCES.resolve("data/agartha/worldgen/biome/" + path + ".json")), path);
        }
        assertFalse(read("data/agartha/tags/block/blastpod_ground.json").getAsJsonArray("values").isEmpty());
    }

    @Test void everythingItAndTheViewersSayIsNamed() throws IOException {
        var lang = read("assets/agartha/lang/en_us.json");
        for (String key : new String[] {"block.agartha.blastpod", "item.agartha.blastpod_seeds", "jei.agartha.info.blastpod",
                "jei.agartha.milling", "jei.agartha.milling.turning", "jei.agartha.ritual", "jei.agartha.ritual.cost",
                "jei.agartha.ritual.cost_blood", "jei.agartha.ritual.path", "jei.agartha.ritual.field",
                "jei.agartha.ritual.corrupted_ground", "jei.agartha.ritual.travel", "jei.agartha.ritual.open_sky",
                "jei.agartha.ritual.aligned", "jei.agartha.ritual.cooldown", "jade.agartha.crystal",
                "jade.agartha.harvest.ready", "jade.agartha.harvest.growing", "jade.agartha.harvest.tool.brush",
                "jade.agartha.harvest.tool.shears", "jade.agartha.harvest.tool.pickaxe", "config.jade.plugin_agartha",
                "config.jade.plugin_agartha.shrine", "config.jade.plugin_agartha.crystal", "config.jade.plugin_agartha.harvest"}) {
            assertTrue(lang.has(key), key);
        }
    }
}
