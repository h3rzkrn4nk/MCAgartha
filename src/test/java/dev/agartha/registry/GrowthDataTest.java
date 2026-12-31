package dev.agartha.registry;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.agartha.world.fruit.FruitBlock;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.Test;

/** Fruits and small wild plants: complete looks, names and drops, and a ground cover of its own for every land. */
class GrowthDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path ASSETS = RESOURCES.resolve("assets/agartha"), DATA = RESOURCES.resolve("data/agartha");
    /** Vanilla's patches, the same in every biome, that the covers took the place of. */
    private static final Set<String> SHARED = Set.of(
            "flower_default", "flower_plains", "flower_plain", "flower_meadow", "flower_warm", "flower_flower_forest", "flower_forest_flowers",
            "forest_flowers", "wildflowers_birch_forest", "wildflowers_meadow", "patch_grass_plain", "patch_grass_meadow", "patch_grass_forest",
            "patch_grass_badlands", "patch_grass_savanna", "patch_grass_normal", "patch_grass_taiga", "patch_grass_taiga_2", "patch_grass_jungle",
            "patch_tall_grass", "patch_tall_grass_2", "patch_large_fern", "patch_bush", "patch_dry_grass_badlands", "patch_dead_bush",
            "patch_dead_bush_badlands");

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("agartha", name));
    }

    private static List<String> fruitBlocks() {
        return BuiltInRegistries.BLOCK.keySet().stream().filter(id -> id.getNamespace().equals("agartha"))
                .filter(id -> BuiltInRegistries.BLOCK.getValue(id).getClass().getPackageName().equals("dev.agartha.world.fruit"))
                .map(Identifier::getPath).sorted().toList();
    }

    private static List<String> wildPlants() {
        return java.util.Arrays.stream(AgarthaFlora.WILD_PLANTS).map(plant -> plant[0]).toList();
    }

    // ---- Looks ----

    private static void hasModels(String name) throws IOException {
        var variants = read(ASSETS.resolve("blockstates/" + name + ".json")).getAsJsonObject("variants");
        for (BlockState state : block(name).getStateDefinition().getPossibleStates()) {
            int matching = 0;
            for (String key : variants.keySet()) {
                boolean fits = true;
                for (String part : key.isEmpty() ? new String[0] : key.split(",")) {
                    Property<?> property = block(name).getStateDefinition().getProperty(part.split("=")[0]);
                    assertNotNull(property, name + " " + key);
                    fits &= value(state, property).equals(part.split("=")[1]);
                }
                if (fits) matching++;
            }
            assertEquals(1, matching, "models for " + state);
        }
        for (var entry : variants.entrySet()) {
            var models = entry.getValue().isJsonArray() ? entry.getValue().getAsJsonArray().asList() : List.of(entry.getValue());
            for (JsonElement model : models) {
                JsonObject variant = model.getAsJsonObject();
                // A plant with depth has its flat look too: the player's setting picks one.
                if (variant.has("type")) for (String look : List.of("3d", "2d")) {
                    JsonElement chosen = variant.get(look);
                    for (JsonElement one : chosen.isJsonArray() ? chosen.getAsJsonArray() : List.of(chosen))
                        hasTextures(one.getAsJsonObject().get("model").getAsString());
                }
                else hasTextures(variant.get("model").getAsString());
            }
        }
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static void hasTextures(String id) throws IOException {
        if (!id.startsWith("agartha:")) return;
        Path file = ASSETS.resolve("models/" + id.substring(8) + ".json");
        assertTrue(Files.exists(file), id);
        var model = read(file);
        if (model.has("textures")) for (var texture : model.getAsJsonObject("textures").entrySet()) {
            String at = texture.getValue().isJsonObject() ? texture.getValue().getAsJsonObject().get("sprite").getAsString() : texture.getValue().getAsString();
            if (!at.startsWith("agartha:")) continue;
            Path image = ASSETS.resolve("textures/" + at.substring(8) + ".png");
            assertTrue(Files.exists(image), id + " needs " + at);
        }
        if (model.has("parent")) hasTextures(model.get("parent").getAsString());
    }

    @Test void everyPlantHasALookANameAndDrops() throws IOException {
        var lang = read(ASSETS.resolve("lang/en_us.json"));
        var fruits = fruitBlocks();
        assertEquals(14, fruits.size(), fruits.toString());
        var all = new ArrayList<>(fruits);
        all.addAll(wildPlants());
        for (String name : all) {
            hasModels(name);
            assertTrue(lang.has("block.agartha." + name), name);
            assertTrue(Files.exists(DATA.resolve("loot_table/blocks/" + name + ".json")), name + " has no drops");
        }
        for (String name : wildPlants()) {
            assertTrue(Files.exists(ASSETS.resolve("items/" + name + ".json")), name);
            if (Files.exists(ASSETS.resolve("blockstates/potted_" + name + ".json"))) hasModels("potted_" + name);
        }
        for (String[] plant : AgarthaFlora.NEW_WILD_PLANTS)
            if (!plant[1].equals("tall")) assertTrue(Files.exists(ASSETS.resolve("blockstates/potted_" + plant[0] + ".json")), plant[0] + " has no pot");
    }

    /** A pixel that touches no other reads as dirt on the screen; an icon in two pieces reads as a hole. */
    @Test void nothingIsLeftHangingInThePictures() throws IOException {
        var whole = new TreeSet<>(AgarthaFruits.ITEMS.keySet());
        whole.addAll(List.of("lanternfruit", "coconut_half", "coconut_bowl", "banana_bread", "grilled_pineapple", "tropical_fruit_salad",
                "island_smoothie", "sunblade", "vael_sword"));
        for (String icon : whole) assertEquals(1, pieces(ASSETS.resolve("textures/item/" + icon + ".png")), icon);
        for (String name : wildPlants()) {
            for (String part : new String[] {"", "_top", "_bottom", "_1", "_2"}) {
                Path file = ASSETS.resolve("textures/block/" + name + part + ".png");
                if (Files.exists(file)) assertEquals(0, loose(file), name + part);
            }
        }
    }

    private static boolean[][] solid(BufferedImage image) {
        var out = new boolean[image.getWidth()][image.getHeight()];
        for (int x = 0; x < out.length; x++) for (int y = 0; y < out[x].length; y++) out[x][y] = image.getRGB(x, y) >>> 24 > 25;
        return out;
    }

    private static int pieces(Path file) throws IOException {
        boolean[][] solid = solid(ImageIO.read(file.toFile()));
        int pieces = 0;
        for (int x = 0; x < solid.length; x++) for (int y = 0; y < solid[x].length; y++) {
            if (!solid[x][y]) continue;
            pieces++;
            var open = new ArrayDeque<int[]>(List.of(new int[] {x, y}));
            solid[x][y] = false;
            while (!open.isEmpty()) {
                int[] at = open.pop();
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                    int nx = at[0] + dx, ny = at[1] + dy;
                    if (nx < 0 || ny < 0 || nx >= solid.length || ny >= solid[0].length || !solid[nx][ny]) continue;
                    solid[nx][ny] = false;
                    open.push(new int[] {nx, ny});
                }
            }
        }
        return pieces;
    }

    private static int loose(Path file) throws IOException {
        boolean[][] solid = solid(ImageIO.read(file.toFile()));
        int loose = 0;
        for (int x = 0; x < solid.length; x++) for (int y = 0; y < solid[x].length; y++) {
            if (!solid[x][y]) continue;
            int near = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                int nx = x + dx, ny = y + dy;
                if ((dx != 0 || dy != 0) && nx >= 0 && ny >= 0 && nx < solid.length && ny < solid[0].length && solid[nx][ny]) near++;
            }
            if (near == 0) loose++;
        }
        return loose;
    }

    // ---- Fruits ----

    @Test void everyFruitCanBePickedFoundAndUsed() throws IOException {
        var lang = read(ASSETS.resolve("lang/en_us.json"));
        String tag = Files.readString(DATA.resolve("tags/item/tropical_fruits.json"));
        var wild = new StringBuilder();
        try (var files = Files.list(DATA.resolve("neoforge/biome_modifier"))) {
            for (Path file : files.filter(path -> path.getFileName().toString().startsWith("fruit_")).toList()) {
                var modifier = read(file);
                String feature = modifier.get("features").getAsString().substring(8);
                String placed = Files.readString(DATA.resolve("worldgen/placed_feature/" + feature + ".json"));
                String configured = JsonParser.parseString(placed).getAsJsonObject().get("feature").getAsString();
                wild.append(feature).append(Files.readString(DATA.resolve("worldgen/configured_feature/" + configured.substring(8) + ".json")));
                for (var biome : modifier.getAsJsonArray("biomes"))
                    assertTrue(Files.exists(DATA.resolve("worldgen/biome/" + biome.getAsString().substring(8) + ".json")), file + " " + biome);
            }
        }
        for (String fruit : AgarthaFruits.ITEMS.keySet()) {
            assertTrue(Files.readString(DATA.resolve("loot_table/harvest/" + fruit + ".json")).contains("agartha:" + fruit), fruit);
            assertTrue(tag.contains("\"agartha:" + fruit + "\""), fruit);
            assertTrue(lang.has("item.agartha." + fruit) && lang.has("jei.agartha.info." + fruit), fruit);
            assertTrue(wild.toString().contains(fruit), fruit + " grows nowhere");
        }
        for (String name : fruitBlocks()) {
            if (!(block(name) instanceof FruitBlock fruit)) continue;
            assertFalse(fruit.isRipe(fruit.defaultBlockState()), name);
            assertTrue(fruit.isRipe(fruit.defaultBlockState().setValue(fruit.age(), fruit.ripeAge())), name);
            assertTrue(fruit.harvest().identifier().getPath().startsWith("harvest/"), name);
        }
    }

    // ---- Where the small plants grow ----

    @Test void everyLandHasItsOwnCover() throws IOException {
        var mixes = new HashMap<String, String>();
        var grown = new HashSet<String>();
        int covered = 0;
        try (var files = Files.list(DATA.resolve("worldgen/biome"))) {
            for (Path file : files.sorted().toList()) {
                String biome = file.getFileName().toString().replace(".json", "");
                var features = read(file).getAsJsonArray("features").asList().stream().flatMap(step -> step.getAsJsonArray().asList().stream())
                        .map(JsonElement::getAsString).toList();
                var mine = features.stream().filter(f -> f.startsWith("agartha:cover_") || f.startsWith("agartha:bloom_") || f.startsWith("agartha:cave_cover_")).toList();
                if (mine.isEmpty()) continue;
                covered++;
                for (String feature : mine) assertTrue(feature.endsWith("_" + biome), biome + " wears " + feature);
                for (String feature : features) assertFalse(feature.startsWith("minecraft:") && SHARED.contains(feature.substring(10)), biome + " still has " + feature);
                var mix = new StringBuilder();
                for (String feature : mine) {
                    String placed = read(DATA.resolve("worldgen/placed_feature/" + feature.substring(8) + ".json")).get("feature").getAsString();
                    mix.append(Files.readString(DATA.resolve("worldgen/configured_feature/" + placed.substring(8) + ".json"))
                            .replaceAll("\"seed\": \\d+", ""));
                }
                String before = mixes.put(mix.toString(), biome);
                assertNull(before, biome + " grows just what " + before + " does");
                for (String plant : wildPlants()) if (mix.indexOf("\"agartha:" + plant + "\"") >= 0) grown.add(plant);
            }
        }
        assertEquals(52, covered);
        var nowhere = new TreeSet<>(wildPlants());
        nowhere.removeAll(grown);
        assertEquals(Set.of(), nowhere);
    }

    /** The grounds the wild plants name, each a tag that exists and is not empty. */
    @Test void everyGroundIsKnown() throws IOException {
        Map<String, String> grounds = new HashMap<>();
        for (String[] plant : AgarthaFlora.WILD_PLANTS) grounds.put(plant[0], plant[2]);
        for (String ground : new HashSet<>(grounds.values())) {
            if (ground.equals("SOIL") || ground.equals("SURFACE")) continue;
            Path tag = DATA.resolve("tags/block/plant_ground/" + ground.toLowerCase(java.util.Locale.ROOT) + ".json");
            assertFalse(read(tag).getAsJsonArray("values").isEmpty(), ground);
        }
    }
}
