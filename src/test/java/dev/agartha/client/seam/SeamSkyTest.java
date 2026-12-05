package dev.agartha.client.seam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.client.sky.AgarthaDayCycle;
import dev.agartha.world.AgarthaTimeline;
import java.util.OptionalLong;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

/** The seam's day and night follow the two skies: vanilla 1.21.1's overworld sky
 *  brightness and Agartha's dusk timeline (AgarthaTimelineTest checks that against the JSON). */
class SeamSkyTest {
    @Test void overworldNightFollowsVanillaSkyColour() {
        // The overworld dimension type: no fixed time.
        DimensionType overworld = new DimensionType(OptionalLong.empty(), true, false, false, true, 1.0, true, false,
                -64, 384, 384, BlockTags.INFINIBURN_OVERWORLD, BuiltinDimensionTypes.OVERWORLD_EFFECTS, 0.0F,
                new DimensionType.MonsterSettings(false, true, UniformInt.of(0, 7), 0));
        for (int tick = 0; tick < 24_000; tick++) {
            float angle = overworld.timeOfDay(tick);
            float expected = 1.0F - Mth.clamp(Mth.cos(angle * (float) (Math.PI * 2)) * 2.0F + 0.5F, 0.0F, 1.0F);
            assertEquals(expected, SeamSky.overworldNight(tick), 1.0e-6F, "tick " + tick);
        }
    }

    @Test void agarthaLightFollowsTheDuskTimeline() {
        for (int tick = 0; tick < 24_000; tick++) {
            float skyLight = 15.0F * AgarthaTimeline.skyLightLevel(tick);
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

    /** No pops: sunset and sunrise blend over many ticks, a tick at a time. */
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
