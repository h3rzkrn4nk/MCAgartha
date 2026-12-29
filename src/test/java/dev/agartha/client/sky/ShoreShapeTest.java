package dev.agartha.client.sky;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ShoreShapeTest {
    private static final java.nio.file.Path RESOURCES = java.nio.file.Path.of(System.getProperty("agartha.resources"));

    /** From the ground or high in the air, with or without the curve: the land never folds over itself. */
    @ParameterizedTest @CsvSource({"2, 0", "2, 0.12", "2, 0.25", "30, 0.12", "110, 0", "160, 0.12", "300, 0.12", "900, 0.25"})
    void shoreRisesWithoutFolding(double height, double rise) {
        double drawn = -Math.PI, painted = -Math.PI;
        for (double along = 48; along <= ShoreShape.LENGTH; along += 5) {
            double nextDrawn = ShoreShape.drawn(along, height, rise), nextPainted = ShoreShape.painted(along);
            assertTrue(nextDrawn > drawn - 1.0E-9, "folds at " + along);
            assertTrue(nextPainted > painted - 1.0E-9, "painting folds at " + along);
            drawn = nextDrawn;
            painted = nextPainted;
        }
        assertEquals(Math.PI / 2, ShoreShape.drawn(ShoreShape.LENGTH, height, rise), 1.0E-6);
    }

    /** Within a degree: the hollow's own bend has lifted the land a little by there. Never below, which would show a gap. */
    @Test void shoreMeetsTheRimOfTheLoadedLand() {
        for (double height : new double[]{2, 70, 200}) {
            double above = Math.toDegrees(ShoreShape.drawn(192, height, 0.12) - Math.atan(0.12 - height / 192.0));
            assertTrue(above >= 0 && above < 1.0, "off the rim by " + above);
        }
    }

    /** A tall egg: the land bends up from the rim, without a kink, and closes far overhead. */
    @Test void landCurvesUpAndClosesFarOverhead() {
        double strip = ShoreShape.drawn(2000, 2, 0.12) - ShoreShape.drawn(192, 2, 0.12);
        assertTrue(Math.toDegrees(strip) > 4.0 && Math.toDegrees(strip) < 9.0, "climbs " + Math.toDegrees(strip));
        double tilt = 0;
        for (double along = 100; along <= ShoreShape.LENGTH; along += 100) {
            double next = ShoreShape.bend(along);
            assertTrue(next > tilt && next - tilt < 0.02, "kink at " + along);
            tilt = next;
        }
        assertEquals(Math.PI, tilt, 0.02);
        assertEquals(0, ShoreShape.across(ShoreShape.LENGTH), 1.0);
        assertTrue(ShoreShape.up(ShoreShape.LENGTH) > 2.3 * ShoreShape.RADIUS);
    }

    @Test void meshRowsRunFromOverheadToTheNearestLand() {
        int rows = 72;
        assertEquals(ShoreShape.LENGTH, ShoreShape.row(0, rows), 1.0E-6);
        assertEquals(ShoreShape.NEAREST, ShoreShape.row(rows, rows), 1.0E-6);
        for (int row = 1; row <= rows; row++) assertTrue(ShoreShape.row(row, rows) < ShoreShape.row(row - 1, rows));
    }

    /** Fog takes these colours where the loaded land ends, so they have to be the painted land's. */
    @ParameterizedTest @CsvSource({"far_shore," + AgarthaSkyboxRenderer.NEAR_LAND,
            "far_shore_bleached," + AgarthaSkyboxRenderer.NEAR_LAND_BLEACHED,
            "far_shore_starry," + AgarthaSkyboxRenderer.NEAR_LAND_STARRY})
    void fogColoursMatchThePaintedLand(String name, int color) throws java.io.IOException {
        var image = javax.imageio.ImageIO.read(RESOURCES.resolve("assets/agartha/textures/environment/" + name + ".png").toFile());
        long red = 0, green = 0, blue = 0, count = 0;
        for (int along = 190; along < 420; along += 10) {
            int y = (int) ((0.5 - ShoreShape.painted(along) / Math.PI) * image.getHeight());
            for (int x = 0; x < image.getWidth(); x += 16) {
                int pixel = image.getRGB(x, y);
                red += pixel >> 16 & 255;
                green += pixel >> 8 & 255;
                blue += pixel & 255;
                count++;
            }
        }
        assertEquals(color >> 16 & 255, red / (double) count, 8);
        assertEquals(color >> 8 & 255, green / (double) count, 8);
        assertEquals(color & 255, blue / (double) count, 8);
    }
}
