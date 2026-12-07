package dev.agartha.client.sky;

import java.util.Optional;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.agartha.client.compat.IrisSkyDepth;
import dev.agartha.client.compat.IrisSkyPipelines;
import dev.agartha.client.dream.DreamClient;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The Astral realm's sky. Without a shader pack it is vanilla's End sky (this renderer steps
 * aside). Shader packs draw their own End sky for the realm (a purple nebula, end flashes),
 * so with a pack the same End sky, or the Guardian fight's black void, is drawn over the
 * pack's finished frame, the way the Agartha skybox is.
 */
public final class AstralSkyRenderer implements CustomSkyboxRenderer {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "astral");
    private static final Identifier END_SKY = Identifier.withDefaultNamespace("textures/environment/end_sky.png");
    /** Vanilla's End sky tint. */
    static final int END_SKY_COLOR = 0xFF282828;
    private static final float BOX = 100.0F;
    private static GpuBuffer boxBuffer;

    @Override
    public boolean renderSky(LevelRenderState levelRenderState, SkyRenderState skyRenderState,
                             Matrix4fc modelViewMatrix, Runnable setupFog) {
        if (!afterShaders(IrisSkyPipelines.shaderPackInUse(), Minecraft.getInstance().level != null)) return false;
        setupFog.run();
        if (levelRenderState.cameraRenderState.fogType == FogType.NONE) {
            Matrix4f modelView = new Matrix4f(modelViewMatrix);
            boolean black = DreamClient.darkGuardianWorld();
            AgarthaSkyboxRenderer.queueAfterShaders((pipelines, depth) -> draw(modelView, black, pipelines, depth));
        }
        return true;
    }

    /** Vanilla draws the sky itself unless a shader pack would replace it. */
    static boolean afterShaders(boolean shaderPack, boolean inLevel) {
        return shaderPack && inLevel;
    }

    /** The colour the sky is multiplied by: the End sky as is, or nothing left for the Guardian's void. */
    static float skyBrightness(boolean guardianVoid) {
        return guardianVoid ? 0.0F : 1.0F;
    }

    private static void draw(Matrix4fc modelView, boolean guardianVoid, AgarthaSkyboxRenderer.SkyPipelines pipelines,
                             IrisSkyDepth depth) {
        if (boxBuffer == null) boxBuffer = buildBox();
        var quadIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indices = quadIndices.getBuffer(36);
        float brightness = skyBrightness(guardianVoid);
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(modelView),
                new Vector4f(brightness, brightness, brightness, 1.0F), new Vector3f(), new Matrix4f());
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(END_SKY);
        var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Agartha astral sky", target.getColorTextureView(), Optional.empty(),
                target.getDepthTextureView(), OptionalDouble.empty())) {
            if (depth != null) depth.bind(pass);
            pass.setPipeline(pipelines.sky());
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transform);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, boxBuffer.slice());
            pass.setIndexBuffer(indices, quadIndices.type());
            pass.drawIndexed(36, 1, 0, 0, 0);
        }
    }

    /** Vanilla's End sky box: six faces, the texture tiled 16 times across each. */
    private static GpuBuffer buildBox() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                Matrix4f rotation = switch (face) {
                    case 1 -> new Matrix4f().rotationX((float) Math.PI / 2);
                    case 2 -> new Matrix4f().rotationX(-(float) Math.PI / 2);
                    case 3 -> new Matrix4f().rotationX((float) Math.PI);
                    case 4 -> new Matrix4f().rotationZ((float) Math.PI / 2);
                    case 5 -> new Matrix4f().rotationZ(-(float) Math.PI / 2);
                    default -> new Matrix4f();
                };
                builder.addVertex(rotation, -BOX, -BOX, -BOX).setUv(0, 0).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, -BOX, -BOX, BOX).setUv(0, 16).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, BOX, -BOX, BOX).setUv(16, 16).setColor(END_SKY_COLOR);
                builder.addVertex(rotation, BOX, -BOX, -BOX).setUv(16, 0).setColor(END_SKY_COLOR);
            }
            try (MeshData mesh = builder.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Agartha astral sky box", 40, mesh.vertexBuffer());
            }
        }
    }
}
