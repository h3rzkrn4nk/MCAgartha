package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.boss.BossPose;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArenaModelTest {
    /** Collects how far a box reaches, in the model's own units (a cube is drawn at a sixteenth). */
    private static final class Points implements VertexConsumer {
        final float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            float[] at = {x * 16, y * 16, z * 16};
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], at[i]);
                max[i] = Math.max(max[i], at[i]);
            }
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    @Test void detailsDoNotShareFacesWithTheirBase() {
        for (boolean gale : new boolean[]{true, false}) {
            record Box(String path, String joint, AABB bounds) {}
            List<Box> boxes = new ArrayList<>();
            new ArenaModel(gale).root().visit(new PoseStack(), (pose, path, index, cube) -> {
                // Sibling boxes share a joint and its animation. Read the actual deformed vertices.
                var points = new Points();
                cube.compile(new PoseStack().last(), points, 0, 0, -1);
                var bounds = new AABB(points.min[0], points.min[1], points.min[2], points.max[0], points.max[1], points.max[2]);
                String joint = path.substring(0, path.lastIndexOf('/'));
                for (var other : boxes) {
                    if (!joint.equals(other.joint()) || !bounds.intersects(other.bounds())) continue;
                    for (var axis : Axis.values()) {
                        String pair = path + " and " + other.path() + " on " + axis;
                        assertNotEquals(bounds.min(axis), other.bounds().min(axis), 0.03, pair);
                        assertNotEquals(bounds.max(axis), other.bounds().max(axis), 0.03, pair);
                    }
                }
                boxes.add(new Box(path, joint, bounds));
            });
        }
    }

    @Test void galeSweepsBothWingsBackAndResumesFlight() {
        var model = new ArenaModel<>(true);
        var state = new ArenaRenderers.GaleState();
        var body = model.root().getChild("body");
        var wing = body.getChild("wing1");
        state.poseId = BossPose.IDLE;
        model.setupAnim(state);
        float resting = wing.yRot;
        state.poseId = BossPose.DIVE;
        model.setupAnim(state);
        assertTrue(wing.yRot < resting);
        assertEquals(-wing.yRot, body.getChild("wing-1").yRot);
        state.poseId = BossPose.IDLE;
        state.ageInTicks = 5;
        model.setupAnim(state);
        assertEquals(resting, wing.yRot);
        assertTrue(wing.zRot > 0);
    }

    @Test void wardenDropsCrownOnStunAndResetsAfterward() {
        var model = new ArenaModel<>(false);
        var state = new ArenaRenderers.WardenState();
        var halo = model.root().getChild("body").getChild("halo");
        var ray = halo.getChild("ray0");
        state.poseId = BossPose.CHARGE;
        model.setupAnim(state);
        float raised = halo.y;
        assertTrue(ray.yScale > 1);
        state.poseId = BossPose.DOWN;
        model.setupAnim(state);
        assertTrue(halo.y > raised);
        assertTrue(ray.yScale < 1);
        state.poseId = BossPose.IDLE;
        model.setupAnim(state);
        assertEquals(raised, halo.y);
        assertEquals(1F, ray.yScale);
    }
}
