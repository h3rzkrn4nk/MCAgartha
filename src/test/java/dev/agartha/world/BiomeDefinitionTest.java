package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.world.level.levelgen.GenerationStep;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Every Agartha biome file: complete, and every feature, carver and tag it names exists. */
class BiomeDefinitionTest {
    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Set<String> SPAWN_CATEGORIES = Set.of("monster", "creature", "ambient", "axolotls",
            "underground_water_creature", "water_creature", "water_ambient", "misc");

    static Stream<String> biomes() { return BiomeTestData.biomeFiles().stream(); }

    private static JsonObject biome(String name) {
        return BiomeTestData.read(BiomeTestData.BIOMES.resolve(name + ".json"));
    }

    @ParameterizedTest @MethodSource("biomes")
    void hasTheRequiredFields(String name) {
        JsonObject b = biome(name);
        List<String> problems = new ArrayList<>();
        for (String field : List.of("temperature", "downfall")) {
            if (!b.has(field) || !b.get(field).isJsonPrimitive() || !b.get(field).getAsJsonPrimitive().isNumber())
                problems.add(field + " missing or not a number");
        }
        if (!b.has("has_precipitation") || !b.get("has_precipitation").getAsJsonPrimitive().isBoolean())
            problems.add("has_precipitation missing or not a boolean");
        if (!b.has("effects") || !b.getAsJsonObject("effects").has("water_color")) problems.add("effects.water_color missing");
        for (String field : List.of("features", "carvers", "spawners", "spawn_costs"))
            if (!b.has(field)) problems.add(field + " missing");
        if (b.has("temperature_modifier")) {
            String modifier = b.get("temperature_modifier").getAsString();
            if (!modifier.equals("none") && !modifier.equals("frozen")) problems.add("unknown temperature_modifier " + modifier);
        }
        assertEquals(List.of(), problems, name);
    }

    @ParameterizedTest @MethodSource("biomes")
    void climateValuesAreSane(String name) {
        JsonObject b = biome(name);
        float temperature = b.get("temperature").getAsFloat(), downfall = b.get("downfall").getAsFloat();
        assertTrue(temperature >= -1 && temperature <= 2.5, name + " temperature " + temperature);
        assertTrue(downfall >= 0 && downfall <= 1, name + " downfall " + downfall);
    }

    @ParameterizedTest @MethodSource("biomes")
    void colorsAreHexRgb(String name) {
        List<String> problems = new ArrayList<>();
        collectColors(biome(name), "", problems);
        assertEquals(List.of(), problems, name);
    }

    private static void collectColors(JsonElement element, String path, List<String> problems) {
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
                String child = path.isEmpty() ? e.getKey() : path + "." + e.getKey();
                if (e.getKey().endsWith("_color") && e.getValue().isJsonPrimitive()) {
                    var value = e.getValue().getAsJsonPrimitive();
                    if (value.isString() ? !COLOR.matcher(value.getAsString()).matches() : !value.isNumber())
                        problems.add(child + " = " + value);
                } else {
                    collectColors(e.getValue(), child, problems);
                }
            }
        } else if (element.isJsonArray()) {
            for (JsonElement e : element.getAsJsonArray()) collectColors(e, path + "[]", problems);
        }
    }

    @ParameterizedTest @MethodSource("biomes")
    void featureStepsMatchTheDecorationSteps(String name) {
        JsonArray steps = biome(name).getAsJsonArray("features");
        assertTrue(steps.size() <= GenerationStep.Decoration.values().length,
                name + " lists " + steps.size() + " feature steps; there are " + GenerationStep.Decoration.values().length);
    }

    @ParameterizedTest @MethodSource("biomes")
    void everyPlacedFeatureExistsAndIsListedOncePerStep(String name) {
        List<String> problems = new ArrayList<>();
        JsonArray steps = biome(name).getAsJsonArray("features");
        for (int step = 0; step < steps.size(); step++) {
            Set<String> seen = new HashSet<>();
            for (JsonElement feature : steps.get(step).getAsJsonArray()) {
                String id = feature.getAsString();
                if (!seen.add(id)) problems.add("step " + step + " lists " + id + " twice");
                if (BiomeTestData.resolve("worldgen/placed_feature", id) == null) problems.add("missing placed feature " + id);
            }
        }
        assertEquals(List.of(), problems, name);
    }

    @ParameterizedTest @MethodSource("biomes")
    void everyCarverExists(String name) {
        // 1.21.1 keys carvers by carving step (air, liquid); each holds an id, a tag or a list.
        List<String> ids = new ArrayList<>();
        for (var step : biome(name).getAsJsonObject("carvers").entrySet()) {
            JsonElement carvers = step.getValue();
            if (carvers.isJsonArray()) carvers.getAsJsonArray().forEach(c -> ids.add(c.getAsString()));
            else ids.add(carvers.getAsString());
        }
        List<String> missing = ids.stream().filter(id -> !id.startsWith("#"))
                .filter(id -> BiomeTestData.resolve("worldgen/configured_carver", id) == null).toList();
        assertEquals(List.of(), missing, name);
    }

    @ParameterizedTest @MethodSource("biomes")
    void spawnersUseKnownCategories(String name) {
        JsonObject spawners = biome(name).getAsJsonObject("spawners");
        List<String> unknown = spawners.keySet().stream().filter(k -> !SPAWN_CATEGORIES.contains(k)).toList();
        assertEquals(List.of(), unknown, name);
        for (var category : spawners.entrySet())
            for (JsonElement spawn : category.getValue().getAsJsonArray()) {
                JsonObject s = spawn.getAsJsonObject();
                int min = s.get("minCount").getAsInt(), max = s.get("maxCount").getAsInt();
                assertTrue(min >= 0 && min <= max, name + " " + category.getKey() + " counts " + min + ".." + max);
                assertTrue(s.get("weight").getAsInt() > 0, name + " " + category.getKey() + " weight");
            }
    }

    @Test void everyPlacedFeatureUsedByABiomePointsAtAnExistingConfiguredFeature() {
        Set<String> placed = new HashSet<>();
        biomes().forEach(name -> biome(name).getAsJsonArray("features")
                .forEach(step -> step.getAsJsonArray().forEach(f -> placed.add(f.getAsString()))));
        List<String> problems = new ArrayList<>();
        for (String id : placed) {
            JsonObject feature = BiomeTestData.resolve("worldgen/placed_feature", id);
            if (feature == null) continue; // reported per biome
            JsonElement configured = feature.get("feature");
            if (configured.isJsonPrimitive() && BiomeTestData.resolve("worldgen/configured_feature", configured.getAsString()) == null)
                problems.add(id + " -> " + configured.getAsString());
        }
        assertEquals(List.of(), problems.stream().sorted().toList());
    }

    /** Trees named inside another feature are looked up only while a chunk generates, and a missing one crashes the game. */
    @Test void everyFeatureNamedInsideAConfiguredFeatureExists() throws IOException {
        List<String> problems = new ArrayList<>();
        try (var files = Files.walk(BiomeTestData.DATA.resolve("worldgen/configured_feature"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".json")).toList())
                missingFeatures(BiomeTestData.read(file).get("config"), file.getFileName().toString(), problems);
        }
        assertEquals(List.of(), problems.stream().sorted().toList());
    }

    private static void missingFeatures(JsonElement part, String file, List<String> problems) {
        if (part == null) return;
        if (part.isJsonArray()) part.getAsJsonArray().forEach(entry -> missingFeatures(entry, file, problems));
        if (!part.isJsonObject()) return;
        for (var entry : part.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            if (!entry.getKey().equals("feature") || !value.isJsonPrimitive()) missingFeatures(value, file, problems);
            else if (BiomeTestData.resolve("worldgen/configured_feature", value.getAsString()) == null
                    && BiomeTestData.resolve("worldgen/placed_feature", value.getAsString()) == null)
                problems.add(file + " -> " + value.getAsString());
        }
    }

    @Test void everyBiomeHasAnEnglishName() throws IOException {
        var lang = com.google.gson.JsonParser.parseString(Files.readString(
                BiomeTestData.RESOURCES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        List<String> missing = biomes().filter(name -> !lang.has("biome.agartha." + name)).toList();
        assertEquals(List.of(), missing);
    }

    @Test void biomeTagsOnlyNameExistingBiomes() throws IOException {
        Path tags = BiomeTestData.DATA.resolve("tags/worldgen/biome");
        List<String> problems = new ArrayList<>();
        // Includes the has_structure/ tags one folder down.
        try (Stream<Path> files = Files.walk(tags)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                for (JsonElement value : BiomeTestData.read(file).getAsJsonArray("values")) {
                    String id = value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString();
                    if (id.startsWith("#")) continue;
                    if (BiomeTestData.resolve("worldgen/biome", id) == null) problems.add(file.getFileName() + ": " + id);
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    /** The agartha_ores biome modifier adds Agartha's ores (incl. Vael ore, which only
     *  generates through it) to #agartha:has_ores; every biome of the dimension needs them. */
    @Test void everyDimensionBiomeGetsAgarthaOres() {
        var members = FeatureOrderTest.tagMembers("agartha:has_ores");
        List<String> missing = BiomeTestData.entries().stream().map(BiomeTestData.Entry::biome).distinct()
                .filter(b -> !members.contains(b)).sorted().toList();
        assertEquals(List.of(), missing);
    }

    @Test void biomeTagsTheCodeReliesOnExist() {
        for (String tag : List.of("has_ores", "has_surface_water", "volcanic"))
            assertTrue(Files.exists(BiomeTestData.DATA.resolve("tags/worldgen/biome/" + tag + ".json")), tag);
    }
}
