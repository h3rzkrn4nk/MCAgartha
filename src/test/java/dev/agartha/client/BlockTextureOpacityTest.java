package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * A block model drawn as a solid full cube (vanilla's cube parents, no cutout or translucent
 * render type) renders texture alpha as nothing: the faces behind show through, and the
 * cube still culls its neighbours, so the world looks holed. Every texture such a model uses
 * must be fully opaque.
 */
class BlockTextureOpacityTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
            .resolve("assets/agartha");
    /** Vanilla parents that draw every face of the unit cube. */
    private static final Set<String> FULL_CUBES = Set.of("minecraft:block/cube", "minecraft:block/cube_all",
            "minecraft:block/cube_column", "minecraft:block/cube_column_horizontal", "minecraft:block/cube_bottom_top",
            "minecraft:block/cube_top", "minecraft:block/orientable", "minecraft:block/orientable_vertical",
            "minecraft:block/orientable_with_bottom", "minecraft:block/cube_directional", "minecraft:block/cube_mirrored_all",
            "minecraft:block/cube_north_west_mirrored_all");

    /** Glass-like blocks registered with noOcclusion: they never cull their neighbours, so
     *  their faint alpha cannot open a hole into the terrain behind. */
    private static final Set<String> NON_OCCLUDING = Set.of("agartha:block/crustglass");

    private final Map<String, JsonObject> models = new HashMap<>();

    @Test void solidFullCubesHaveOpaqueTextures() throws IOException {
        Set<String> checked = new TreeSet<>();
        List<String> holed = new ArrayList<>();
        for (String model : blockstateModels()) {
            if (!model.startsWith("agartha:") || NON_OCCLUDING.contains(model)) continue;
            Chain chain = resolve(model);
            if (!chain.fullCube || chain.renderType != null) continue;
            for (String texture : chain.textures()) {
                if (!texture.startsWith("agartha:") || !checked.add(texture)) continue;
                int clear = clearPixels(texture);
                if (clear > 0) holed.add(texture + " (" + clear + " clear pixels, model " + model + ")");
            }
        }
        assertTrue(checked.size() > 100, "checked only " + checked.size() + " textures");
        assertEquals(List.of(), holed);
    }

    @Test void sinterwoodCrustIsSolid() throws IOException {
        Chain crust = resolve("agartha:block/sinterwood_crust");
        assertTrue(crust.fullCube);
        assertEquals(0, clearPixels("agartha:block/sinterwood_crust"));
    }

    private record Chain(boolean fullCube, String renderType, Map<String, String> textureMap) {
        Set<String> textures() {
            Set<String> out = new LinkedHashSet<>();
            for (String value : textureMap.values()) {
                String target = value;
                for (int guard = 0; target.startsWith("#") && guard < 16; guard++) {
                    target = textureMap.getOrDefault(target.substring(1), target);
                }
                if (!target.startsWith("#")) out.add(target.contains(":") ? target : "minecraft:" + target);
            }
            return out;
        }
    }

    private Chain resolve(String model) throws IOException {
        boolean fullCube = false;
        String renderType = null;
        Map<String, String> textures = new HashMap<>();
        String current = model.contains(":") ? model : "minecraft:" + model;
        for (int guard = 0; current != null && guard < 32; guard++) {
            if (FULL_CUBES.contains(current)) {
                fullCube = true;
                break;
            }
            if (!current.startsWith("agartha:")) break;
            JsonObject json = model(current);
            // Elements of the model's own replace the parent's cube.
            if (json.has("elements")) break;
            if (renderType == null && json.has("render_type")) renderType = json.get("render_type").getAsString();
            if (json.has("textures")) {
                for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("textures").entrySet()) {
                    textures.putIfAbsent(entry.getKey(), entry.getValue().getAsString());
                }
            }
            String parent = json.has("parent") ? json.get("parent").getAsString() : null;
            current = parent == null ? null : parent.contains(":") ? parent : "minecraft:" + parent;
        }
        return new Chain(fullCube, renderType, textures);
    }

    private JsonObject model(String id) throws IOException {
        JsonObject cached = models.get(id);
        if (cached != null) return cached;
        Path file = ASSETS.resolve("models/" + id.substring("agartha:".length()) + ".json");
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            models.put(id, json);
            return json;
        }
    }

    private static int clearPixels(String texture) throws IOException {
        Path file = ASSETS.resolve("textures/" + texture.substring("agartha:".length()) + ".png");
        BufferedImage image = ImageIO.read(file.toFile());
        int clear = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) < 255) clear++;
            }
        }
        return clear;
    }

    private static Set<String> blockstateModels() throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.list(ASSETS.resolve("blockstates"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    collectModels(JsonParser.parseReader(reader), out);
                }
            }
        }
        return out;
    }

    private static void collectModels(JsonElement element, Set<String> out) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(e -> collectModels(e, out));
        } else if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("model") && entry.getValue().isJsonPrimitive()) {
                    String model = entry.getValue().getAsString();
                    out.add(model.contains(":") ? model : "minecraft:" + model);
                } else {
                    collectModels(entry.getValue(), out);
                }
            }
        }
    }
}
