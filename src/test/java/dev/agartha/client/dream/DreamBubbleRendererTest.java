package dev.agartha.client.dream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.boss.DreamArena;
import org.junit.jupiter.api.Test;

class DreamBubbleRendererTest {
    @Test void shellIsAClosedUnitSphereGrid() {
        float[][] points = DreamBubbleRenderer.unitSphere();
        assertEquals((DreamBubbleRenderer.LATITUDES + 1) * (DreamBubbleRenderer.LONGITUDES + 1), points.length);
        for (float[] p : points) assertEquals(1, Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]), 1e-5);
        // Top and bottom rows meet at the poles.
        assertEquals(1, points[0][1], 1e-6);
        assertEquals(-1, points[points.length - 1][1], 1e-6);
    }

    @Test void shellSitsOnTheVisibleAirEdge() {
        // Along an axis the outermost air block of a pocket ends half a block inside its radius.
        for (int r = DreamArena.WATER_POCKET_MIN_RADIUS; r <= DreamArena.WATER_POCKET_MAX_RADIUS; r++) {
            assertTrue(DreamArena.waterPocketInterior(r - 1, 0, 0, r));
            double edge = r - .5, shell = r - DreamBubbleRenderer.SHELL_INSET;
            assertTrue(Math.abs(shell - edge) < .1, "radius " + r);
        }
    }
}
