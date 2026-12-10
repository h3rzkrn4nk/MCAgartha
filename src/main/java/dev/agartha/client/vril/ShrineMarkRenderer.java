package dev.agartha.client.vril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.agartha.Agartha;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilField;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The glow over the Wayshrine Elder Ilsa marked ({@link dev.agartha.vril.ShrineMarker}), seen
 * through the terrain from any distance: a soft box on the shrine and a column of light above it.
 *
 * <p>Nothing farther than the far plane is drawn, so a distant mark is drawn nearer along the same
 * line of sight and shrunk to match: it looks the same, just never clipped. Far off, the box and
 * column also widen with distance so they stay a few pixels wide instead of vanishing.
 */
public final class ShrineMarkRenderer {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "textures/misc/shrine_glow.png");
    /** Keeper amber, the Wayshrine's own light. */
    private static final int RED = 255, GREEN = 196, BLUE = 104;
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The column's height above the shrine, in blocks (at true scale). */
    static final float COLUMN_HEIGHT = 160F;

    private ShrineMarkRenderer() {
    }

    static void submit(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.level.dimension().equals(VrilField.AGARTHA)) return;
        VrilData data = Spells.data(mc.player);
        if (data.shrineMark() == VrilData.NO_SHRINE_MARK) return;
        BlockPos mark = BlockPos.of(data.shrineMark());
        Vec3 camera = event.getCamera().getPosition();
        double y = data.shrineMarkFound() ? mark.getY()
                : mc.level.hasChunk(mark.getX() >> 4, mark.getZ() >> 4)
                        ? mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, mark.getX(), mark.getZ()) : camera.y;
        double dx = mark.getX() + 0.5 - camera.x, dy = y + 0.5 - camera.y, dz = mark.getZ() + 0.5 - camera.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        // Stay inside the far plane: draw nearer along the same ray, scaled down to the same look.
        double reach = Math.max(48, mc.options.getEffectiveRenderDistance() * 16 * 0.8);
        float k = (float) Math.min(1.0, reach / Math.max(distance, 1e-3));
        float x = (float) (dx * k), cy = (float) (dy * k), z = (float) (dz * k);

        float time = (mc.level.getGameTime() % 80 + mc.getTimer().getGameTimeDeltaPartialTick(false)) / 80F;
        float pulse = 0.75F + 0.25F * (float) Math.sin(time * Math.PI * 2);
        float box = (float) Math.max(0.55, distance * 0.006) * k;
        float width = (float) Math.max(0.3, distance * 0.003) * k;
        // The column fades away close by, so it doesn't blind the player at the shrine.
        float columnAlpha = (float) Math.clamp((horizontal - 6) / 12, 0, 1) * 0.55F * pulse;
        float boxAlpha = 0.45F * pulse;

        RenderType type = RenderType.textSeeThrough(TEXTURE);
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(type);
        box(pose, consumer, x, cy, z, box, boxAlpha);
        if (columnAlpha > 0.01F) column(pose, consumer, x, cy + box, z, width, COLUMN_HEIGHT * k, columnAlpha);
        buffers.endBatch(type);
    }

    /** A soft cube of half-size {@code h} around (x, y, z). */
    private static void box(PoseStack.Pose pose, VertexConsumer c, float x, float y, float z, float h, float alpha) {
        float x0 = x - h, x1 = x + h, y0 = y - h, y1 = y + h, z0 = z - h, z1 = z + h;
        quad(pose, c, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, alpha, alpha);
        quad(pose, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, alpha, alpha);
        quad(pose, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, alpha, alpha);
        quad(pose, c, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, alpha, alpha);
        quad(pose, c, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, alpha, alpha);
        quad(pose, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, alpha, alpha);
    }

    /** Two crossed planes rising {@code height} from (x, y, z), fading out toward the top. */
    private static void column(PoseStack.Pose pose, VertexConsumer c, float x, float y, float z, float w, float height,
            float alpha) {
        float top = y + height;
        quad(pose, c, x - w, y, z, x + w, y, z, x + w, top, z, x - w, top, z, alpha, 0F);
        quad(pose, c, x, y, z - w, x, y, z + w, x, top, z + w, x, top, z - w, alpha, 0F);
    }

    /** A quad from two bottom corners and two top corners, drawn from both sides. */
    private static void quad(PoseStack.Pose pose, VertexConsumer c, float ax, float ay, float az, float bx, float by,
            float bz, float cx, float cy, float cz, float dx, float dy, float dz, float bottom, float top) {
        vertex(pose, c, ax, ay, az, bottom, 0, 1);
        vertex(pose, c, bx, by, bz, bottom, 1, 1);
        vertex(pose, c, cx, cy, cz, top, 1, 0);
        vertex(pose, c, dx, dy, dz, top, 0, 0);
        vertex(pose, c, dx, dy, dz, top, 0, 0);
        vertex(pose, c, cx, cy, cz, top, 1, 0);
        vertex(pose, c, bx, by, bz, bottom, 1, 1);
        vertex(pose, c, ax, ay, az, bottom, 0, 1);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer c, float x, float y, float z, float alpha, float u,
            float v) {
        c.addVertex(pose, x, y, z).setColor(RED, GREEN, BLUE, Math.round(alpha * 255)).setUv(u, v).setLight(FULL_BRIGHT);
    }
}
