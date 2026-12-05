package dev.agartha.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Agartha's recipe and advancement files, and registry access for decoding them. */
final class RecipeTestData {
    static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    static final Path DATA = RESOURCES.resolve("data/agartha");
    static final Path RECIPES = DATA.resolve("recipe");
    static final Path ADVANCEMENTS = DATA.resolve("advancement/recipes");

    private static Map<String, JsonObject> recipes;

    private RecipeTestData() {}

    static JsonObject read(Path path) {
        try {
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Recipe name (file stem) -> JSON, sorted by name. */
    static synchronized Map<String, JsonObject> recipes() {
        if (recipes != null) return recipes;
        Map<String, JsonObject> map = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(RECIPES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString();
                map.put(name.substring(0, name.length() - 5), read(file));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return recipes = map;
    }

    static Stream<String> recipeNames() { return recipes().keySet().stream(); }

    /** Every ingredient id of a recipe (items and #tags), as written. */
    static List<String> ingredients(JsonObject recipe) {
        List<String> found = new ArrayList<>();
        String type = recipe.get("type").getAsString();
        switch (type) {
            case "minecraft:crafting_shaped" -> recipe.getAsJsonObject("key").entrySet().forEach(e -> collect(e.getValue(), found));
            case "minecraft:crafting_shapeless" -> collect(recipe.get("ingredients"), found);
            case "minecraft:smithing_transform" -> List.of("template", "base", "addition")
                    .forEach(part -> { if (recipe.has(part)) collect(recipe.get(part), found); });
            case "agartha:crafting_transmute" -> List.of("input", "material")
                    .forEach(part -> { if (recipe.has(part)) collect(recipe.get(part), found); });
            default -> { if (recipe.has("ingredient")) collect(recipe.get("ingredient"), found); }
        }
        return found;
    }

    private static void collect(JsonElement element, List<String> into) {
        if (element.isJsonPrimitive()) into.add(element.getAsString());
        else if (element.isJsonArray()) element.getAsJsonArray().forEach(e -> collect(e, into));
        else if (element.isJsonObject()) {
            // 1.21.1 ingredients are objects naming an item or a tag (#tag, as 26.1 writes it).
            JsonObject object = element.getAsJsonObject();
            if (object.has("item") && object.size() == 1) into.add(object.get("item").getAsString());
            else if (object.has("tag") && object.size() == 1) into.add("#" + object.get("tag").getAsString());
            else into.add("{object}" + element); // anything else is not an ingredient this mod writes
        }
    }

    static String resultId(JsonObject recipe) {
        JsonElement result = recipe.get("result");
        return result.isJsonObject() ? result.getAsJsonObject().get("id").getAsString() : result.getAsString();
    }

    static int resultCount(JsonObject recipe) {
        JsonElement result = recipe.get("result");
        return result.isJsonObject() && result.getAsJsonObject().has("count") ? result.getAsJsonObject().get("count").getAsInt() : 1;
    }

    static Optional<Item> item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id));
    }

    /** Whether an item tag is defined: by this mod, by vanilla, or by NeoForge's common tags. */
    static boolean itemTagExists(String tag) {
        ResourceLocation id = ResourceLocation.parse(tag.startsWith("#") ? tag.substring(1) : tag);
        String path = "data/" + id.getNamespace() + "/tags/item/" + id.getPath() + ".json";
        return Files.exists(RESOURCES.resolve(path)) || RecipeTestData.class.getClassLoader().getResource(path) != null;
    }

    /** Registry access for the game codecs. The test game loads no data packs, so no tag is
     *  bound; every tag decodes as an empty set and tag existence is checked separately. */
    static RegistryOps<JsonElement> ops() {
        HolderLookup.Provider base = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        HolderLookup.Provider lenient = new HolderLookup.Provider() {
            @Override public Stream<ResourceKey<? extends Registry<?>>> listRegistries() { return base.listRegistries(); }

            @Override public <T> Optional<HolderLookup.RegistryLookup<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
                return base.<T>lookup(key).<HolderLookup.RegistryLookup<T>>map(parent -> new HolderLookup.RegistryLookup.Delegate<T>() {
                    @Override public HolderLookup.RegistryLookup<T> parent() { return parent; }
                    @Override public Optional<HolderSet.Named<T>> get(TagKey<T> tag) {
                        return Optional.of(parent.get(tag).orElseGet(() -> HolderSet.emptyNamed(parent, tag)));
                    }
                });
            }
        };
        return RegistryOps.create(JsonOps.INSTANCE, lenient);
    }

    /** The unlock advancement written for a recipe by dev/generators/generate_recipe_advancements.py. */
    static Optional<Path> advancementFor(String recipe) {
        try (Stream<Path> files = Files.walk(ADVANCEMENTS)) {
            return files.filter(p -> p.getFileName().toString().equals(recipe + ".json")).findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
