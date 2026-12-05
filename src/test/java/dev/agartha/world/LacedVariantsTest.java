package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.agartha.registry.AgarthaFlora;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** The partial laced sets (tools/generate_laced_variants.py) are registered, complete,
 *  obtainable and grow in the world. */
class LacedVariantsTest {
    private static final Path RESOURCES = BiomeTestData.RESOURCES;
    private static final Path ASSETS = RESOURCES.resolve("assets/agartha");
    private static final Path DATA = BiomeTestData.DATA;
    private static final List<String> KINDS = List.of("log", "stripped", "wood", "stripped_wood", "leaves", "sapling");
    private static final int N = 20_000;

    private static JsonObject manifest() {
        return BiomeTestData.read(RESOURCES.resolve("laced_variants.json"));
    }

    private static JsonObject json(Path path) {
        assertTrue(Files.exists(path), "missing " + RESOURCES.relativize(path));
        return BiomeTestData.read(path);
    }

    @Test void registryMatchesTheGeneratedManifest() {
        Set<String> registered = new LinkedHashSet<>();
        for (String[] v : AgarthaFlora.LACED_VARIANTS) registered.add(v[0] + "_laced_" + v[1]);
        assertEquals(manifest().keySet(), registered);
        assertEquals(38, registered.size());
        // Every family and vanilla tree asked for, in both colours; palm violet, dreambloom amber.
        for (String base : List.of("frostpine", "bonewood", "crimsonmaple", "moonbirch", "brinewood", "sinterwood",
                "cloudcedar", "galewood", "cinderthorn", "oak", "birch", "spruce", "jungle", "acacia", "dark_oak",
                "mangrove", "cherry", "pale_oak")) {
            assertTrue(registered.contains("vael_laced_" + base) && registered.contains("amber_laced_" + base), base);
        }
        assertTrue(registered.contains("vael_laced_palm") && registered.contains("amber_laced_dreambloom"));
    }

    @Test void everyBlockIsRegisteredWithItsItemAndAssets() {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonElement> variant : manifest().entrySet()) {
            JsonObject blocks = variant.getValue().getAsJsonObject().getAsJsonObject("blocks");
            for (String kind : KINDS) {
                String n = blocks.get(kind).getAsString();
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("agartha", n);
                if (!BuiltInRegistries.BLOCK.containsKey(id)) problems.add("block " + n);
                if (!BuiltInRegistries.ITEM.containsKey(id)) problems.add("item " + n);
                for (Path p : List.of(ASSETS.resolve("blockstates/" + n + ".json"), ASSETS.resolve("items/" + n + ".json"),
                        DATA.resolve("loot_table/blocks/" + n + ".json")))
                    if (!Files.exists(p)) problems.add("missing " + RESOURCES.relativize(p));
            }
            String log = blocks.get("log").getAsString(), stripped = blocks.get("stripped").getAsString();
            for (String texture : List.of(log, log + "_top", stripped, stripped + "_top", blocks.get("leaves").getAsString(),
                    blocks.get("sapling").getAsString())) {
                for (String layer : List.of(texture, texture + "_e"))
                    if (!Files.exists(ASSETS.resolve("textures/block/" + layer + ".png"))) problems.add("texture " + layer);
            }
        }
        assertEquals(List.of(), problems);
    }

    /** The veins glow: every model draws a full-bright copy of its faces with the _e layer. */
    @Test void modelsCarryTheGlowingVeinLayer() {
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonElement> variant : manifest().entrySet()) {
            JsonObject blocks = variant.getValue().getAsJsonObject().getAsJsonObject("blocks");
            for (String kind : KINDS) {
                String n = blocks.get(kind).getAsString();
                JsonObject model = json(ASSETS.resolve("models/block/" + n + ".json"));
                boolean glows = false;
                for (JsonElement e : model.getAsJsonArray("elements")) {
                    JsonObject element = e.getAsJsonObject();
                    if (element.has("neoforge_data") && element.getAsJsonObject("neoforge_data").has("block_light")
                            && element.getAsJsonObject("neoforge_data").get("block_light").getAsInt() == 15) glows = true;
                }
                if (!glows) problems.add(n + " has no emissive layer");
                for (Map.Entry<String, JsonElement> t : model.getAsJsonObject("textures").entrySet()) {
                    String value = t.getValue().getAsString();
                    if (value.startsWith("agartha:") && !Files.exists(ASSETS.resolve("textures/" + value.substring(8) + ".png")))
                        problems.add(n + " uses missing " + value);
                }
                if (!model.get("render_type").getAsString().equals("minecraft:cutout_mipped")) problems.add(n + " render type");
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test void tagsMakeThemLogsLeavesAndSaplings() {
        Set<String> logs = tag("minecraft", "block", "logs"), burn = tag("minecraft", "item", "logs_that_burn");
        Set<String> axe = tag("minecraft", "block", "mineable/axe"), leaves = tag("minecraft", "block", "leaves");
        Set<String> saplings = tag("minecraft", "item", "saplings");
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, JsonElement> variant : manifest().entrySet()) {
            JsonObject v = variant.getValue().getAsJsonObject();
            JsonObject blocks = v.getAsJsonObject("blocks");
            String base = v.get("base").getAsString();
            Set<String> plankLogs = v.get("vanilla").getAsBoolean() ? tag("minecraft", "item", base + "_logs")
                    : tag("agartha", "item", base + "_logs");
            for (String kind : List.of("log", "stripped", "wood", "stripped_wood")) {
                String id = "agartha:" + blocks.get(kind).getAsString();
                if (!logs.contains(id) || !burn.contains(id) || !axe.contains(id)) problems.add(id + " log tags");
                if (!plankLogs.contains(id)) problems.add(id + " does not craft " + base + " planks");
            }
            if (!leaves.contains("agartha:" + blocks.get("leaves").getAsString())) problems.add(blocks.get("leaves") + " leaves tag");
            if (!saplings.contains("agartha:" + blocks.get("sapling").getAsString())) problems.add(blocks.get("sapling") + " sapling tag");
        }
        assertEquals(List.of(), problems);
    }

    private static Set<String> tag(String namespace, String kind, String name) {
        Path p = RESOURCES.resolve("data/" + namespace + "/tags/" + kind + "/" + name + ".json");
        Set<String> out = new HashSet<>();
        if (Files.exists(p)) BiomeTestData.read(p).getAsJsonArray("values").forEach(e -> out.add(e.getAsString()));
        return out;
    }

    /** Laced blocks are obtainable: with Silk Touch (and shears for leaves) they drop themselves. */
    @Test void everyLacedBlockDropsItselfWithSilkTouch() throws IOException {
        List<String> problems = new ArrayList<>();
        int checked = 0;
        for (ResourceLocation id : BuiltInRegistries.BLOCK.keySet()) {
            String n = id.getPath();
            if (!id.getNamespace().equals("agartha") || !n.contains("_laced_") || n.startsWith("potted_")) continue;
            checked++;
            String self = "\"agartha:" + n.replace("_wall_sign", "_sign") + "\"";
            Path loot = DATA.resolve("loot_table/blocks/" + n + ".json");
            if (!Files.exists(loot)) {
                problems.add(n + ": no loot table");
                continue;
            }
            String text = Files.readString(loot);
            if (!text.contains(self)) problems.add(n + ": never drops itself");
            else if (text.contains("minecraft:silk_touch")) {
                // The Silk Touch branch is the one that names the block itself.
                JsonObject table = BiomeTestData.read(loot);
                if (!silkGives(table, self)) problems.add(n + ": Silk Touch does not give the block");
            }
        }
        assertTrue(checked > 400, "checked " + checked);
        assertEquals(List.of(), problems);
    }

    private static boolean silkGives(JsonElement node, String self) {
        if (node.isJsonObject()) {
            JsonObject o = node.getAsJsonObject();
            if (o.has("type") && o.get("type").getAsString().equals("minecraft:item") && o.has("conditions")
                    && o.get("conditions").toString().contains("silk_touch") && ("\"" + o.get("name").getAsString() + "\"").equals(self))
                return true;
            return o.entrySet().stream().anyMatch(e -> silkGives(e.getValue(), self));
        }
        if (node.isJsonArray()) {
            for (JsonElement e : node.getAsJsonArray()) if (silkGives(e, self)) return true;
        }
        return false;
    }

    /** Natural trees: every laced tree the selection can name exists, mixing base and laced blocks. */
    @Test void everyLacedTreeExistsAndMixesTheCrystalBlocks() {
        List<String> trees = new ArrayList<>();
        for (String family : LacedVariants.FAMILIES)
            for (String colour : List.of("vael", "amber")) trees.add(colour + "_laced_" + family + "_tree");
        for (String shape : LacedVariants.VANILLA_SHAPES.keySet())
            for (String colour : List.of("vael", "amber")) trees.add(colour + "_laced_" + shape);
        for (Map.Entry<String, JsonElement> v : manifest().entrySet()) trees.add(v.getKey() + "_tree");
        List<String> problems = new ArrayList<>();
        for (String tree : new LinkedHashSet<>(trees)) {
            Path p = DATA.resolve("worldgen/configured_feature/" + tree + ".json");
            if (!Files.exists(p)) {
                problems.add("missing " + tree);
                continue;
            }
            JsonObject d = BiomeTestData.read(p);
            if (tree.endsWith("_palm_tree")) continue; // palms grow through their own feature
            String text = d.toString();
            if (!text.contains("minecraft:weighted_state_provider") || !text.contains("\"weight\":45"))
                problems.add(tree + " has no laced block mix");
        }
        assertEquals(List.of(), problems);
    }

    @Test void twoInFiveNaturalTreesAreLacedInEitherColour() {
        for (String biome : List.of("forest", "mistwood", "lush_forest", "mystic_grove", "frostspire_ranges")) {
            RandomSource random = RandomSource.create(biome.hashCode());
            Map<String, Integer> counts = new TreeMap<>();
            for (int i = 0; i < N; i++) counts.merge(String.valueOf(LacedVariants.colour(biome, random)), 1, Integer::sum);
            int laced = N - counts.getOrDefault("null", 0);
            assertEquals(0.4, laced / (double) N, 0.02, biome);
            boolean violet = LacedTreeFeature.VIOLET_BIOMES.contains(biome), amber = LacedTreeFeature.AMBER_BIOMES.contains(biome);
            double vael = counts.getOrDefault("vael", 0) / (double) laced;
            double expected = violet == amber ? 0.5 : violet ? 1 : 0;
            assertEquals(expected, vael, 0.03, biome + " violet share");
        }
    }

    @Test void vanillaAndFamilyTreesSwapToExistingLacedTrees() {
        RandomSource random = RandomSource.create(4);
        Set<String> seen = new HashSet<>();
        for (String shape : LacedVariants.VANILLA_SHAPES.keySet()) {
            var plain = ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.withDefaultNamespace(shape));
            for (int i = 0; i < 200; i++) {
                var chosen = LacedVariants.vanillaTree(plain, "forest", random);
                if (chosen != plain) {
                    seen.add(chosen.location().getPath());
                    assertTrue(Files.exists(DATA.resolve("worldgen/configured_feature/" + chosen.location().getPath() + ".json")), chosen.toString());
                }
            }
        }
        assertEquals(LacedVariants.VANILLA_SHAPES.size() * 2, seen.size(), "every shape in both colours: " + seen);
        var other = ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.withDefaultNamespace("azalea_tree"));
        for (int i = 0; i < 50; i++) assertEquals(other, LacedVariants.vanillaTree(other, "forest", random));
        var mire = ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("agartha", "glassroot_tree"));
        for (int i = 0; i < 50; i++) assertEquals(mire, LacedVariants.habitatTree("glassroot", "volcano", random, mire));
        for (String family : LacedVariants.FAMILIES) {
            var plain = ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("agartha", family + "_tree"));
            Set<String> got = new HashSet<>();
            for (int i = 0; i < 400; i++) got.add(LacedVariants.habitatTree(family, "forest", random, plain).location().getPath());
            assertEquals(Set.of(family + "_tree", "vael_laced_" + family + "_tree", "amber_laced_" + family + "_tree"), got, family);
        }
    }

    @Test void tintedLeavesMatchTheManifest() {
        for (Map.Entry<String, JsonElement> variant : manifest().entrySet()) {
            JsonObject v = variant.getValue().getAsJsonObject();
            String base = v.get("base").getAsString();
            JsonElement tint = v.get("tint");
            if (tint == null || tint.isJsonNull()) {
                assertTrue(!dev.agartha.client.LacedLeafTintsAccess.foliage(base) && dev.agartha.client.LacedLeafTintsAccess.constant(base) == null, base);
            } else if (tint.getAsJsonPrimitive().isString()) {
                assertTrue(dev.agartha.client.LacedLeafTintsAccess.foliage(base), base);
            } else {
                assertEquals(tint.getAsInt(), dev.agartha.client.LacedLeafTintsAccess.constant(base), base);
            }
        }
    }

    /** The generator is a development script, not part of the source release: checked only
     *  where it is present. */
    @Test void generatorAndJavaListTheSameFamilies() throws IOException {
        java.nio.file.Path generator = RESOURCES.toAbsolutePath().getParent().getParent().getParent()
                .resolve("tools/generate_laced_variants.py");
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(generator), "generator not present");
        String script = Files.readString(generator);
        for (String family : LacedVariants.FAMILIES) assertTrue(script.contains("'" + family + "'"), family);
        assertTrue(script.lines().anyMatch(l -> l.contains("FOLIAGE = {'oak', 'jungle', 'acacia', 'dark_oak', 'mangrove'}")));
    }
}
