package dev.agartha.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.agartha.climbing.RopeClip;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** The rope of a climber clipped in with the Climbing Clip, drawn as leads: between the anchors it is
 *  clipped through (where no roped line already runs), and from the piton holding them now to the harness. Drawn here
 *  rather than with the player, so a climber sees their own rope in first person too. */
public final class RopeLineRenderer {
    private static final double DRAW_DISTANCE = 64;

    private RopeLineRenderer() {}

    public static void submit(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || RopeClip.CLIENT_ROPES.isEmpty()) return;
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack poses = event.getPoseStack();
        for (Map.Entry<Integer, List<BlockPos>> rope : RopeClip.CLIENT_ROPES.entrySet()) {
            if (!(level.getEntity(rope.getKey()) instanceof Player climber) || rope.getValue().isEmpty()) continue;
            Vec3 harness = climber.getPosition(partial).add(0, RopeClip.HARNESS, 0);
            if (harness.distanceToSqr(camera) > DRAW_DISTANCE * DRAW_DISTANCE) continue;
            List<BlockPos> anchors = rope.getValue();
            for (int i = 0; i + 1 < anchors.size(); i++) {
                // Not where a roped line already runs between them.
                if (!roped(level, anchors.get(i), anchors.get(i + 1))) {
                    lead(event, poses, level, camera, Vec3.atCenterOf(anchors.get(i)), Vec3.atCenterOf(anchors.get(i + 1)), false);
                }
            }
            // To the piton the climber is clipped into now.
            BlockPos active = climber == minecraft.player ? RopeClip.activeAnchor(climber)
                    : RopeClip.CLIENT_ACTIVE.get(rope.getKey());
            if (active == null) active = anchors.getLast();
            Vec3 from = Vec3.atCenterOf(active);
            // Hanging under it the rope is taut; otherwise it sags a little.
            boolean taut = !climber.onGround() && harness.y < from.y - 0.5;
            lead(event, poses, level, camera, from, harness, !taut);
        }
    }

    /** Two anchors in one column with rope (and pitons) all the way between them. */
    private static boolean roped(Level level, BlockPos a, BlockPos b) {
        if (a.getX() != b.getX() || a.getZ() != b.getZ()) return false;
        BlockPos low = a.getY() < b.getY() ? a : b, high = low == a ? b : a;
        for (BlockPos pos = low.above(); pos.getY() < high.getY(); pos = pos.above()) {
            var state = level.getBlockState(pos);
            if (!state.is(dev.agartha.climbing.Climbing.ropeBlock())
                    && !(state.getBlock() instanceof dev.agartha.climbing.IronPitonBlock)) return false;
        }
        return true;
    }

    private static void lead(SubmitCustomGeometryEvent event, PoseStack poses, Level level, Vec3 camera,
                             Vec3 start, Vec3 end, boolean slack) {
        if (start.distanceToSqr(end) < 0.04) return;
        // The lead is drawn as ribbons across its horizontal run: a plumb-straight one needs a run.
        if (Math.abs(end.x - start.x) + Math.abs(end.z - start.z) < 0.02) end = end.add(0.02, 0, 0.0);
        EntityRenderState.LeashState state = new EntityRenderState.LeashState();
        state.offset = Vec3.ZERO;
        state.start = start;
        state.end = end;
        state.slack = slack;
        BlockPos a = BlockPos.containing(start), b = BlockPos.containing(end);
        state.startBlockLight = level.getBrightness(LightLayer.BLOCK, a);
        state.endBlockLight = level.getBrightness(LightLayer.BLOCK, b);
        state.startSkyLight = level.getBrightness(LightLayer.SKY, a);
        state.endSkyLight = level.getBrightness(LightLayer.SKY, b);
        poses.pushPose();
        poses.translate(start.x - camera.x, start.y - camera.y, start.z - camera.z);
        event.getSubmitNodeCollector().submitLeash(poses, state);
        poses.popPose();
    }
}
