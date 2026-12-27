package dev.agartha.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import org.junit.jupiter.api.Test;

class SunbladeRecipeTest {
    @Test void upgradesTheSwordAndAwardsSunAndSteelOnCrafting() {
        var recipe = RecipeTestData.recipes().get("sunblade");
        assertInstanceOf(TransmuteRecipe.class, Recipe.CODEC.parse(RecipeTestData.ops(), recipe).getOrThrow());
        assertEquals("agartha:vael_sword", recipe.get("input").getAsString());
        assertEquals("agartha:sunshard", recipe.get("material").getAsString());
        assertEquals("agartha:sunblade", RecipeTestData.resultId(recipe));

        var criteria = RecipeTestData.read(RecipeTestData.DATA.resolve("advancement/keepers/sun_and_steel.json"))
                .getAsJsonObject("criteria");
        assertEquals(1, criteria.size());
        var crafted = criteria.getAsJsonObject("crafted");
        assertEquals("minecraft:recipe_crafted", crafted.get("trigger").getAsString());
        assertEquals("agartha:sunblade", crafted.getAsJsonObject("conditions").get("recipe_id").getAsString());
    }
}
