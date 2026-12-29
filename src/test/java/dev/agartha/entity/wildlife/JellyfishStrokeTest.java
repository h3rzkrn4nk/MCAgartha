package dev.agartha.entity.wildlife;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The jellyfish's clip and its movement have to agree on when it pushes. */
class JellyfishStrokeTest {
    @Test void pushesWhileTheBellClosesAndGlidesAfter() throws Exception {
        double sum = 0;
        for (int tick = 0; tick < SeaWildlife.STROKE_TICKS; tick++) sum += SeaWildlife.push((double) tick / SeaWildlife.STROKE_TICKS);
        assertEquals(1, sum / SeaWildlife.STROKE_TICKS, 0.02);

        var path = Path.of(System.getProperty("agartha.resources", "src/main/resources"),
                "assets/agartha/geckolib/animations/entity/wildlife/glow_jellyfish.json");
        var clip = JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonObject("animations").getAsJsonObject("move.swim");
        double length = clip.get("animation_length").getAsDouble();
        assertEquals(SeaWildlife.STROKE_TICKS / 20.0, length);
        double before = Double.NaN;
        for (var frame : clip.getAsJsonObject("bones").getAsJsonObject("skirt").getAsJsonObject("scale").entrySet()) {
            double width = frame.getValue().getAsJsonArray().get(0).getAsDouble(), at = Double.parseDouble(frame.getKey()) / length;
            if (width < before) assertTrue(SeaWildlife.push(at - 0.5 / 22) > 0, "closes without a push at " + at);
            before = width;
        }
    }
}
