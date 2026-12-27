package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.boss.BossPose;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArenaModelTest {
    @Test void detailsDoNotShareFacesWithTheirBase() {
        for (boolean gale : new boolean[]{true, false}) {
            record Box(String path, String joint, AABB bounds) {}
            List<Box> boxes = new ArrayList<>();
            new ArenaModel(gale).root().visit(new PoseStack(), (pose, path, index, cube) -> {
                // Sibling boxes share a joint and its animation. Read the actual deformed vertices.
                var points = new AABB.Builder();
                for (var face : cube.polygons) {
                    for (var v : face.vertices()) points.include(new Vector3f(v.x(), v.y(), v.z()));
                }
                var bounds = points.build();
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
        var model = new ArenaModel(true);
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
        var model = new ArenaModel(false);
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
