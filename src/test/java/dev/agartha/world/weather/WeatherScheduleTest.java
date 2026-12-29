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
        assertEquals(VolcanoEruptions.CHANCE * 3 * VolcanoEruptions.BLAST / VolcanoEruptions.PERIOD, erupting / (double) samples, 0.003);
    }

    @Test void ashGathersBeforeAnEruptionAndIsGoneAfterIt() {
        assertEquals(0, VolcanoEruptions.fog(-1));
        assertEquals(0, VolcanoEruptions.fog(0));
        assertEquals(1, VolcanoEruptions.fog(VolcanoEruptions.RUMBLE - 1));
        assertEquals(0, VolcanoEruptions.fog(VolcanoEruptions.RUMBLE + VolcanoEruptions.FOG_CLEARS));
        for (long into = 1; into < VolcanoEruptions.PERIOD; into++) {
            assertTrue(Math.abs(VolcanoEruptions.fog(into) - VolcanoEruptions.fog(into - 1)) < 0.01, "at " + into);
            if (VolcanoEruptions.fog(into) > 0) assertTrue(into < VolcanoEruptions.RUMBLE + VolcanoEruptions.FOG_CLEARS);
        }
    }

    @Test void anEruptionHasOneToFiveBlasts() {
        int[] seen = new int[VolcanoEruptions.MOST_BLASTS + 1];
        for (long key = 1; key <= 40; key++) for (long turn = 0; turn < 250; turn++) seen[VolcanoEruptions.blasts(key * 7919, turn * VolcanoEruptions.PERIOD + key)]++;
        assertEquals(0, seen[0]);
        for (int blasts = 1; blasts < seen.length; blasts++) assertEquals(2000, seen[blasts], 250, blasts + " blasts");
        for (int blasts = 1; blasts <= VolcanoEruptions.MOST_BLASTS; blasts++) {
            int bursts = 0;
            for (long into = VolcanoEruptions.RUMBLE - 5; into < VolcanoEruptions.RUMBLE + 1000; into++) {
                float fury = VolcanoEruptions.fury(into, blasts);
                assertEquals(VolcanoEruptions.stage(into, blasts) == VolcanoEruptions.Stage.ERUPTING, fury > 0, "at " + into);
                if (fury == 1 && VolcanoEruptions.fury(into - 1, blasts) < 0.5F) bursts++;
            }
            assertEquals(blasts, bursts);
        }
    }

    @Test void deeperFallsCarryFurther() {
        // Every rock clears a rim eight blocks above the lava, near or far.
        for (double far = 20; far < 130; far += 10) for (double up = 1.2; up < 2.4; up += 0.2) {
            double drop = far * 0.9, thrown = VolcanoEruptions.clearing(up, far, drop, 13, 10), pace = far / VolcanoEruptions.glide(thrown, drop);
            double y = 0, along = 0;
            while (along < 13) { thrown -= 0.04; y += thrown; along += pace; thrown *= 0.98; pace *= 0.98; }
            assertTrue(y >= 10, "thrown " + far + " blocks at " + up + ": " + y);
        }
        assertTrue(VolcanoEruptions.glide(1, 0) > 20);
        assertTrue(VolcanoEruptions.glide(1, 80) > VolcanoEruptions.glide(1, 0));
        assertTrue(VolcanoEruptions.glide(1.4, 40) > VolcanoEruptions.glide(0.9, 40));
    }
}
