package dev.agartha.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.climbing.Climbing;
import dev.agartha.climbing.IronPitonBlock;
import dev.agartha.climbing.RopeClip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Harness ropes render independently of player models, including in first person. */
public final class RopeLineRenderer {
    private RopeLineRenderer() {}

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || RopeClip.CLIENT_ROPES.isEmpty()) return;
        var camera = event.getCamera().getPosition();
        var poses = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var vertices = buffers.getBuffer(RenderType.leash());
        poses.pushPose();
        poses.translate(-camera.x, -camera.y, -camera.z);
        var matrix = poses.last().pose();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var entry : RopeClip.CLIENT_ROPES.entrySet()) {
            if (!(level.getEntity(entry.getKey()) instanceof Player player) || entry.getValue().isEmpty()) continue;
            Vec3 harness = player.getPosition(partial).add(0, RopeClip.HARNESS, 0);
            if (harness.distanceToSqr(camera) > 64 * 64) continue;
            var anchors = entry.getValue();
            for (int i = 1; i < anchors.size(); i++) {
                if (!roped(level, anchors.get(i - 1), anchors.get(i)))
                    lead(vertices, matrix, level, Vec3.atCenterOf(anchors.get(i - 1)), Vec3.atCenterOf(anchors.get(i)), true);
            }
            var active = player == mc.player ? RopeClip.activeAnchor(player) : RopeClip.CLIENT_ACTIVE.get(entry.getKey());
            if (active == null) active = anchors.getLast();
            Vec3 from = Vec3.atCenterOf(active);
            lead(vertices, matrix, level, from, harness, player.onGround() || harness.y >= from.y - .5);
        }
        poses.popPose();
        buffers.endBatch(RenderType.leash());
    }

    private static boolean roped(Level level, BlockPos a, BlockPos b) {
        if (a.getX() != b.getX() || a.getZ() != b.getZ()) return false;
        BlockPos low = a.getY() < b.getY() ? a : b, high = low == a ? b : a;
        for (var pos = low.above(); pos.getY() < high.getY(); pos = pos.above()) {
            var state = level.getBlockState(pos);
            if (!state.is(Climbing.ropeBlock()) && !(state.getBlock() instanceof IronPitonBlock)) return false;
        }
        return true;
    }

    private static void lead(VertexConsumer vertices, Matrix4f matrix, Level level, Vec3 from, Vec3 to, boolean slack) {
        Vec3 delta = to.subtract(from);
        if (delta.lengthSqr() < .04) return;
        // Two crossed strips also give a vertical rope visible thickness from every angle.
        for (int strip = 0; strip < 2; strip++) {
            for (int step = 0; step <= 24; step++) {
                double t = step / 24.0;
                Vec3 point = from.add(delta.scale(t)).add(0, slack ? -.5 * Math.sin(Math.PI * t) : 0, 0);
                var pos = BlockPos.containing(point);
                int light = LightTexture.pack(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos));
                float shade = step % 2 == 0 ? 1F : .7F;
                for (int edge = -1; edge <= 1; edge += 2) {
                    // Degenerate end vertices separate ribbons and ropes in the shared triangle strip.
                    int repeats = step == 0 && edge == -1 || step == 24 && edge == 1 ? 2 : 1;
                    for (int repeat = 0; repeat < repeats; repeat++) {
                        vertices.addVertex(matrix, (float) point.x + (strip == 0 ? edge * .0125F : 0),
                                (float) point.y, (float) point.z + (strip == 1 ? edge * .0125F : 0))
                                .setColor(.5F * shade, .4F * shade, .3F * shade, 1F).setLight(light);
                    }
                }
            }
        }
    }
}
