package dev.agartha.client.hollow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HollowCurveTest {
    @ParameterizedTest @ValueSource(ints = {4, 8, 12, 16, 32, 64})
    void landEndsAtTheSameHeightInViewAtEveryRenderDistance(int chunks) {
        float reach = chunks * 16.0F, curvature = HollowCurve.curvature(reach, 1.0F);
        double rim = Math.toDegrees(Math.atan2(HollowCurve.lift(curvature, reach), reach));
        assertEquals(HollowCurve.RIM_DEGREES, rim, 0.01);
    }

    @Test void nothingWithinReachMovesAndZeroStrengthIsFlat() {
        float curvature = HollowCurve.curvature(192.0F, 1.0F);
        assertEquals(0.0F, HollowCurve.lift(curvature, 6.0));
        assertEquals(0.0F, HollowCurve.lift(curvature, HollowCurve.FLAT_RADIUS));
        assertTrue(HollowCurve.lift(curvature, 64.0) > 0.0F);
        assertEquals(0.0F, HollowCurve.curvature(192.0F, 0.0F));
        assertEquals(0.0F, HollowCurve.curvature(32.0F, 1.0F), "too short a view to bend");
    }

    /** The lift only grows with distance, so the nearest and farthest points of a box bound it. */
    @Test void liftGrowsWithDistance() {
        float curvature = HollowCurve.curvature(256.0F, 2.0F), last = 0.0F;
        for (int d = 0; d <= 512; d++) {
            float lift = HollowCurve.lift(curvature, d);
            assertTrue(lift >= last);
            last = lift;
        }
    }

    @Test void boxBoundsUseTheNearestAndFarthestCorner() {
        Random random = new Random(7);
        float curvature = HollowCurve.curvature(192.0F, 1.0F);
        for (int i = 0; i < 2000; i++) {
            float x = random.nextFloat(-300, 300), z = random.nextFloat(-300, 300), w = random.nextFloat(0, 64), d = random.nextFloat(0, 64);
            float low = HollowCurve.lowestLift(curvature, x, z, x + w, z + d), high = HollowCurve.highestLift(curvature, x, z, x + w, z + d);
            for (int k = 0; k < 8; k++) {
                float lift = HollowCurve.lift(curvature, Math.hypot(x + random.nextFloat() * w, z + random.nextFloat() * d));
                assertTrue(low <= lift && lift <= high);
            }
        }
    }

    private static String vanilla(String name) throws IOException {
        try (var in = Thread.currentThread().getContextClassLoader().getResourceAsStream("assets/minecraft/shaders/core/" + name + ".vsh")) {
            assertTrue(in != null, name);
            return new String(in.readAllBytes());
        }
    }

    /** Every vanilla shader for things in the world still has the expression the patch looks for. */
    @ParameterizedTest @ValueSource(strings = {"rendertype_solid", "rendertype_cutout", "rendertype_cutout_mipped",
            "rendertype_translucent", "rendertype_tripwire", "rendertype_entity_solid", "rendertype_entity_cutout_no_cull",
            "rendertype_entity_translucent", "rendertype_item_entity_translucent_cull", "particle", "rendertype_beacon_beam",
            "rendertype_crumbling", "rendertype_entity_shadow", "rendertype_leash", "rendertype_lightning", "rendertype_lines",
            "rendertype_outline", "rendertype_text", "rendertype_text_see_through", "rendertype_water_mask"})
    void bendsVanillaWorldShaders(String name) throws IOException {
        String source = vanilla(name), bent = HollowCurveShaders.vanilla("minecraft", "shaders/core/" + name, source);
        assertTrue(bent.contains("vec4(agartha_bend_world("), name);
        assertFalse(bent.matches("(?s).*ModelViewMat \\* vec4\\((?!agartha).*"), "every world position is bent");
        assertTrue(bent.indexOf("vec3 agartha_bend_world(") < bent.indexOf("void main("), "declared before use");
        // Fog is measured to where things are, not to where they are drawn.
        if (source.contains("fog_distance(")) assertFalse(bent.contains("fog_distance(agartha"));
    }

    @ParameterizedTest @ValueSource(strings = {"position", "position_color", "position_tex", "position_tex_color", "rendertype_gui"})
    void leavesSkyAndScreenShadersAlone(String name) throws IOException {
        String source = vanilla(name);
        assertEquals(source, HollowCurveShaders.vanilla("minecraft", "shaders/core/" + name, source));
    }

    @Test void bendsBothEndsOfALine() throws IOException {
        String bent = HollowCurveShaders.vanilla("minecraft", "shaders/core/rendertype_lines", vanilla("rendertype_lines"));
        assertTrue(bent.contains("agartha_bend_world(Position)") && bent.contains("agartha_bend_world(Position + Normal)"));
    }

    @Test void bendsSodiumTerrain() {
        String source = "#version 330 core\n#import <sodium:include/fog.glsl>\nvoid main() {\n vec3 position = _vert_position + translation;\n"
                + " v_FragDistance = getFragDistance(position);\n gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);\n}";
        String bent = HollowCurveShaders.sodium(source);
        assertTrue(bent.contains("vec4(agartha_bend(position), 1.0)") && bent.contains("getFragDistance(position)"));
        assertEquals("void main() {}", HollowCurveShaders.sodium("void main() {}"));
    }

    @Test void bendsPackShadersBeforeTheirOwnCode() {
        String source = "#version 330 core\n#extension GL_ARB_shading_language_packing : enable\nin vec3 iris_Position;\n"
                + "vec4 ftransform() { return m * vec4(iris_Position + iris_vertex_offset, 1.0); }\n"
                + "vec4 getVertexPosition() { return vec4(_vert_position + u_RegionOffset + _get_draw_translation(_draw_id), 1.0); }\nvoid main() {}";
        String bent = HollowCurveShaders.iris(source);
        assertTrue(bent.contains("vec4(agartha_bend(iris_Position + iris_vertex_offset), 1.0)"));
        assertTrue(bent.contains("vec4(agartha_bend(_vert_position + u_RegionOffset + _get_draw_translation(_draw_id)), 1.0)"));
        assertTrue(bent.startsWith("#version 330 core\n#extension GL_ARB_shading_language_packing : enable\nlayout(std140)"));
        assertEquals("void main() {}", HollowCurveShaders.iris("void main() {}"));
    }

    @Test void rimSinksBelowTheHorizonAsTheCameraClimbs() {
        float reach = 192.0F, rise = HollowCurve.lift(HollowCurve.curvature(reach, 1.0F), reach) / reach;
        assertEquals(HollowCurve.RIM_DEGREES, Math.toDegrees(HollowCurve.rim(rise, 0, reach)), 0.01);
        float last = Float.MAX_VALUE;
        for (int height = 0; height <= 200; height += 10) {
            float rim = HollowCurve.rim(rise, height, reach);
            assertTrue(rim < last, "rim sinks at height " + height);
            last = rim;
        }
        assertTrue(Math.toDegrees(last) < -35);
    }
}
