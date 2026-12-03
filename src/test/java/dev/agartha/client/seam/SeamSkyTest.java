package dev.agartha.client.seam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.agartha.client.sky.AgarthaDayCycle;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.util.ARGB;
import net.minecraft.util.KeyframeTrackSampler;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.timeline.AttributeTrack;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

/** The seam's day and night follow the real timelines: vanilla's overworld day and
 *  Agartha's dusk timeline, decoded from their JSON and sampled with vanilla's own code. */
class SeamSkyTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources"));

    private static JsonElement track(JsonElement timeline, String attribute) {
        return timeline.getAsJsonObject().getAsJsonObject("tracks").get(attribute);
    }

    private static <V> KeyframeTrackSampler<?> sampler(JsonElement timeline, String name, EnvironmentAttribute<V> attribute) {
        AttributeTrack<V, ?> track = AttributeTrack.createCodec(attribute)
                .parse(JsonOps.INSTANCE, track(timeline, name)).getOrThrow();
        assertEquals(24_000, timeline.getAsJsonObject().get("period_ticks").getAsInt(), name + " period");
        return bake(track, attribute);
    }

    private static <V, A> KeyframeTrackSampler<A> bake(AttributeTrack<V, A> track, EnvironmentAttribute<V> attribute) {
        return track.argumentTrack().bakeSampler(Optional.of(24_000), track.modifier().argumentKeyframeLerp(attribute));
    }

    private static JsonElement overworldDay() throws IOException {
        try (var in = EnvironmentAttributes.class.getResourceAsStream("/data/minecraft/timeline/day.json")) {
            assertTrue(in != null, "vanilla day timeline on the classpath");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static JsonElement agarthaDusk() throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve("data/agartha/timeline/day_dusk.json")));
    }

    @Test void overworldNightFollowsVanillaSkyColour() throws IOException {
        KeyframeTrackSampler<?> sampler = sampler(overworldDay(), "minecraft:visual/sky_color", EnvironmentAttributes.SKY_COLOR);
        for (int tick = 0; tick < 24_000; tick++) {
            float expected = 1.0F - ARGB.red((Integer) sampler.sample(tick)) / 255.0F;
            assertEquals(expected, SeamSky.overworldNight(tick), 1.0e-6F, "tick " + tick);
        }
    }

    @Test void agarthaLightFollowsTheDuskTimeline() throws IOException {
        KeyframeTrackSampler<?> sampler = sampler(agarthaDusk(), "minecraft:gameplay/sky_light_level", EnvironmentAttributes.SKY_LIGHT_LEVEL);
        for (int tick = 0; tick < 24_000; tick++) {
            float skyLight = 15.0F * (Float) sampler.sample(tick);
            int darken = (int) (15.0F - skyLight);
            float expected = Math.max(0.30F, 1.0F - Math.clamp(darken / 11.0F, 0.0F, 1.0F));
            assertEquals(expected, SeamSky.agarthaLight(tick), 1.0e-6F, "tick " + tick);
        }
    }

    @Test void endpoints() {
        Vector4f v = new Vector4f();
        SeamSky.agartha(6_000, v);
        assertEquals(new Vector4f(1, 1, 1, 0), v, "Agartha midday");
        SeamSky.agartha(20_000, v);
        assertEquals(0.34F, v.x, 1e-5F);
        assertEquals(0.28F, v.y, 1e-5F);
        assertEquals(0.22F, v.z, 1e-5F);
        assertEquals(1.0F, v.w, 1e-5F, "Agartha deep night is the starry panorama");
        SeamSky.overworld(6_000, v);
        assertEquals(new Vector4f(1, 1, 1, 0), v, "overworld noon");
        SeamSky.overworld(18_000, v);
        assertEquals(new Vector4f(1, 1, 1, 1), v, "overworld midnight");
        // The clock keeps counting past one day.
        assertEquals(SeamSky.agartha(20_000, new Vector4f()), SeamSky.agartha(20_000 + 24_000L * 7, new Vector4f()));
        assertEquals(SeamSky.overworldNight(13_000), SeamSky.overworldNight(13_000 + 24_000L * 3));
    }

    /** No pops: sunset and sunrise blend over many ticks, a tick at a time. The overworld
     *  sky colour is an 8-bit colour, so it moves in steps of at most 1/255. */
    @Test void changesSmoothly() {
        Vector4f a = new Vector4f(), b = new Vector4f();
        for (int tick = 0; tick < 24_000; tick++) {
            assertTrue(Math.abs(SeamSky.overworldNight(tick + 1) - SeamSky.overworldNight(tick)) <= 1.0F / 255.0F + 1e-6F, "overworld at " + tick);
            SeamSky.agartha(tick, a);
            SeamSky.agartha(tick + 1, b);
            assertTrue(Math.abs(a.w - b.w) < 0.005F, "Agartha stars at " + tick);
        }
    }

    @Test void agarthaTintMatchesTheSkyRenderer() {
        Vector4f v = new Vector4f();
        for (int tick = 0; tick < 24_000; tick += 37) {
            float warmth = AgarthaDayCycle.nightProgress(tick);
            float light = SeamSky.agarthaLight(tick);
            SeamSky.agartha(tick, v);
            assertEquals(light + 0.04F * warmth, v.x, 1e-6F);
            assertEquals(light - 0.08F * warmth, v.z, 1e-6F);
            assertEquals(AgarthaDayCycle.smoothstep(warmth), v.w, 1e-6F);
            // Like the sky renderer, the red tint may pass 1 a little as dawn lights the warm night.
            assertTrue(v.x <= 1.04F + 1e-6F && v.z >= 0.0F);
        }
    }
}
