package dev.agartha.world;

import static dev.agartha.world.BiomeTestData.select;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DreamingOceanTest {
    @Test void rareClimateCellIsOffshoreAndKeepsItsBiomeAtEveryDepth() {
        for (double d : new double[] {-1, -.7, 0, .5, 1}) {
            assertEquals("dreaming_ocean", select(.3, .6, -.7, 0, d, .55));
            assertEquals("dreaming_ocean", select(.70, .2, -.55, 0, d, .35));
        }
        for (double[] climate : new double[][] {
                {-.01, .6, -.7, 0, .5, .55}, {.73, .6, -.7, 0, .5, .55},
                {.3, .14, -.7, 0, .5, .55}, {.3, .6, -.51, 0, .5, .55},
                {.3, .6, -.7, 0, .5, .31}, {.3, .6, -.7, 0, .5, .77},
                {.3, .6, -.38, 0, .5, .55}, {.3, .6, .2, 0, .5, .55}}) {
            assertNotEquals("dreaming_ocean", select(climate[0], climate[1], climate[2],
                    climate[3], climate[4], climate[5]));
        }
    }

    @Test void dreamSeasRemainRareAmongOceanClimates() {
        var samples = new BiomeTestData.Samples(8741);
        int dreams = 0, previous = 0;
        for (int i = 0; i < 100_000; i++) {
            double t = samples.climate(), h = samples.climate(), c = samples.between(-1, -.4001);
            double e = samples.climate(), w = samples.climate();
            if (select(t, h, c, e, .5, w).equals("dreaming_ocean")) dreams++;
            if (t >= 0 && t <= .65 && h >= .3 && c <= -.58 && w >= .42 && w <= .68) previous++;
        }
        assertTrue(dreams > previous * 2 && dreams < 6500,
                "dream seas in 100,000 uniform ocean climates: " + previous + " → " + dreams);
    }

    @Test void landmarksMeetTheSeabedAndKeepDeepWaterBetweenThem() {
        assertTrue(DreamingOceanFeature.MAX_RADIUS < 8, "footprints stay within their own chunks");
        for (int floor = 14; floor <= 100; floor++) {
            for (var kind : DreamingOceanFeature.Landmark.values()) {
                assertEquals(floor, DreamingOceanFeature.floorHeight(floor, 1, kind));
                for (int r = 0; r <= 100; r++) {
                    int height = DreamingOceanFeature.floorHeight(floor, r / 100.0, kind);
                    assertTrue(height >= DreamingOceanFeature.MIN_FLOOR);
                    if (kind == DreamingOceanFeature.Landmark.SHELF)
                        assertTrue(height <= Math.max(floor, DreamingOceanFeature.UPPER_SHELF_Y));
                    if (kind == DreamingOceanFeature.Landmark.SINKHOLE) assertTrue(height <= floor);
                }
            }
        }
        assertEquals(108, DreamingOceanFeature.floorHeight(40, 0, DreamingOceanFeature.Landmark.ISLET));
        assertEquals(48, DreamingOceanFeature.floorHeight(40, 0, DreamingOceanFeature.Landmark.SHELF));
        assertEquals(30, DreamingOceanFeature.floorHeight(40, 0, DreamingOceanFeature.Landmark.SINKHOLE));
    }

    @Test void biomeFillsWaterBeforeBuildingLandmarksAndGrowingPlants() {
        var biome = BiomeTestData.resolve("worldgen/biome", "agartha:dreaming_ocean");
        var steps = biome.getAsJsonArray("features");
        var fluids = steps.get(8).getAsJsonArray().asList().stream().map(e -> e.getAsString()).toList();
        assertTrue(fluids.indexOf("agartha:shallow_ocean_fill") < fluids.indexOf("agartha:dreaming_ocean_landmarks"));
        assertTrue(fluids.indexOf("agartha:dreaming_ocean_landmarks") < fluids.indexOf("agartha:dreaming_ocean_karst"));
        assertTrue(steps.get(9).getAsJsonArray().asList().stream()
                .anyMatch(e -> e.getAsString().equals("agartha:flora_dreamroot_flower")));
        assertTrue(biome.getAsJsonObject("carvers").entrySet().stream().allMatch(e -> e.getValue().getAsJsonArray().isEmpty()), "karst uses flooded chambers rather than dry vanilla carvers");
        for (String kind : List.of("worldgen/placed_feature", "worldgen/configured_feature")) {
            assertNotNull(BiomeTestData.resolve(kind, "agartha:dreaming_ocean_landmarks"));
            assertNotNull(BiomeTestData.resolve(kind, "agartha:dreaming_ocean_karst"));
        }
        var visuals = dev.agartha.client.biome.AgarthaBiomeVisuals.forBiomeId("agartha:dreaming_ocean");
        assertEquals("dreaming_ocean", visuals.id());
        assertEquals(biome.getAsJsonObject("effects").get("water_color").getAsInt(),
                visuals.water());
    }
}
