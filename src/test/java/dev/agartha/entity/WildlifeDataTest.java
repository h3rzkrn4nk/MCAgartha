package dev.agartha.entity;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.agartha.entity.wildlife.WildlifeKind;
import dev.agartha.registry.AgarthaWildlife;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Every {@link WildlifeKind} has all the files it needs, and they agree with each other. */
class WildlifeDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(path))).getAsJsonObject();
    }

    private static Set<String> clips(WildlifeKind kind) {
        return switch (kind) {
            case GLOW_JELLYFISH, DREAM_RAY -> Set.of("move.swim");
            case GREAT_CANOPY_BIRD -> Set.of("misc.idle", "move.walk", "move.fly");
            default -> Set.of("misc.idle", "move.walk");
        };
    }

    @Test void modelsHaveEveryClipAndTracksResolve() throws IOException {
        for (WildlifeKind kind : WildlifeKind.values()) {
            var model = read("assets/agartha/geckolib/models/entity/wildlife/" + kind.id() + ".json")
                    .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            var size = model.getAsJsonObject("description");
            int width = size.get("texture_width").getAsInt(), height = size.get("texture_height").getAsInt();
            var bones = new HashSet<String>();
            for (var element : model.getAsJsonArray("bones")) {
                var bone = element.getAsJsonObject();
                assertTrue(bones.add(bone.get("name").getAsString()), kind + " repeats a bone");
                if (!bone.has("cubes")) continue;
                for (var cube : bone.getAsJsonArray("cubes")) {
                    var uv = cube.getAsJsonObject().getAsJsonArray("uv");
                    var box = cube.getAsJsonObject().getAsJsonArray("size");
                    int w = box.get(0).getAsInt(), h = box.get(1).getAsInt(), d = box.get(2).getAsInt();
                    assertTrue(uv.get(0).getAsInt() + 2 * (w + d) <= width && uv.get(1).getAsInt() + h + d <= height,
                            kind + " leaves its atlas");
                }
            }
            for (var element : model.getAsJsonArray("bones")) {
                var parent = element.getAsJsonObject().get("parent");
                assertTrue(parent == null || bones.contains(parent.getAsString()), kind + " has an orphan bone");
            }
            assertTrue(kind.home == WildlifeKind.Home.SEA || bones.contains("head"), kind + " has no head to turn");
            for (String suffix : new String[] {".png", "_glow.png"}) {
                var image = ImageIO.read(RESOURCES.resolve("assets/agartha/textures/entity/wildlife/" + kind.id() + suffix).toFile());
                assertEquals(width, image.getWidth(), kind + suffix);
                assertEquals(height, image.getHeight(), kind + suffix);
            }
            var animations = read("assets/agartha/geckolib/animations/entity/wildlife/" + kind.id() + ".json").getAsJsonObject("animations");
            assertTrue(animations.keySet().containsAll(clips(kind)), kind + " has only " + animations.keySet());
            for (var clip : animations.entrySet()) {
                boolean loop = clip.getValue().getAsJsonObject().get("loop").getAsBoolean();
                for (var track : clip.getValue().getAsJsonObject().getAsJsonObject("bones").entrySet()) {
                    String at = kind + "/" + clip.getKey() + "/" + track.getKey();
                    assertTrue(bones.contains(track.getKey()), at);
                    for (var channel : track.getValue().getAsJsonObject().entrySet()) {
                        var frames = channel.getValue().getAsJsonObject().entrySet().stream().toList();
                        assertEquals(frames.getFirst().getValue(), frames.getLast().getValue(), at + (loop ? " jumps" : " ends off its rest pose"));
                    }
                }
            }
        }
    }

    @Test void everyKindHasAHomeANameAndDrops() throws IOException {
        var lang = read("assets/agartha/lang/en_us.json");
        var sounds = read("assets/agartha/sounds.json");
        var homes = new java.util.HashMap<String, Set<String>>();
        try (var files = Files.list(RESOURCES.resolve("data/agartha/neoforge/biome_modifier"))) {
            for (Path file : files.filter(path -> path.getFileName().toString().startsWith("wildlife_")).toList()) {
                var modifier = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                var spawner = modifier.getAsJsonArray("spawners").get(0).getAsJsonObject();
                var kind = WildlifeKind.valueOf(spawner.get("type").getAsString().substring("agartha:".length()).toUpperCase(java.util.Locale.ROOT));
                assertTrue(spawner.get("maxCount").getAsInt() <= kind.group, kind + " herd");
                for (var biome : modifier.getAsJsonArray("biomes")) {
                    String path = biome.getAsString().substring("agartha:".length());
                    assertTrue(Files.exists(RESOURCES.resolve("data/agartha/worldgen/biome/" + path + ".json")), path);
                    assertTrue(homes.computeIfAbsent(kind.id(), id -> new HashSet<>()).add(path), kind + " is in " + path + " twice");
                }
            }
        }
        for (WildlifeKind kind : WildlifeKind.values()) {
            assertTrue(homes.containsKey(kind.id()), kind + " lives nowhere");
            assertTrue(lang.has("entity.agartha." + kind.id()) && lang.has("item.agartha." + kind.id() + "_spawn_egg"), kind.id());
            assertTrue(Files.exists(RESOURCES.resolve("data/agartha/loot_table/entities/" + kind.id() + ".json")), kind.id());
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/items/" + kind.id() + "_spawn_egg.json")), kind.id());
            assertEquals(kind.category, AgarthaWildlife.type(kind).getCategory());
            assertTrue(Files.exists(RESOURCES.resolve("data/agartha/tags/item/" + kind.id() + "_food.json"))
                    || kind.home == WildlifeKind.Home.SEA, kind.id());
            assertEquals(kind.tool != WildlifeKind.Tool.NONE,
                    Files.exists(RESOURCES.resolve("data/agartha/loot_table/harvest/" + kind.id() + ".json")), kind.id());
            for (String sound : new String[] {"ambient", "hurt", "death"}) {
                String key = AgarthaWildlife.sound(kind, sound).getLocation().getPath();
                assertTrue(sounds.has(key) && lang.has("subtitles.agartha." + key), key);
            }
        }
        // The spirit deer keep their woods to themselves: a quest depends on finding one.
        homes.values().forEach(biomes -> assertFalse(biomes.contains("mistwood") || biomes.contains("foggy_hills")));
    }
}
