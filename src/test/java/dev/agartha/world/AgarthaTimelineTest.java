package dev.agartha.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** AgarthaTimeline rebuilds the day_dusk timeline (26.1 data, kept as the source of truth) in
 *  code, since 1.21.1 has no timelines. These checks hold its keyframes to the JSON. */
class AgarthaTimelineTest {
    @Test void nightDarknessHasSmoothSharedDuskAndDawn() {
        assertEquals(0F, AgarthaTimeline.nightDarkness(10000));
        assertEquals(.5F, AgarthaTimeline.nightDarkness(14000));
        assertEquals(1F, AgarthaTimeline.nightDarkness(18000));
        assertEquals(1F, AgarthaTimeline.nightDarkness(21000));
        assertEquals(.5F, AgarthaTimeline.nightDarkness(22500));
        assertEquals(0F, AgarthaTimeline.nightDarkness(24000));
        assertEquals(AgarthaTimeline.nightDarkness(14000), AgarthaTimeline.nightDarkness(38000));
        assertTrue(AgarthaTimeline.nightDarkness(10001) < .000001F);
        assertTrue(AgarthaTimeline.nightDarkness(23999) < .000001F);
    }
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources"));

    private static JsonObject track(String name) throws IOException {
        JsonObject timeline = JsonParser.parseString(Files.readString(RESOURCES.resolve("data/agartha/timeline/day_dusk.json")))
                .getAsJsonObject();
        assertEquals(AgarthaTimeline.PERIOD_TICKS, timeline.get("period_ticks").getAsInt());
        JsonObject track = timeline.getAsJsonObject("tracks").getAsJsonObject(name);
        JsonArray ease = track.getAsJsonObject("ease").getAsJsonArray("cubic_bezier");
        assertEquals("[0.42,0,0.58,1]", ease.toString(), name + " eases like AgarthaTimeline.ease");
        return track;
    }

    private static int[] ticks(JsonObject track) {
        JsonArray keyframes = track.getAsJsonArray("keyframes");
        int[] out = new int[keyframes.size()];
        for (int i = 0; i < out.length; i++) out[i] = keyframes.get(i).getAsJsonObject().get("ticks").getAsInt();
        return out;
    }

    private static float[] values(JsonObject track, int channel) {
        JsonArray keyframes = track.getAsJsonArray("keyframes");
        float[] out = new float[keyframes.size()];
        for (int i = 0; i < out.length; i++) {
            JsonElement value = keyframes.get(i).getAsJsonObject().get("value");
            if (channel < 0) out[i] = value.getAsFloat();
            else out[i] = ((Integer.parseInt(value.getAsString().substring(1), 16) >> (16 - 8 * channel)) & 0xFF) / 255.0F;
        }
        return out;
    }

    private interface Scalar { float at(long ticks); }
    private interface Colour { float[] at(long ticks); }

    private static void assertScalar(String name, Scalar code, float scale) throws IOException {
        JsonObject track = track(name);
        int[] ticks = ticks(track);
        float[] values = values(track, -1);
        for (int tick = 0; tick < AgarthaTimeline.PERIOD_TICKS; tick += 7) {
            assertEquals(AgarthaTimeline.sample(tick, ticks, values) * scale, code.at(tick), 1.0e-5F, name + " at " + tick);
        }
    }

    private static void assertColour(String name, Colour code) throws IOException {
        JsonObject track = track(name);
        int[] ticks = ticks(track);
        for (int channel = 0; channel < 3; channel++) {
            float[] values = values(track, channel);
            for (int tick = 0; tick < AgarthaTimeline.PERIOD_TICKS; tick += 7) {
                assertEquals(AgarthaTimeline.sample(tick, ticks, values), code.at(tick)[channel], 1.0e-5F,
                        name + " channel " + channel + " at " + tick);
            }
        }
    }

    @Test void tracksMatchTheTimelineFile() throws IOException {
        assertScalar("minecraft:gameplay/sky_light_level", AgarthaTimeline::skyLightLevel, 1.0F);
        assertScalar("minecraft:visual/sky_light_factor", AgarthaTimeline::skyLightFactor, 1.0F);
        assertScalar("minecraft:visual/star_brightness", AgarthaTimeline::starBrightness, 1.0F);
        assertScalar("minecraft:visual/star_angle", AgarthaTimeline::starAngle, (float) (Math.PI / 180.0));
        assertColour("minecraft:visual/sky_light_color", AgarthaTimeline::skyLightColor);
        assertColour("minecraft:visual/fog_color", AgarthaTimeline::fogColor);
    }

    @Test void easingIsTheTimelinesBezier() {
        assertEquals(0.0F, AgarthaTimeline.ease(0.0F), 1.0e-4F);
        assertEquals(0.5F, AgarthaTimeline.ease(0.5F), 1.0e-4F);
        assertEquals(1.0F, AgarthaTimeline.ease(1.0F), 1.0e-4F);
        for (float x = 0.0F; x < 1.0F; x += 0.01F) assertTrue(AgarthaTimeline.ease(x + 0.01F) >= AgarthaTimeline.ease(x));
    }

    /** Full sky light by day, none at deep night; rain and thunder dim it as in vanilla. */
    @Test void skyDarkenSpansTheDay() {
        assertEquals(0, AgarthaTimeline.skyDarken(6_000, 0.0F, 0.0F));
        assertEquals(15, AgarthaTimeline.skyDarken(19_000, 0.0F, 0.0F), "deep night");
        assertEquals(4, AgarthaTimeline.skyDarken(6_000, 1.0F, 0.0F));
        assertEquals(AgarthaTimeline.skyDarken(20_000, 0.0F, 0.0F), AgarthaTimeline.skyDarken(20_000 + 24_000L * 5, 0.0F, 0.0F));
    }
}
