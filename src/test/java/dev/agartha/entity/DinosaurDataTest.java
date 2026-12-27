package dev.agartha.entity;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.agartha.entity.dinosaur.DinosaurKind;
import dev.agartha.entity.dinosaur.DinosaurSpawning;
import dev.agartha.registry.AgarthaDinosaurs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.junit.jupiter.api.Test;

/** Every {@link DinosaurKind} has all the files it needs, and they agree with each other. */
class DinosaurDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(path))).getAsJsonObject();
    }

    private static Set<String> clips(DinosaurKind kind) {
        var clips = new HashSet<>(Set.of("misc.idle", "attack.strike", "move.run"));
        clips.add(kind.realm == DinosaurKind.Realm.WATER ? "move.swim" : "move.walk");
        if (kind.realm == DinosaurKind.Realm.SHORE) clips.add("move.swim");
        if (kind.realm == DinosaurKind.Realm.WATER) clips.add("misc.stranded");
        if (kind.roars()) clips.add("misc.roar");
        if (kind.grazes()) clips.add("misc.graze");
        return clips;
    }

    @Test void modelsHaveEveryClipAndTracksResolve() throws IOException {
        for (DinosaurKind kind : DinosaurKind.values()) {
            var model = read("assets/agartha/geckolib/models/entity/dinosaur/" + kind.id() + ".json")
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
            assertTrue(bones.contains("head"), kind + " has no head to turn");
            for (String suffix : new String[] {".png", "_glow.png"}) {
                var image = ImageIO.read(RESOURCES.resolve("assets/agartha/textures/entity/dinosaur/" + kind.id() + suffix).toFile());
                assertEquals(width, image.getWidth(), kind + suffix);
                assertEquals(height, image.getHeight(), kind + suffix);
            }
            var animations = read("assets/agartha/geckolib/animations/entity/dinosaur/" + kind.id() + ".json").getAsJsonObject("animations");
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
            for (Path file : files.filter(path -> path.getFileName().toString().startsWith("dinosaur_spawns_")).toList()) {
                var modifier = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                var spawner = modifier.getAsJsonArray("spawners").get(0).getAsJsonObject();
                var kind = DinosaurKind.valueOf(spawner.get("type").getAsString().substring("agartha:".length()).toUpperCase(java.util.Locale.ROOT));
                assertTrue(spawner.get("maxCount").getAsInt() <= kind.range.herd(), kind + " herd");
                for (var biome : modifier.getAsJsonArray("biomes")) {
                    String path = biome.getAsString().substring("agartha:".length());
                    assertTrue(Files.exists(RESOURCES.resolve("data/agartha/worldgen/biome/" + path + ".json")), path);
                    assertTrue(homes.computeIfAbsent(kind.id(), id -> new HashSet<>()).add(path), kind + " is in " + path + " twice");
                }
            }
        }
        for (DinosaurKind kind : DinosaurKind.values()) {
            assertTrue(homes.containsKey(kind.id()), kind + " lives nowhere");
            assertTrue(lang.has("entity.agartha." + kind.id()) && lang.has("item.agartha." + kind.id() + "_spawn_egg"), kind.id());
            assertTrue(Files.exists(RESOURCES.resolve("data/agartha/loot_table/entities/" + kind.id() + ".json")), kind.id());
            assertTrue(Files.exists(RESOURCES.resolve("assets/agartha/items/" + kind.id() + "_spawn_egg.json")), kind.id());
            assertEquals(kind.realm == DinosaurKind.Realm.WATER ? MobCategory.WATER_CREATURE : MobCategory.CREATURE,
                    AgarthaDinosaurs.type(kind).getCategory());
            for (String sound : new String[] {"ambient", "hurt", "death", "call"}) {
                String key = AgarthaDinosaurs.sound(kind.voice, sound).getLocation().getPath();
                assertTrue(sounds.has(key) && lang.has("subtitles.agartha." + key), key);
            }
        }
        // The spirit deer keep their woods to themselves: a quest depends on finding one.
        homes.values().forEach(biomes -> assertFalse(biomes.contains("mistwood") || biomes.contains("foggy_hills")));
    }

    @Test void huntersTakeSmallerPreyInReach() {
        assertTrue(DinosaurKind.TYRANNOSAURUS.hunts(DinosaurKind.TRICERATOPS));
        assertFalse(DinosaurKind.TYRANNOSAURUS.hunts(DinosaurKind.BRACHIOSAURUS));
        assertFalse(DinosaurKind.TYRANNOSAURUS.hunts(DinosaurKind.ICHTHYOSAURUS));
        assertTrue(DinosaurKind.MOSASAURUS.hunts(DinosaurKind.ELASMOSAURUS));
        assertFalse(DinosaurKind.TRICERATOPS.hunts(DinosaurKind.COMPSOGNATHUS));
        for (DinosaurKind kind : DinosaurKind.values()) assertFalse(kind.hunts(kind));
    }

    @Test void preyOfHungryHuntersIsReal() throws IOException {
        var prey = JsonParser.parseString(Files.readString(RESOURCES.resolve("data/agartha/tags/entity_type/hunter_prey.json")))
                .getAsJsonObject().getAsJsonArray("values");
        assertTrue(prey.size() >= 8);
        prey.forEach(id -> assertTrue(EntityType.byString(id.getAsString()).isPresent(), id.getAsString()));
    }

    @Test void rarityIsKeptOverManyRegions() {
        for (DinosaurKind kind : DinosaurKind.values()) {
            int homes = 0;
            for (int x = 0; x < 60; x++) {
                for (int z = 0; z < 60; z++) {
                    if (DinosaurSpawning.isHome(kind, 12345L, new BlockPos(x * 160, 100, z * 160))) homes++;
                }
            }
            assertEquals(1.0 / kind.range.rarity(), homes / 3600.0, 0.03, kind.id());
        }
    }
}
