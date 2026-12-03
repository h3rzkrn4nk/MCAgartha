package dev.agartha.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import org.junit.jupiter.api.Test;

/** A Vael chestplate and an elytra make the winged Vael chestplate. A transmute recipe copies
 *  the chestplate's whole component patch onto the result, so its enchantments, damage, name
 *  and trim carry over (the elytra's are dropped). */
class VaelWingedChestplateRecipeTest {
    @Test void transmutesTheChestplateWithAnElytra() {
        JsonObject recipe = RecipeTestData.recipes().get("vael_winged_chestplate");
        assertEquals("minecraft:crafting_transmute", recipe.get("type").getAsString());
        assertEquals("agartha:vael_chestplate", recipe.get("input").getAsString(), "the chestplate is the copied input");
        assertEquals("minecraft:elytra", recipe.get("material").getAsString());
        assertEquals("agartha:vael_winged_chestplate", RecipeTestData.resultId(recipe));
        assertEquals(List.of("agartha:vael_chestplate", "minecraft:elytra"), RecipeTestData.ingredients(recipe));
        Recipe<?> decoded = Recipe.CODEC.parse(RecipeTestData.ops(), recipe).getOrThrow();
        assertInstanceOf(TransmuteRecipe.class, decoded);
    }

    @Test void wingedChestplateTakesTheChestplatesEnchantments() {
        for (String tag : List.of("durability", "armor_chest", "armor", "vanishing")) {
            Set<String> values = new java.util.HashSet<>();
            RecipeTestData.read(RecipeTestData.RESOURCES.resolve("data/minecraft/tags/item/enchantable/" + tag + ".json"))
                    .getAsJsonArray("values").forEach(v -> values.add(v.getAsString()));
            assertTrue(values.contains("agartha:vael_chestplate") && values.contains("agartha:vael_winged_chestplate"), tag);
        }
    }
}
