package dev.agartha.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.agartha.item.VaelSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import org.junit.jupiter.api.Test;

/** The specialised Vael sets: every piece can be made, enchanted, drawn and named. */
class VaelSetTest {
    private static final Map<String, String> MATERIALS = Map.of("sun_forged", "agartha:sunheart_ember",
            "hollowbone", "agartha:hollowbone_shard", "galewoven", "agartha:bright_feather", "moonglass", "agartha:moonpearl");
    private static final Map<String, String> SLOTS = Map.of("helmet", "head_armor", "chestplate", "chest_armor", "winged_chestplate", "chest_armor",
            "leggings", "leg_armor", "boots", "foot_armor");
    private static final Path ASSETS = RecipeTestData.RESOURCES.resolve("assets/agartha");

    @Test void everyPieceIsForgedFromItsVaelPiece() {
        MATERIALS.forEach((set, material) -> SLOTS.keySet().forEach(piece -> {
            JsonObject recipe = RecipeTestData.recipes().get(set + "_" + piece + "_smithing");
            // The smithing recipe copies the base's components: enchantments, wear and name carry over.
            assertEquals("agartha:vael_" + piece, recipe.getAsJsonObject("base").get("item").getAsString());
            assertEquals(material, recipe.getAsJsonObject("addition").get("item").getAsString());
            assertEquals("agartha:" + set + "_" + piece, RecipeTestData.resultId(recipe));
            assertInstanceOf(SmithingTransformRecipe.class, Recipe.CODEC.parse(RecipeTestData.ops(), recipe).getOrThrow());
        }));
    }

    @Test void everyPieceTakesArmourEnchantments() {
        SLOTS.forEach((piece, slot) -> {
            for (String tag : List.of(slot, "armor", "durability", "vanishing")) {
                Set<String> values = new HashSet<>();
                RecipeTestData.read(RecipeTestData.RESOURCES.resolve("data/minecraft/tags/item/enchantable/" + tag + ".json"))
                        .getAsJsonArray("values").forEach(v -> values.add(v.getAsString()));
                for (String set : MATERIALS.keySet()) assertTrue(values.contains("agartha:" + set + "_" + piece), tag + " " + set);
            }
        });
    }

    @Test void everyPieceIsDrawnAndNamed() {
        JsonObject lang = RecipeTestData.read(ASSETS.resolve("lang/en_us.json"));
        for (String set : MATERIALS.keySet()) {
            JsonObject layers = RecipeTestData.read(ASSETS.resolve("equipment/" + set + ".json")).getAsJsonObject("layers");
            for (String layer : List.of("humanoid", "humanoid_leggings")) {
                assertEquals("agartha:" + set, layers.getAsJsonArray(layer).get(0).getAsJsonObject().get("texture").getAsString());
                assertTrue(Files.exists(ASSETS.resolve("textures/entity/equipment/" + layer + "/" + set + ".png")), set);
            }
            JsonObject winged = RecipeTestData.read(ASSETS.resolve("equipment/" + set + "_winged.json")).getAsJsonObject("layers");
            assertEquals("agartha:" + set, winged.getAsJsonArray("humanoid").get(0).getAsJsonObject().get("texture").getAsString());
            assertEquals("agartha:" + set + "_wings", winged.getAsJsonArray("wings").get(0).getAsJsonObject().get("texture").getAsString());
            assertTrue(Files.exists(ASSETS.resolve("textures/entity/equipment/wings/" + set + "_wings.png")), set);
            for (String line : List.of("", ".1", ".2")) assertTrue(lang.has("armor_set.agartha." + set + line), set + line);
            for (String piece : SLOTS.keySet()) {
                String item = set + "_" + piece;
                assertTrue(lang.has("item.agartha." + item), item);
                assertTrue(Files.exists(ASSETS.resolve("items/" + item + ".json")), item);
                assertTrue(Files.exists(ASSETS.resolve("models/item/" + item + ".json")), item);
                assertTrue(Files.exists(ASSETS.resolve("textures/item/" + item + ".png")), item);
            }
        }
    }

    @Test void theRareMaterialsAreFoundButNeverMade() {
        Map<String, List<String>> found = Map.of(
                "agartha:sunheart_ember", List.of("blocks/volcanic_bomb", "chests/sun_temple_balcony", "chests/heart_of_the_sun_sanctum"),
                "agartha:moonpearl", List.of("entities/hollowed_drowned", "chests/atlantis_observatory", "chests/seeker_camp"));
        found.forEach((item, tables) -> {
            for (String table : tables) assertTrue(RecipeTestData.read(RecipeTestData.DATA.resolve("loot_table/" + table + ".json"))
                    .toString().contains("\"" + item + "\""), table);
            RecipeTestData.recipes().forEach((name, recipe) -> assertTrue(!item.equals(RecipeTestData.resultId(recipe)), name));
        });
    }

    @Test void marrowThirstHealsAShareUpToTwoHearts() {
        assertEquals(1.5F, VaelSet.drain(10F), 1.0e-4F);
        assertEquals(4F, VaelSet.drain(100F));
        assertEquals(0F, VaelSet.drain(-1F));
    }
}
