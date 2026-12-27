package dev.agartha.recipe;

import static dev.agartha.recipe.RecipeTestData.ingredients;
import static dev.agartha.recipe.RecipeTestData.recipes;
import static dev.agartha.recipe.RecipeTestData.resultId;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Every Agartha recipe loads, names real items and tags, and does not collide with another. */
class RecipeTest {
    private static final Set<String> CATEGORIES = Set.of("building", "redstone", "equipment", "misc", "food", "blocks");

    static Stream<String> recipeNames() { return RecipeTestData.recipeNames(); }

    @Test
    void shippedRitualsDecodeWithTheGameCodec() throws java.io.IOException {
        var directory = java.nio.file.Path.of(System.getProperty("agartha.resources", "src/main/resources"),
                "data/agartha/agartha/ritual");
        try (var files = java.nio.file.Files.list(directory)) {
            for (var file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                var json = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file));
                var result = dev.agartha.vril.Ritual.CODEC.parse(RecipeTestData.ops(), json);
                assertTrue(result.isSuccess(), file + ": " + result.error().map(e -> e.message()).orElse(""));
            }
        }
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void decodesWithTheGameCodec(String name) {
        var result = Recipe.CODEC.parse(RecipeTestData.ops(), recipes().get(name));
        assertTrue(result.isSuccess(), name + ": " + result.error().map(e -> e.message()).orElse(""));
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void resultIsARegisteredItemWithASaneCount(String name) {
        JsonObject recipe = recipes().get(name);
        String id = resultId(recipe);
        var item = RecipeTestData.item(id);
        assertTrue(item.isPresent(), name + ": unknown result " + id);
        // Item components (and so max stack sizes) are not bound in unit tests: equipment
        // never stacks, everything else stacks to at most 64.
        int count = RecipeTestData.resultCount(recipe);
        boolean equipment = recipe.has("category") && recipe.get("category").getAsString().equals("equipment");
        int max = equipment && !id.endsWith("_ingot") && !id.endsWith("_nugget") ? 1 : 64;
        assertTrue(count >= 1 && count <= max, name + ": result count " + count);
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void ingredientsAreRegisteredItemsOrDefinedTags(String name) {
        List<String> missing = new ArrayList<>();
        for (String ingredient : ingredients(recipes().get(name))) {
            if (ingredient.startsWith("{object}")) missing.add("legacy {\"item\": ...} form: " + ingredient.substring(8));
            else if (ingredient.startsWith("#") ? !RecipeTestData.itemTagExists(ingredient) : RecipeTestData.item(ingredient).isEmpty())
                missing.add(ingredient);
        }
        assertEquals(List.of(), missing, name);
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void hasARecipeBookCategory(String name) {
        JsonObject recipe = recipes().get(name);
        // 1.21.1 smithing recipes have no category field; the converter drops it.
        if (recipe.get("type").getAsString().equals("minecraft:smithing_transform")) {
            assertFalse(recipe.has("category"), name + ": smithing recipes have no category");
            return;
        }
        assertTrue(recipe.has("category") && CATEGORIES.contains(recipe.get("category").getAsString()),
                name + ": category " + recipe.get("category"));
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void shapedPatternsAreWellFormed(String name) {
        JsonObject recipe = recipes().get(name);
        if (!recipe.get("type").getAsString().equals("minecraft:crafting_shaped")) return;
        JsonArray pattern = recipe.getAsJsonArray("pattern");
        assertTrue(pattern.size() >= 1 && pattern.size() <= 3, name + ": pattern rows " + pattern.size());
        int width = pattern.get(0).getAsString().length();
        Set<Character> used = new HashSet<>();
        for (JsonElement row : pattern) {
            String line = row.getAsString();
            assertEquals(width, line.length(), name + ": pattern rows differ in width");
            assertTrue(width >= 1 && width <= 3, name + ": pattern width " + width);
            for (char c : line.toCharArray()) if (c != ' ') used.add(c);
        }
        Set<Character> keys = recipe.getAsJsonObject("key").keySet().stream().map(k -> k.charAt(0)).collect(Collectors.toSet());
        assertEquals(keys, used, name + ": pattern symbols and key differ");
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void cookingRecipesHaveTimeAndExperience(String name) {
        JsonObject recipe = recipes().get(name);
        String type = recipe.get("type").getAsString();
        if (!Set.of("minecraft:smelting", "minecraft:blasting", "minecraft:smoking", "minecraft:campfire_cooking").contains(type)) return;
        assertTrue(recipe.get("cookingtime").getAsInt() > 0, name + " cookingtime");
        assertTrue(recipe.get("experience").getAsFloat() >= 0, name + " experience");
    }

    /** Blasting is the fast twin of smelting: same input and output, half the time. */
    @Test void blastingRecipesHalveTheirSmeltingTwin() {
        Map<String, JsonObject> smelting = new HashMap<>();
        recipes().values().stream().filter(r -> r.get("type").getAsString().equals("minecraft:smelting"))
                .forEach(r -> smelting.put(r.get("ingredient") + "->" + resultId(r), r));
        List<String> problems = new ArrayList<>();
        recipes().forEach((name, r) -> {
            if (!r.get("type").getAsString().equals("minecraft:blasting")) return;
            JsonObject twin = smelting.get(r.get("ingredient") + "->" + resultId(r));
            if (twin == null) problems.add(name + " has no smelting twin");
            else if (r.get("cookingtime").getAsInt() * 2 != twin.get("cookingtime").getAsInt())
                problems.add(name + " takes " + r.get("cookingtime") + " ticks, smelting " + twin.get("cookingtime"));
        });
        assertEquals(List.of(), problems);
    }

    /** Two crafting recipes with the same inputs: the game picks one and the other is dead.
     *  Shaped recipes also match mirrored, so a pattern and its mirror image count as equal. */
    @Test void noTwoCraftingRecipesShareTheirInputs() {
        Map<String, List<String>> bySignature = new TreeMap<>();
        recipes().forEach((name, r) -> {
            String signature = craftingSignature(r);
            if (signature != null) bySignature.computeIfAbsent(signature, k -> new ArrayList<>()).add(name + " -> " + resultId(r));
        });
        List<List<String>> clashes = bySignature.values().stream().filter(l -> l.size() > 1).toList();
        assertEquals(List.of(), clashes);
    }

    static String craftingSignature(JsonObject recipe) {
        String type = recipe.get("type").getAsString();
        if (type.equals("minecraft:crafting_shapeless")) {
            List<String> parts = new ArrayList<>();
            recipe.getAsJsonArray("ingredients").forEach(e -> parts.add(e.toString()));
            parts.sort(null);
            return "shapeless " + parts;
        }
        if (!type.equals("minecraft:crafting_shaped")) return null;
        Map<Character, String> key = new HashMap<>();
        recipe.getAsJsonObject("key").entrySet().forEach(e -> key.put(e.getKey().charAt(0), e.getValue().toString()));
        List<String> rows = new ArrayList<>(), mirrored = new ArrayList<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern")) {
            String line = row.getAsString();
            StringBuilder a = new StringBuilder(), b = new StringBuilder();
            for (int i = 0; i < line.length(); i++) {
                a.append(cell(key, line.charAt(i))).append('|');
                b.append(cell(key, line.charAt(line.length() - 1 - i))).append('|');
            }
            rows.add(a.toString());
            mirrored.add(b.toString());
        }
        String one = String.join("/", rows), two = String.join("/", mirrored);
        return "shaped " + (one.compareTo(two) <= 0 ? one : two);
    }

    private static String cell(Map<Character, String> key, char symbol) {
        return symbol == ' ' ? "_" : key.get(symbol);
    }

    /** A tag for enchanting that vanilla doesn't have is read by no enchantment: it would do nothing, quietly. */
    @Test void enchantingTagsAreOnesTheGameReads() throws Exception {
        // The game's data is not on the test classpath here, so its own constants say which tags there are.
        Set<String> known = new java.util.HashSet<>();
        for (var field : net.minecraft.tags.ItemTags.class.getFields()) {
            if (field.get(null) instanceof net.minecraft.tags.TagKey<?> tag) known.add(tag.location().getPath() + ".json");
        }
        assertTrue(known.contains("enchantable/sword.json"));
        List<String> unknown = new ArrayList<>();
        try (Stream<java.nio.file.Path> files = java.nio.file.Files.list(RecipeTestData.RESOURCES.resolve("data/minecraft/tags/item/enchantable"))) {
            files.map(file -> "enchantable/" + file.getFileName()).filter(name -> !known.contains(name)).forEach(unknown::add);
        }
        assertEquals(List.of(), unknown);
    }

    @Test void recipeNamesAreTheirOwnResourceLocations() {
        List<String> invalid = recipes().keySet().stream().filter(n -> !ResourceLocation.isValidPath(n)).toList();
        assertEquals(List.of(), invalid);
    }

    /** Every Agartha building piece that has a crafting shape in vanilla can be crafted. */
    @Test void everyWoodAndStonePieceHasARecipe() {
        Set<String> crafted = recipes().values().stream().map(RecipeTestData::resultId).collect(Collectors.toSet());
        List<String> suffixes = List.of("_planks", "_stairs", "_slab", "_fence", "_fence_gate", "_door", "_trapdoor",
                "_button", "_pressure_plate", "_wall");
        List<String> missing = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals("agartha"))
                .map(ResourceLocation::toString)
                .filter(id -> suffixes.stream().anyMatch(id::endsWith))
                .filter(id -> !crafted.contains(id)).sorted().toList();
        assertEquals(List.of(), missing);
    }

    /** A log or stem with a matching wood (bark) block crafts into it, as in vanilla. */
    @Test void everyLogWithAWoodBlockHasTheBarkRecipe() {
        Set<String> crafted = recipes().values().stream().map(RecipeTestData::resultId).collect(Collectors.toSet());
        Set<String> items = BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals("agartha"))
                .map(ResourceLocation::toString).collect(Collectors.toSet());
        List<String> missing = items.stream().filter(id -> id.endsWith("_log"))
                .map(id -> id.substring(0, id.length() - 4) + "_wood")
                .filter(items::contains).filter(wood -> !crafted.contains(wood)).sorted().toList();
        assertEquals(List.of(), missing);
    }

    @Test void vaelGearAndIngotsAreObtainable() {
        Set<String> crafted = recipes().values().stream().map(RecipeTestData::resultId).collect(Collectors.toSet());
        List<String> missing = Stream.of("sword", "pickaxe", "axe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots")
                .map(part -> "agartha:vael_" + part)
                .filter(id -> RecipeTestData.item(id).isPresent() && !crafted.contains(id)).toList();
        assertEquals(List.of(), missing, "Vael gear without a recipe");
        assertTrue(crafted.contains("agartha:vael_ingot"), "Vael ingot is smeltable");
        assertTrue(recipes().values().stream().anyMatch(r -> resultId(r).equals("agartha:vael_ingot")
                && ingredients(r).contains("agartha:raw_vael")), "raw Vael smelts into an ingot");
        assertTrue(recipes().values().stream().anyMatch(r -> resultId(r).equals("agartha:vael_ingot")
                && ingredients(r).contains("#agartha:vael_ores")), "Vael ore blocks smelt into an ingot");
    }

    @Test void polarCompassRecipeMatchesTheChangelog() {
        JsonObject recipe = recipes().get("polar_compass");
        assertEquals("agartha:polar_compass", resultId(recipe));
        Map<String, Long> counts = new HashMap<>();
        for (JsonElement row : recipe.getAsJsonArray("pattern"))
            for (char c : row.getAsString().toCharArray())
                if (c != ' ') counts.merge(recipe.getAsJsonObject("key").getAsJsonObject(String.valueOf(c)).get("item").getAsString(), 1L, Long::sum);
        assertEquals(Map.of("minecraft:compass", 1L, "agartha:rimeshard", 1L, "minecraft:snowball", 7L), counts);
    }
}
