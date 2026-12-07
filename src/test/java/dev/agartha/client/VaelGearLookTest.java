package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Enchanted Vael gear shows its glowing laced look, in the inventory and worn. */
class VaelGearLookTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources", "src/main/resources")).resolve("assets/agartha");
    private static final List<String> GEAR = List.of("vael_pickaxe", "vael_axe", "vael_shovel", "vael_hoe", "vael_sword",
            "vael_helmet", "vael_chestplate", "vael_leggings", "vael_boots", "vael_winged_chestplate");

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    @Test void itemsSwitchToTheLacedLookWhenEnchanted() throws IOException {
        for (String item : GEAR) {
            JsonObject model = read(ASSETS.resolve("items/" + item + ".json")).getAsJsonObject("model");
            assertEquals("minecraft:condition", model.get("type").getAsString(), item);
            assertEquals("minecraft:has_component", model.get("property").getAsString(), item);
            assertEquals("minecraft:enchantments", model.get("component").getAsString(), item);
            // Every item has an (empty) enchantments component by default: only real ones count.
            assertTrue(model.get("ignore_default").getAsBoolean(), item);
            assertEquals("agartha:item/" + item + "_enchanted", model.getAsJsonObject("on_true").get("model").getAsString());
            assertEquals("agartha:item/" + item, model.getAsJsonObject("on_false").get("model").getAsString());
            for (String variant : List.of(item, item + "_enchanted")) {
                String texture = read(ASSETS.resolve("models/item/" + variant + ".json")).getAsJsonObject("textures")
                        .get("layer0").getAsString();
                assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.substring("agartha:".length()) + ".png")), texture);
            }
        }
    }

    @Test void toolsAreHeldLikeTools() throws IOException {
        for (String tool : List.of("vael_pickaxe", "vael_axe", "vael_shovel", "vael_hoe", "vael_sword"))
            for (String variant : List.of(tool, tool + "_enchanted"))
                assertEquals("minecraft:item/handheld", read(ASSETS.resolve("models/item/" + variant + ".json"))
                        .get("parent").getAsString(), variant);
    }

    @Test void wornTexturesHaveEnchantedTwins() {
        for (String texture : List.of("entity/equipment/humanoid/vael_robes", "entity/equipment/humanoid_leggings/vael_robes",
                "entity/equipment/wings/vael_wings")) {
            ResourceLocation plain = ResourceLocation.fromNamespaceAndPath("agartha", "textures/" + texture + ".png");
            ResourceLocation enchanted = VaelGearLook.enchantedTexture(true, plain);
            assertEquals("textures/" + texture + "_enchanted.png", enchanted.getPath());
            assertTrue(Files.exists(ASSETS.resolve(enchanted.getPath())), enchanted.toString());
            assertTrue(Files.exists(ASSETS.resolve(plain.getPath())), plain.toString());
            assertNull(VaelGearLook.enchantedTexture(false, plain), "unenchanted keeps the default");
            assertNull(VaelGearLook.enchantedTexture(true, enchanted), "never doubled");
        }
        // Other textures (trims, other mods) are left alone.
        assertNull(VaelGearLook.enchantedTexture(true, ResourceLocation.withDefaultNamespace("textures/entity/equipment/humanoid/iron.png")));
        assertNull(VaelGearLook.enchantedTexture(true, ResourceLocation.fromNamespaceAndPath("agartha", "textures/entity/equipment/humanoid/sun_forged.png")));
    }

    @Test void wingedChestplateWearsRobesAndWings() throws IOException {
        JsonObject layers = read(ASSETS.resolve("equipment/vael_winged.json")).getAsJsonObject("layers");
        assertEquals("agartha:vael_robes", layers.getAsJsonArray("humanoid").get(0).getAsJsonObject().get("texture").getAsString());
        assertEquals("agartha:vael_wings", layers.getAsJsonArray("wings").get(0).getAsJsonObject().get("texture").getAsString());
        assertTrue(Files.exists(ASSETS.resolve("textures/entity/equipment/wings/vael_wings.png")));
    }
}
