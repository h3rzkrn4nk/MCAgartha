package dev.agartha.config;

import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.JsonParser;
import dev.agartha.vril.VrilBalance;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import java.nio.file.Files;
import net.neoforged.fml.loading.FMLPaths;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TuningTest {
    @Test
    void overlayReplacesOnlyEditedResources() throws Exception {
        Tuning tuning = new Tuning();
        try (var input = Files.newBufferedReader(FMLPaths.CONFIGDIR.get().resolve("agartha-tuning.toml"))) {
            var config = new TomlParser().parse(input);
            assertTrue(tuning.overrides(config::get).isEmpty());
            config.set("magic.glyph.barrier.cost", 12.5);
            config.set("magic.glyph.barrier.cooldown", 80);
            var files = tuning.overrides(config::get);
            String path = "agartha/glyph/barrier.json";
            assertEquals(Set.of(path), files.keySet());
            var pack = new TuningPack(files);
            var id = Identifier.fromNamespaceAndPath("agartha", path);
            assertNull(pack.getResource(PackType.CLIENT_RESOURCES, id));
            try (var stream = pack.getResource(PackType.SERVER_DATA, id).get()) {
                var glyph = JsonParser.parseString(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals(12.5, glyph.get("cost").getAsDouble());
                assertEquals(80, glyph.get("cooldown").getAsInt());
                assertEquals("keeper", glyph.get("path").getAsString());
            }
        }
    }

    @Test
    void reloadUsesSavedValuesAndRejectsInvalidEditsTogether() throws Exception {
        Tuning tuning = new Tuning();
        String key = "magic.vril_pool_and_regeneration.base_max_vril";
        int original = VrilBalance.BASE_MAX_VRIL;
        try (var input = Files.newBufferedReader(FMLPaths.CONFIGDIR.get().resolve("agartha-tuning.toml"))) {
            var config = new TomlParser().parse(input);
            assertTrue(tuning.spec.isCorrect(config));
            try {
                config.set(key, 73);
                tuning.reload(config);
                assertEquals(73, VrilBalance.BASE_MAX_VRIL);
                config.set(key, -1);
                assertThrows(IllegalArgumentException.class, () -> tuning.reload(config));
                assertEquals(73, VrilBalance.BASE_MAX_VRIL);
            } finally {
                config.set(key, original);
                tuning.reload(config);
            }
        }
    }
}
