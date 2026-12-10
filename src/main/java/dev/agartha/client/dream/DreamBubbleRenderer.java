package dev.agartha.client.dream;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.Agartha;
import dev.agartha.boss.DreamArena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws a faint, smooth bubble surface over each of the water dream's air pockets. The pockets
 * are built from blocks, so their edges are stepped; the shell hides the steps behind a round
 * surface. It is only a look: contact still follows the air blocks. The pocket layout is fixed
 * (see {@link DreamArena#WATER_POCKETS}), so the client draws it without any server data.
 */
public final class DreamBubbleRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/dream_bubble.png");
    /** Pockets beyond this distance from the camera are hidden by the water fog anyway. */
    static final double DRAW_DISTANCE = 56;
    /** The outermost air blocks reach about half a block inside the pocket radius. */
    static final float SHELL_INSET = .45F;
    public static final int LATITUDES = 12, LONGITUDES = 24;
    private static final int RED = 190, GREEN = 225, BLUE = 255, ALPHA = 70;
    /** Moderate block light, so the shell reads in the dark ocean without glowing. */
    private static final int LIGHT = (11 << 4) | (11 << 20);
    private static final float[][] UNIT = unitSphere();

    private DreamBubbleRenderer() {}

    /** After translucent blocks, so the shell shows over the water around it. */
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (!DreamClient.waterDreamVisible()) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Vec3 camera = event.getCamera().getPosition();
        int slot = (int) Math.round(player.getX() / 512.0);
        if (slot < 0) return;
        BlockPos origin = DreamArena.origin(slot);
        RenderType type = RenderType.entityTranslucent(TEXTURE);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        PoseStack.Pose pose = event.getPoseStack().last();
        for (int[] pocket : DreamArena.WATER_POCKETS) {
            double cx = origin.getX() + pocket[0] + .5, cy = origin.getY() + pocket[1] + .5, cz = origin.getZ() + pocket[2] + .5;
            double dx = cx - camera.x, dy = cy - camera.y, dz = cz - camera.z;
            double reach = DRAW_DISTANCE + pocket[3];
            if (dx * dx + dy * dy + dz * dz > reach * reach) continue;
            shell(pose, consumer, (float) dx, (float) dy, (float) dz, pocket[3] - SHELL_INSET);
        }
        buffers.endBatch(type);
    }

    private static void shell(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float radius) {
        for (int lat = 0; lat < LATITUDES; lat++) for (int lon = 0; lon < LONGITUDES; lon++) {
            int a = lat * (LONGITUDES + 1) + lon, b = a + LONGITUDES + 1;
            vertex(pose, consumer, x, y, z, radius, UNIT[a]);
            vertex(pose, consumer, x, y, z, radius, UNIT[b]);
            vertex(pose, consumer, x, y, z, radius, UNIT[b + 1]);
            vertex(pose, consumer, x, y, z, radius, UNIT[a + 1]);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float radius, float[] unit) {
        consumer.addVertex(pose, x + unit[0] * radius, y + unit[1] * radius, z + unit[2] * radius)
                .setColor(RED, GREEN, BLUE, ALPHA)
                .setUv(unit[3], unit[4])
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LIGHT)
                .setNormal(pose, unit[0], unit[1], unit[2]);
    }

    /** Unit-sphere grid: (x, y, z, u, v) per point, LATITUDES+1 rows of LONGITUDES+1 points. */
    public static float[][] unitSphere() {
        float[][] points = new float[(LATITUDES + 1) * (LONGITUDES + 1)][];
        for (int lat = 0; lat <= LATITUDES; lat++) {
            double polar = Math.PI * lat / LATITUDES;
            for (int lon = 0; lon <= LONGITUDES; lon++) {
                double azimuth = 2 * Math.PI * lon / LONGITUDES;
                points[lat * (LONGITUDES + 1) + lon] = new float[] {
                        (float) (Math.sin(polar) * Math.cos(azimuth)), (float) Math.cos(polar),
                        (float) (Math.sin(polar) * Math.sin(azimuth)),
                        lon / (float) LONGITUDES, lat / (float) LATITUDES};
            }
        }
        return points;
    }
}
