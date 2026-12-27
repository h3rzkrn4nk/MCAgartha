package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.GenerationStep;
import org.junit.jupiter.api.Test;

/** Minecraft builds one feature order per decoration step from every biome the dimension can
 *  produce and refuses to load it ("Feature order cycle found") when two biomes list shared
 *  features in contradicting orders. This rebuilds those lists, including the features
 *  NeoForge biome modifiers append, and checks each step for cycles. */
class FeatureOrderTest {
    private static final int STEPS = GenerationStep.Decoration.values().length;

    @Test void noDecorationStepHasAFeatureOrderCycle() throws IOException {
        Map<String, List<List<String>>> biomes = featureLists();
        List<String> cycles = new ArrayList<>();
        for (int step = 0; step < STEPS; step++) {
            Map<String, Set<String>> edges = new LinkedHashMap<>();
            for (var lists : biomes.values()) {
                List<String> features = step < lists.size() ? lists.get(step) : List.of();
                for (int i = 0; i + 1 < features.size(); i++)
                    edges.computeIfAbsent(features.get(i), k -> new LinkedHashSet<>()).add(features.get(i + 1));
            }
            List<String> cycle = findCycle(edges);
            if (cycle != null) cycles.add(GenerationStep.Decoration.values()[step] + ": " + String.join(" -> ", cycle)
                    + "  (" + biomesWith(biomes, step, cycle) + ")");
        }
        assertEquals(List.of(), cycles, "run tools/feature_order.py --write to restore one global order");
    }

    @Test void biomeModifiersNameExistingFeaturesAndSteps() throws IOException {
        for (var modifier : modifiers()) {
            for (String feature : modifier.features())
                assertNotNull(BiomeTestData.resolve("worldgen/placed_feature", feature), modifier.name() + ": " + feature);
            assertNotNull(stepIndex(modifier.step()), modifier.name() + ": unknown step " + modifier.step());
            for (String biome : modifier.biomes()) {
                if (biome.startsWith("#")) assertNotNull(tagMembers(biome.substring(1)), modifier.name() + ": missing tag " + biome);
                else assertNotNull(BiomeTestData.resolve("worldgen/biome", biome), modifier.name() + ": missing biome " + biome);
            }
        }
    }

    /** Biome id -> feature ids per step, as the game has them after biome modifiers. */
    static Map<String, List<List<String>>> featureLists() throws IOException {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        for (var entry : BiomeTestData.entries()) {
            if (result.containsKey(entry.biome())) continue;
            JsonObject biome = BiomeTestData.resolve("worldgen/biome", entry.biome());
            assertNotNull(biome, entry.biome());
            List<List<String>> steps = new ArrayList<>();
            for (JsonElement step : biome.getAsJsonArray("features")) {
                List<String> features = new ArrayList<>();
                step.getAsJsonArray().forEach(f -> features.add(f.getAsString()));
                steps.add(features);
            }
            while (steps.size() < STEPS) steps.add(new ArrayList<>());
            result.put(entry.biome(), steps);
        }
        for (var modifier : modifiers()) {
            Set<String> members = new LinkedHashSet<>();
            for (String biome : modifier.biomes()) {
                if (biome.startsWith("#")) members.addAll(tagMembers(biome.substring(1)));
                else members.add(biome);
            }
            int step = stepIndex(modifier.step());
            for (var biome : result.entrySet()) {
                if (!members.contains(biome.getKey())) continue;
                List<String> features = biome.getValue().get(step);
                for (String feature : modifier.features()) if (!features.contains(feature)) features.add(feature);
            }
        }
        return result;
    }

    record Modifier(String name, List<String> biomes, String step, List<String> features) {}

    static List<Modifier> modifiers() throws IOException {
        Path folder = BiomeTestData.DATA.resolve("neoforge/biome_modifier");
        List<Modifier> list = new ArrayList<>();
        if (!Files.isDirectory(folder)) return list;
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.sorted().toList()) {
                JsonObject json = BiomeTestData.read(file);
                if (!json.get("type").getAsString().equals("neoforge:add_features")) continue;
                list.add(new Modifier(file.getFileName().toString(), strings(json.get("biomes")),
                        json.get("step").getAsString(), strings(json.get("features"))));
            }
        }
        return list;
    }

    /** One value or a list of them. */
    private static List<String> strings(JsonElement value) {
        List<String> all = new ArrayList<>();
        if (value.isJsonArray()) value.getAsJsonArray().forEach(x -> all.add(x.getAsString()));
        else all.add(value.getAsString());
        return all;
    }

    private static Integer stepIndex(String name) {
        for (var step : GenerationStep.Decoration.values())
            if (step.getSerializedName().equals(name) || step.name().toLowerCase(Locale.ROOT).equals(name)) return step.ordinal();
        return null;
    }

    /** Biome ids in a biome tag, following nested tags; vanilla tags come from the jar. */
    static Set<String> tagMembers(String tag) {
        ResourceLocation id = ResourceLocation.parse(tag);
        Path local = BiomeTestData.RESOURCES.resolve("data/" + id.getNamespace() + "/tags/worldgen/biome/" + id.getPath() + ".json");
        JsonObject json = Files.exists(local) ? BiomeTestData.read(local)
                : id.getNamespace().equals("minecraft") ? BiomeTestData.vanilla("tags/worldgen/biome/" + id.getPath() + ".json") : null;
        if (json == null) return null;
        Set<String> members = new LinkedHashSet<>();
        for (JsonElement value : json.getAsJsonArray("values")) {
            String member = value.isJsonObject() ? value.getAsJsonObject().get("id").getAsString() : value.getAsString();
            if (member.startsWith("#")) {
                Set<String> nested = tagMembers(member.substring(1));
                if (nested != null) members.addAll(nested);
            } else {
                members.add(member.contains(":") ? member : "minecraft:" + member);
            }
        }
        return members;
    }

    private static List<String> findCycle(Map<String, Set<String>> edges) {
        Map<String, Integer> state = new HashMap<>(); // 1 = on stack, 2 = done
        for (String start : edges.keySet()) {
            if (state.containsKey(start)) continue;
            ArrayDeque<String> path = new ArrayDeque<>();
            ArrayDeque<java.util.Iterator<String>> iterators = new ArrayDeque<>();
            path.push(start);
            iterators.push(edges.getOrDefault(start, Set.of()).iterator());
            state.put(start, 1);
            while (!path.isEmpty()) {
                var it = iterators.peek();
                if (it.hasNext()) {
                    String next = it.next();
                    Integer s = state.get(next);
                    if (s == null) {
                        state.put(next, 1);
                        path.push(next);
                        iterators.push(edges.getOrDefault(next, Set.of()).iterator());
                    } else if (s == 1) {
                        List<String> cycle = new ArrayList<>();
                        var order = new ArrayList<>(path);
                        java.util.Collections.reverse(order);
                        cycle.addAll(order.subList(order.indexOf(next), order.size()));
                        cycle.add(next);
                        return cycle;
                    }
                } else {
                    state.put(path.pop(), 2);
                    iterators.pop();
                }
            }
        }
        return null;
    }

    private static String biomesWith(Map<String, List<List<String>>> biomes, int step, List<String> cycle) {
        List<String> names = new ArrayList<>();
        for (var b : biomes.entrySet()) {
            List<String> features = b.getValue().get(step);
            for (int i = 0; i + 1 < cycle.size(); i++) {
                int a = features.indexOf(cycle.get(i)), c = features.indexOf(cycle.get(i + 1));
                if (a >= 0 && c > a) { names.add(b.getKey()); break; }
            }
        }
        return String.join(", ", names);
    }
}
