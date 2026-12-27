package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.Agartha;
import dev.agartha.client.dream.DreamBubbleRenderer;
import dev.agartha.entity.SpiritSkiff;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The air bubble a diving Spirit Skiff carries: a faint shell around the hull and its riders
 *  while it is under water, and around an empty one left hovering there. Only a look; the riders' air is kept by the Skiff
 *  itself. The shell is drawn without culling, so the rower sees it from inside too. */
public final class SkiffBubbleRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/skiff_bubble.png");
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/skiff_bubble_glow.png");
    /** Half the width of the soft glow inside the bubble. Kept under RADIUS / sqrt(2) so the
     *  quad's corners stay inside the spherical shell (a square's diagonal is its width * sqrt(2)). */
    private static final float GLOW_SIZE = 1.9F * 0.7F;
    private static final double DRAW_DISTANCE = 48;
    /** Half the shell's width and height: enough for the fins and a seated rider's head. */
    private static final float RADIUS = 1.9F;
    /** Half its length, and how far its middle lies ahead of the Skiff's: the lantern hangs out before the prow. */
    private static final float LENGTH = 2.35F, AHEAD = 0.2F;
    /** The shell's centre above the Skiff's base, about a seated rider's chest. */
    private static final double LIFT = 0.9;
    private static final int RED = 200, GREEN = 235, BLUE = 255, ALPHA = 255;
    private static final int LIGHT = (12 << 4) | (12 << 20);
    private static final float[][] UNIT = DreamBubbleRenderer.unitSphere();
    private static final int ROW = DreamBubbleRenderer.LONGITUDES + 1;

    private SkiffBubbleRenderer() {}

    public static void submit(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        var skiffs = minecraft.level.getEntitiesOfClass(SpiritSkiff.class, new AABB(camera, camera).inflate(DRAW_DISTANCE),
                SkiffBubbleRenderer::submerged);
        if (skiffs.isEmpty()) return;
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType shellType = RenderType.entityTranslucent(TEXTURE);
        {
            VertexConsumer consumer = buffers.getBuffer(shellType);
            // The streaks turn slowly, so the shell reads as a surface even from inside it.
            double turn = (minecraft.level.getGameTime() + partial) * 0.01;
            float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
            for (SpiritSkiff skiff : skiffs) {
                Vec3 at = skiff.getPosition(partial);
                float yaw = skiff.getViewYRot(partial) * Mth.DEG_TO_RAD, ahead = Mth.cos(yaw), aside = -Mth.sin(yaw);
                shell(pose, consumer, (float) (at.x - camera.x) + aside * AHEAD, (float) (at.y + LIFT - camera.y),
                        (float) (at.z - camera.z) + ahead * AHEAD, cos, sin, ahead, aside);
            }
            buffers.endBatch(shellType);
        }
        // A soft, slowly breathing glow filling each bubble, turned to face the camera. Seen from
        // inside the bubble it is dimmer, so it doesn't wash out the rower's view.
        float breath = 0.75F + 0.25F * (float) Math.sin((minecraft.level.getGameTime() + partial) * 0.08);
        RenderType glowType = RenderType.entityTranslucentEmissive(GLOW);
        {
            VertexConsumer consumer = buffers.getBuffer(glowType);
            for (SpiritSkiff skiff : skiffs) {
                Vec3 at = skiff.getPosition(partial);
                float yaw = skiff.getViewYRot(partial) * Mth.DEG_TO_RAD, ahead = Mth.cos(yaw), aside = -Mth.sin(yaw);
                float x = (float) (at.x - camera.x) + aside * AHEAD, y = (float) (at.y + LIFT - camera.y), z = (float) (at.z - camera.z) + ahead * AHEAD;
                float along = (x * aside + z * ahead) / LENGTH, across = (x * ahead - z * aside) / RADIUS;
                boolean inside = along * along + across * across + y * y / (RADIUS * RADIUS) < 1F;
                glow(pose, consumer, x, y, z, Math.round((inside ? 70 : 150) * breath));
            }
            buffers.endBatch(glowType);
        }
    }

    /** A Skiff under water, ridden or left hovering empty, or one whose rider's head is under water. */
    private static boolean submerged(SpiritSkiff skiff) {
        if (skiff.isUnderWater()) return true;
        for (var rider : skiff.getPassengers()) if (rider.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) return true;
        return false;
    }

    /** A round glow centred at (x, y, z) relative to the camera, turned to face it, drawn from both sides. */
    private static void glow(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, int alpha) {
        // Right and up axes across the line of sight; straight above or below, any horizontal pair does.
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        float dx = length > 1e-3F ? x / length : 0F, dy = length > 1e-3F ? y / length : 1F, dz = length > 1e-3F ? z / length : 0F;
        float rx = -dz, ry = 0F, rz = dx;
        float rl = (float) Math.sqrt(rx * rx + rz * rz);
        if (rl < 1e-3F) { rx = 1F; rz = 0F; rl = 1F; }
        rx /= rl; rz /= rl;
        float ux = ry * dz - rz * dy, uy = rz * dx - rx * dz, uz = rx * dy - ry * dx;
        float h = GLOW_SIZE;
        float[][] corners = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                float[] c = corners[side == 0 ? i : 3 - i];
                consumer.addVertex(pose, x + (rx * c[0] + ux * c[1]) * h, y + (ry * c[0] + uy * c[1]) * h,
                                z + (rz * c[0] + uz * c[1]) * h)
                        .setColor(RED, GREEN, BLUE, alpha)
                        .setUv(c[2], c[3])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(0xF000F0)
                        .setNormal(pose, -dx, -dy, -dz);
            }
        }
    }

    private static void shell(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float cos, float sin,
            float ahead, float aside) {
        for (int lat = 0; lat < DreamBubbleRenderer.LATITUDES; lat++) for (int lon = 0; lon < DreamBubbleRenderer.LONGITUDES; lon++) {
            int a = lat * ROW + lon, b = a + ROW;
            vertex(pose, consumer, x, y, z, cos, sin, ahead, aside, UNIT[a]);
            vertex(pose, consumer, x, y, z, cos, sin, ahead, aside, UNIT[b]);
            vertex(pose, consumer, x, y, z, cos, sin, ahead, aside, UNIT[b + 1]);
            vertex(pose, consumer, x, y, z, cos, sin, ahead, aside, UNIT[a + 1]);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float cos, float sin,
            float ahead, float aside, float[] unit) {
        // Turned with the streaks first, then drawn out along the hull.
        float across = unit[0] * cos - unit[2] * sin, along = unit[0] * sin + unit[2] * cos;
        float nx = across * ahead + along * aside, nz = along * ahead - across * aside;
        float dx = across * RADIUS * ahead + along * LENGTH * aside, dz = along * LENGTH * ahead - across * RADIUS * aside;
        consumer.addVertex(pose, x + dx, y + unit[1] * RADIUS, z + dz)
                .setColor(RED, GREEN, BLUE, ALPHA)
                .setUv(unit[3], unit[4])
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LIGHT)
                .setNormal(pose, nx, unit[1], nz);
    }
}
