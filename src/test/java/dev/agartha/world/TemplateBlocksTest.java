package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The game places a block it doesn't know as air, without a word: every template may name only blocks it has. */
class TemplateBlocksTest {
    private static final Path STRUCTURES = Path.of(System.getProperty("agartha.resources", "src/main/resources"), "data/agartha/structure");

    @Test void everyTemplateNamesBlocksTheGameHas() throws Exception {
        Map<String, String> unknown = new TreeMap<>();
        int templates = 0;
        try (var files = Files.walk(STRUCTURES)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".nbt")).toList()) {
                CompoundTag template = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                templates++;
                var palette = template.getList("palette", Tag.TAG_COMPOUND);
                for (int i = 0; i < palette.size(); i++) {
                    String name = palette.getCompound(i).getString("Name");
                    if (name.startsWith("minecraft:") && !BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(name)))
                        unknown.put(name, STRUCTURES.relativize(file).toString());
                }
            }
        }
        assertTrue(templates > 900, "templates: " + templates);
        assertEquals(Map.of(), unknown);
    }
}
