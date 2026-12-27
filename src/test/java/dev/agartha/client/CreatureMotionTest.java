package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CreatureMotionTest {
    private static JsonObject read(String directory, String id) throws IOException {
        var path = Path.of(System.getProperty("agartha.resources", "src/main/resources"),
                "assets/agartha/geckolib", directory, "entity/creature", id + ".json");
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    @Test void boundFormsHaveCompleteMotionAndMatchingAtlases() throws IOException {
        for (String id : List.of("vril_steed", "vril_steed_cat", "vril_steed_serpent")) {
            var clips = read("animations", id).getAsJsonObject("animations");
            assertEquals(Set.of("misc.idle", "move.walk", "move.run", "move.water", "move.leap"), clips.keySet());
            for (var clip : clips.entrySet()) {
                var tracks = clip.getValue().getAsJsonObject().getAsJsonObject("bones");
                assertFalse(tracks.has("saddle"), id);
                assertFalse(tracks.has("root") && !clip.getKey().equals("move.water"), id);
            }
            var model = read("models", id).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            var dimensions = model.getAsJsonObject("description");
            for (String suffix : List.of(".png", "_glow.png")) {
                var texture = Path.of(System.getProperty("agartha.resources", "src/main/resources"),
                        "assets/agartha/textures/entity/creature", id + suffix);
                var image = ImageIO.read(texture.toFile());
                assertEquals(dimensions.get("texture_width").getAsInt(), image.getWidth());
                assertEquals(dimensions.get("texture_height").getAsInt(), image.getHeight());
            }
        }
    }

    @Test void tracksResolveOnEachRigAndLoopsClose() throws IOException {
        for (String id : List.of("spirit_deer", "vril_steed", "vril_steed_cat", "vril_steed_serpent", "hollowed", "hollowed_archer",
                "hollowed_creeper", "sky_whale")) {
            var bones = new HashSet<String>();
            var model = read("models", id).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for (var bone : model.getAsJsonArray("bones")) {
                assertTrue(bones.add(bone.getAsJsonObject().get("name").getAsString()), id);
            }
            String clips = id.equals("hollowed_archer") ? "hollowed" : id;
            for (var entry : read("animations", clips).getAsJsonObject("animations").entrySet()) {
                var clip = entry.getValue().getAsJsonObject();
                for (var track : clip.getAsJsonObject("bones").entrySet()) {
                    String context = id + "/" + entry.getKey() + "/" + track.getKey();
                    assertTrue(bones.contains(track.getKey()), context);
                    if (!clip.get("loop").getAsBoolean()) continue;
                    for (var channel : track.getValue().getAsJsonObject().entrySet()) {
                        var frames = channel.getValue().getAsJsonObject().entrySet().stream().toList();
                        assertEquals(0, Double.parseDouble(frames.getFirst().getKey()), context);
                        assertEquals(clip.get("animation_length").getAsDouble(),
                                Double.parseDouble(frames.getLast().getKey()), context);
                        assertEquals(frames.getFirst().getValue(), frames.getLast().getValue(), context);
                    }
                }
            }
        }
    }
}
