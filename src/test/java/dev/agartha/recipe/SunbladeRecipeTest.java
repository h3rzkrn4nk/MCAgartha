package dev.agartha.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import net.minecraft.world.item.crafting.Recipe;
import org.junit.jupiter.api.Test;

class SunbladeRecipeTest {
    @Test void upgradesTheSwordAndAwardsSunAndSteelOnCrafting() {
        var recipe = RecipeTestData.recipes().get("sunblade");
        assertInstanceOf(TransmuteRecipe.class, Recipe.CODEC.parse(RecipeTestData.ops(), recipe).getOrThrow());
        // On 1.21.1 the transmute recipe is Agartha's own, with ingredient objects.
        assertEquals("agartha:crafting_transmute", recipe.get("type").getAsString());
        assertEquals("agartha:vael_sword", recipe.getAsJsonObject("input").get("item").getAsString());
        assertEquals("agartha:sunshard", recipe.getAsJsonObject("material").get("item").getAsString());
        assertEquals("agartha:sunblade", RecipeTestData.resultId(recipe));

        var criteria = RecipeTestData.read(RecipeTestData.DATA.resolve("advancement/keepers/sun_and_steel.json"))
                .getAsJsonObject("criteria");
        assertEquals(1, criteria.size());
        var crafted = criteria.getAsJsonObject("crafted");
        assertEquals("minecraft:recipe_crafted", crafted.get("trigger").getAsString());
        assertEquals("agartha:sunblade", crafted.getAsJsonObject("conditions").get("recipe_id").getAsString());
    }
}
