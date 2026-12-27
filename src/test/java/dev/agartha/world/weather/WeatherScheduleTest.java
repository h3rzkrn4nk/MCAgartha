package dev.agartha.world.weather;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.world.weather.RegionalWeather.Kind;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Regional weather and eruptions come round as often as they should, and come and go smoothly. */
class WeatherScheduleTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    @AfterEach void forget() {
        RegionalWeather.clearForced();
    }

    @Test void weatherNamesBiomesOfTheDimension() throws java.io.IOException {
        String dimension = Files.readString(RESOURCES.resolve("data/agartha/dimension/agartha.json"));
        for (Kind kind : Kind.values()) for (String biome : kind.biomes) {
            assertTrue(dimension.contains(":" + biome + "\""), kind + ": " + biome);
        }
    }

    @Test void everyKindKeepsItsShareOfTheTime() {
        for (Kind kind : Kind.values()) {
            int on = 0, all = 0;
            for (long time = 0; time < kind.period * 2000L; time += 500, all++) if (RegionalWeather.scheduled(kind, time) > 0) on++;
            assertEquals(kind.chance * kind.length / kind.period, on / (double) all, 0.03, kind.id());
        }
    }

    @Test void weatherGathersAndClearsWithoutJumps() {
        for (Kind kind : new Kind[] {Kind.ASH_FALL, Kind.FOG_BANK}) {
            float last = RegionalWeather.scheduled(kind, 0);
            for (long time = 1; time < 400_000; time++) {
                float now = RegionalWeather.scheduled(kind, time);
                assertTrue(now >= 0 && now <= 1 && Math.abs(now - last) < 0.01, kind + " at " + time);
                last = now;
            }
        }
    }

    @Test void auroraIsANightLight() {
        for (long time = 0; time < 24_000 * 40; time += 100) {
            long hour = time % 24_000;
            if (hour < 15_000 || hour >= 23_800) assertEquals(0, RegionalWeather.strength(Kind.AURORA, time, time));
        }
        assertEquals(1, RegionalWeather.night(18_000));
    }

    @Test void theCommandOverrulesUntilItsTimeIsUp() {
        RegionalWeather.force(Kind.ASH_FALL, true, 100);
        assertEquals(1, RegionalWeather.strengthIn(Kind.ASH_FALL, "volcano", 99, 0));
        assertEquals(0, RegionalWeather.strengthIn(Kind.ASH_FALL, "tropics", 99, 0));
        assertEquals(RegionalWeather.scheduled(Kind.ASH_FALL, 100), RegionalWeather.strength(Kind.ASH_FALL, 100, 0));
    }

    @Test void volcanoesRumbleBeforeTheyErupt() {
        int rumbling = 0, erupting = 0, samples = 0;
        for (long key = 1; key <= 40; key++) {
            var last = VolcanoEruptions.stage(key * 7919, 0);
            for (long time = 100; time < VolcanoEruptions.PERIOD * 50L; time += 100, samples++) {
                var now = VolcanoEruptions.stage(key * 7919, time);
                if (now == VolcanoEruptions.Stage.ERUPTING) assertNotEquals(VolcanoEruptions.Stage.QUIET, last);
                if (now == VolcanoEruptions.Stage.RUMBLING) rumbling++;
                if (now == VolcanoEruptions.Stage.ERUPTING) erupting++;
                last = now;
            }
        }
        assertEquals(VolcanoEruptions.CHANCE * VolcanoEruptions.RUMBLE / VolcanoEruptions.PERIOD, rumbling / (double) samples, 0.004);
        assertEquals(VolcanoEruptions.CHANCE * VolcanoEruptions.ERUPT / VolcanoEruptions.PERIOD, erupting / (double) samples, 0.003);
    }

    @Test void deeperFallsCarryFurther() {
        assertTrue(VolcanoEruptions.glide(1, 0) > 20);
        assertTrue(VolcanoEruptions.glide(1, 80) > VolcanoEruptions.glide(1, 0));
        assertTrue(VolcanoEruptions.glide(1.4, 40) > VolcanoEruptions.glide(0.9, 40));
    }
}
