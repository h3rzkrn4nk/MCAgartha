package dev.agartha.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.Agartha;
import dev.agartha.entity.ShadowFish;
import dev.agartha.entity.SkyWhale;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Fish-shaped shadows laid over the land, one tile per column at that column's top, so they break
 * across roofs, walls' tops and hills as they pass. The whale's follows it far below; a shadow
 * fish is nothing else.
 */
public final class SkyShadowRenderer {
    private static final ResourceLocation WHALE = texture("shadow_whale"), FISH = texture("shadow_fish");
    private static final double DRAW_DISTANCE = 220;

    private SkyShadowRenderer() {
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/" + name + ".png");
    }

    private record Shadow(double x, double z, double top, float yaw, float length, float width, int alpha) {
    }

    public static void submit(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        AABB around = new AABB(camera, camera).inflate(DRAW_DISTANCE);
        draw(event, level, camera, WHALE, shadows(level.getEntitiesOfClass(SkyWhale.class, around), partial, (float) SkyWhale.SHADOW_LENGTH,
                (float) SkyWhale.SHADOW_WIDTH, 120));
        draw(event, level, camera, FISH, shadows(level.getEntitiesOfClass(ShadowFish.class, around), partial, 7F, 3.5F, 170));
    }

    private static List<Shadow> shadows(List<? extends Entity> entities, float partial, float length, float width, int alpha) {
        List<Shadow> out = new ArrayList<>();
        for (Entity entity : entities) {
            Vec3 at = entity.getPosition(partial);
            out.add(new Shadow(at.x, at.z, at.y + 1, entity.getViewYRot(partial), length, width, alpha));
        }
        return out;
    }

    private static void draw(RenderLevelStageEvent event, ClientLevel level, Vec3 camera, ResourceLocation texture,
            List<Shadow> shadows) {
        if (shadows.isEmpty()) return;
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucent(texture);
        VertexConsumer consumer = buffers.getBuffer(type);
        for (Shadow shadow : shadows) {
            double yaw = Math.toRadians(shadow.yaw());
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            int reach = (int) Math.ceil(Math.hypot(shadow.length(), shadow.width()) * 0.5);
            int cx = (int) Math.floor(shadow.x()), cz = (int) Math.floor(shadow.z());
            for (int x = cx - reach; x <= cx + reach; x++) {
                for (int z = cz - reach; z <= cz + reach; z++) {
                    int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    if (top > shadow.top() || top <= level.getMinBuildHeight()) continue;
                    float[][] uv = new float[4][];
                    boolean touches = false;
                    int[][] corners = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
                    for (int i = 0; i < 4; i++) {
                        double dx = x + corners[i][0] - shadow.x(), dz = z + corners[i][1] - shadow.z();
                        // u runs nose to tail, v across the body.
                        float u = (float) (0.5 - (dx * fx + dz * fz) / shadow.length());
                        float v = (float) (0.5 + (dx * -fz + dz * fx) / shadow.width());
                        uv[i] = new float[] {u, v};
                        touches |= u >= 0 && u <= 1 && v >= 0 && v <= 1;
                    }
                    if (!touches) continue;
                    for (int i = 0; i < 4; i++) {
                        vertex(pose, consumer, (float) (x + corners[i][0] - camera.x), (float) (top + 0.03 - camera.y),
                                (float) (z + corners[i][1] - camera.z), uv[i], shadow.alpha());
                    }
                }
            }
        }
        buffers.endBatch(type);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float[] uv, int alpha) {
        consumer.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, alpha)
                .setUv(uv[0], uv[1])
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight((15 << 4) | (15 << 20))
                .setNormal(pose, 0F, 1F, 0F);
    }
}
