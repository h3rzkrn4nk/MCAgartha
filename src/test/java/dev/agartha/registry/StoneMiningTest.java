package dev.agartha.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import org.junit.jupiter.api.Test;

/**
 * Agartha's stone mines like vanilla stone: a pickaxe speeds it up (minecraft:mineable/pickaxe)
 * and bare hands are slow and drop nothing (requiresCorrectToolForDrops).
 */
class StoneMiningTest {
    private static final Path TAGS = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
            .resolve("data/minecraft/tags/block/mineable");
    private static final Set<SoundType> STONY = Set.of(SoundType.STONE, SoundType.DEEPSLATE, SoundType.DEEPSLATE_BRICKS,
            SoundType.DEEPSLATE_TILES, SoundType.POLISHED_DEEPSLATE, SoundType.TUFF, SoundType.TUFF_BRICKS,
            SoundType.CALCITE, SoundType.BASALT, SoundType.NETHER_BRICKS, SoundType.MUD_BRICKS,
            SoundType.DRIPSTONE_BLOCK, SoundType.AMETHYST, SoundType.GLASS);

    private static Set<String> tag(String tool) throws IOException {
        Set<String> values = new HashSet<>();
        Path file = TAGS.resolve(tool + ".json");
        if (!Files.exists(file)) return values;
        JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("values")
                .forEach(v -> values.add(v.getAsString()));
        return values;
    }

    @Test void stoneNeedsAPickaxe() throws IOException {
        Set<String> pickaxe = tag("pickaxe"), axe = tag("axe"), shovel = tag("shovel"), hoe = tag("hoe");
        List<String> notMineable = new ArrayList<>(), handDrops = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            var key = BuiltInRegistries.BLOCK.getKey(block);
            if (!key.getNamespace().equals("agartha")) continue;
            var state = block.defaultBlockState();
            String id = key.toString();
            if (state.getDestroySpeed(null, null) < 1.0F) continue; // plants, glass panes, instant blocks
            boolean stony = STONY.contains(state.getSoundType()) && !axe.contains(id) && !shovel.contains(id) && !hoe.contains(id);
            if (!stony) continue;
            if (!pickaxe.contains(id)) notMineable.add(id);
            if (!state.requiresCorrectToolForDrops()) handDrops.add(id);
        }
        assertEquals(List.of(), notMineable, "stone blocks missing from minecraft:mineable/pickaxe");
        assertEquals(List.of(), handDrops, "stone blocks that drop and mine fast by hand");
    }
}
