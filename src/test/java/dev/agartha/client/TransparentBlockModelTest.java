package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransparentBlockModelTest {
    @Test
    void transparentCropAndLanternModelsSpecifyTheirRenderLayer() throws Exception {
        Path models = Path.of(System.getProperty("agartha.resources", "src/main/resources"),
                "assets/agartha/models/block");
        List<String> cutout = new ArrayList<>();
        for (String crop : List.of("dreamroot", "lanternfruit", "deepwheat")) {
            int stages = crop.equals("deepwheat") ? 8 : 4;
            for (int age = 0; age < stages; age++) cutout.add(crop + "_stage" + age);
        }
        cutout.addAll(List.of("vril_lantern", "vril_lantern_hanging",
                "hollowbone_lantern", "hollowbone_lantern_hanging", "hollowwood_roots"));
        for (String name : cutout) assertLayer(models, name, "minecraft:cutout");
        assertLayer(models, "crustglass", "minecraft:translucent");
    }

    private static void assertLayer(Path models, String name, String expected) throws Exception {
        var model = JsonParser.parseString(Files.readString(models.resolve(name + ".json"))).getAsJsonObject();
        assertEquals(expected, model.has("render_type") ? model.get("render_type").getAsString() : null, name);
    }
}
