package dev.agartha.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.advancements.Advancement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Recipes reach the recipe book only once unlocked. Each one needs a hidden unlock
 *  advancement (written by dev/generators/generate_recipe_advancements.py) that grants it when the
 *  player picks up a key ingredient. */
class RecipeBookTest {
    /** Milling has no page in the book (MillingRecipe.isSpecial). */
    static Stream<String> recipeNames() {
        return RecipeTestData.recipeNames().filter(name -> !RecipeTestData.recipes().get(name).get("type").getAsString().equals("agartha:milling"));
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void everyRecipeHasAnUnlockAdvancement(String name) {
        Path file = RecipeTestData.advancementFor(name)
                .orElseThrow(() -> new AssertionError(name + " has no unlock advancement: run dev/generators/generate_recipe_advancements.py"));
        JsonObject advancement = RecipeTestData.read(file);
        assertEquals("minecraft:recipes/root", advancement.get("parent").getAsString(), name);
        assertEquals("agartha:" + name, advancement.getAsJsonObject("rewards").getAsJsonArray("recipes").get(0).getAsString(), name);
        var criteria = advancement.getAsJsonObject("criteria");
        assertTrue(criteria.has("has_the_recipe"), name + " is not kept unlocked once learned");
        assertTrue(criteria.size() >= 2, name + " has no ingredient that unlocks it");
        // Any criterion unlocks it: a single requirement group listing all of them.
        var requirements = advancement.getAsJsonArray("requirements");
        assertEquals(1, requirements.size(), name);
        assertEquals(criteria.size(), requirements.get(0).getAsJsonArray().size(), name);
    }

    @ParameterizedTest @MethodSource("recipeNames")
    void unlockAdvancementDecodesAndNamesRealItems(String name) {
        Path file = RecipeTestData.advancementFor(name).orElse(null);
        if (file == null) return; // reported above
        JsonObject json = RecipeTestData.read(file);
        var result = Advancement.CODEC.parse(RecipeTestData.ops(), json);
        assertTrue(result.isSuccess(), name + ": " + result.error().map(e -> e.message()).orElse(""));
        List<String> missing = new ArrayList<>();
        json.getAsJsonObject("criteria").entrySet().forEach(e -> {
            JsonObject criterion = e.getValue().getAsJsonObject();
            if (!criterion.get("trigger").getAsString().equals("minecraft:inventory_changed")) return;
            criterion.getAsJsonObject("conditions").getAsJsonArray("items").forEach(predicate -> {
                String items = predicate.getAsJsonObject().get("items").getAsString();
                boolean exists = items.startsWith("#") ? RecipeTestData.itemTagExists(items) : RecipeTestData.item(items).isPresent();
                if (!exists) missing.add(items);
            });
        });
        assertEquals(List.of(), missing, name);
    }

    @Test void noUnlockAdvancementForARemovedRecipe() throws IOException {
        List<String> stale = new ArrayList<>();
        try (Stream<Path> files = Files.walk(RecipeTestData.ADVANCEMENTS)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                if (!RecipeTestData.recipes().containsKey(name)) stale.add(RecipeTestData.ADVANCEMENTS.relativize(file).toString());
            }
        }
        assertEquals(List.of(), stale);
    }
}
