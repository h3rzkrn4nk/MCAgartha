package dev.agartha.client.entity;

import dev.agartha.entity.HollowKing.Action;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HollowKingModelTest {
    @Test void risesDrawsAcrossTheBodyAndRecovers() {
        var model = new HollowKingModel();
        var state = new HollowKingRenderer.State();
        var chest = model.root().getChild("chest");
        var sword = chest.getChild("weapon");
        state.action = Action.SIT;
        model.setupAnim(state);
        float seat = model.root().y, bowed = chest.getChild("head").xRot;
        assertTrue(seat > 8, "his hips are down on the seat");
        assertTrue(model.root().getChild("leg0").z < -8, "his knees are bent");
        assertEquals(Math.PI, sword.xRot, .001, "his sword stands on its point");
        assertTrue(sword.x < -10, "and clear of his body");
        assertTrue(Math.abs(bowed) < .4F, "his face shows");
        state.action = Action.RISE;
        model.setupAnim(state);
        assertEquals(seat, model.root().y, .001F, "he gets up from the pose he sat in");
        assertEquals(bowed, chest.getChild("head").xRot, .001F);
        state.action = Action.CLEAVE;
        state.elapsed = 25;
        model.setupAnim(state);
        assertEquals(0F, model.root().y, .001F);
        assertEquals(0F, model.root().getChild("leg0").z, .001F);
        assertFalse(model.root().getChild("thigh0").visible);
        assertTrue(sword.yRot > .8F);
        state.action = Action.SWEEP;
        state.elapsed = 5;
        model.setupAnim(state);
        assertTrue(sword.yRot < 0);
        state.elapsed = 12;
        model.setupAnim(state);
        assertEquals(0F, sword.yRot, .001F);
        assertEquals(0F, chest.getChild("head").xRot, .001F);
    }

    /** The way the blade's edge points, in the model's space, for a finished pose. */
    private static org.joml.Vector3f edge(Action action, float elapsed) {
        var model = new HollowKingModel();
        var state = new HollowKingRenderer.State();
        state.action = action;
        state.elapsed = elapsed;
        model.setupAnim(state);
        var weapon = model.root().getChild("chest").getChild("weapon");
        return new org.joml.Vector3f(1,0,0).rotateY(weapon.getChild("sword").yRot)
                .rotateX(weapon.xRot).rotateY(weapon.yRot).rotateZ(weapon.zRot);
    }

    @Test void cutsWithTheEdgeNotTheFlat() {
        // Held up, the edge faces the enemy.
        assertTrue(Math.abs(edge(Action.WATCH, 0).z) > .8F);
        assertTrue(Math.abs(edge(Action.BOLT, 25).z) > .8F);
        // The chop runs forward and down, the cleave sideways and forward: the edge lies in that plane throughout.
        for (float t = 0; t <= 6; t++) {
            var chop = edge(Action.STRIKE, t);
            assertTrue(Math.hypot(chop.y, chop.z) > .9, "chop at " + t);
            var cleave = edge(Action.SWEEP, t);
            assertTrue(Math.hypot(cleave.x, cleave.z) > .85, "cleave at " + t);
        }
        assertTrue(Math.abs(edge(Action.SIT, 0).x) > .99F, "planted, it shows its flat");
    }
}
