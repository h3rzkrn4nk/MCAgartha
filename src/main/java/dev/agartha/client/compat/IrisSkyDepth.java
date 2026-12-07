package dev.agartha.client.compat;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.GpuFormat;
import dev.agartha.Agartha;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;

/** Borrows the separate LOD depth buffers that an Iris pack can use during compositing. */
public final class IrisSkyDepth implements AutoCloseable {
    private static final IrisSkyDepth EMPTY = new IrisSkyDepth(null, null, null);

    private final GpuTextureView dh;
    private final GpuTextureView voxyOpaque;
    private final GpuTextureView voxyTranslucent;

    private IrisSkyDepth(GpuTextureView dh, GpuTextureView voxyOpaque, GpuTextureView voxyTranslucent) {
        this.dh = dh;
        this.voxyOpaque = voxyOpaque;
        this.voxyTranslucent = voxyTranslucent;
    }

    public static IrisSkyDepth open(Object irisPipeline) {
        int dhDepth = DhDepth.read(irisPipeline);
        int voxyOpaqueDepth = 0;
        int voxyTranslucentDepth = 0;
        VoxyDepth voxy = VoxyDepth.ACCESS;
        if (voxy != null && voxy.pipelineData.getDeclaringClass().isInstance(irisPipeline)) {
            try {
                Object data = voxy.pipelineData.invoke(irisPipeline);
                Object pipeline = data == null ? null : voxy.pipeline.get(data);
                if (pipeline != null) {
                    voxyOpaqueDepth = voxy.read(pipeline, voxy.opaque);
                    voxyTranslucentDepth = voxy.read(pipeline, voxy.translucent);
                }
            } catch (ReflectiveOperationException e) {
                if (!voxy.loggedFailure) {
                    Agartha.LOGGER.warn("Could not read Voxy depth for Agartha's sky", e);
                    voxy.loggedFailure = true;
                }
            }
        }
        if (dhDepth <= 0 && voxyOpaqueDepth <= 0 && voxyTranslucentDepth <= 0) {
            return EMPTY;
        }

        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        return new IrisSkyDepth(view(dhDepth, target), view(voxyOpaqueDepth, target), view(voxyTranslucentDepth, target));
    }

    public boolean hasLods() {
        return dh != null || voxyOpaque != null || voxyTranslucent != null;
    }

    public void bind(RenderPass pass) {
        if (!hasLods()) return;
        // An absent renderer can share a populated slot because the masks are ORed.
        GpuTextureView fallback = dh != null ? dh : (voxyOpaque != null ? voxyOpaque : voxyTranslucent);
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        pass.bindTexture("DhDepth", dh == null ? fallback : dh, sampler);
        pass.bindTexture("VoxyOpaqueDepth", voxyOpaque == null ? fallback : voxyOpaque, sampler);
        pass.bindTexture("VoxyTranslucentDepth", voxyTranslucent == null ? fallback : voxyTranslucent, sampler);
    }

    @Override
    public void close() {
        if (dh != null) dh.close();
        if (voxyOpaque != null) voxyOpaque.close();
        if (voxyTranslucent != null) voxyTranslucent.close();
    }

    private static GpuTextureView view(int id, RenderTarget target) {
        if (id <= 0 || !GL11C.glIsTexture(id)) return null;
        if (target.getDepthTexture() instanceof GlTexture sceneDepth && sceneDepth.glId() == id) return null;
        return RenderSystem.getDevice().createTextureView(new BorrowedDepth(id, target));
    }

    private static final class BorrowedDepth extends GlTexture {
        BorrowedDepth(int id, RenderTarget target) {
            // Only ever bound as a sampler, never attached to a framebuffer, so it needs no shared FBO cache.
            super(USAGE_TEXTURE_BINDING, "Iris LOD depth", GpuFormat.D32_FLOAT, target.width, target.height, 1, 1, id,
                    new com.mojang.blaze3d.opengl.FrameBufferCache());
        }

        @Override
        public void close() {
            // The LOD renderer owns the underlying texture.
        }
    }

    private record DhDepth(Method enabled, Method compat, Method depth) {
        private static final DhDepth ACCESS = resolve();
        private static boolean loggedFailure;

        static DhDepth resolve() {
            try {
                Class<?> compat = Class.forName("net.irisshaders.iris.compat.dh.DHCompat");
                Class<?> pipeline = Class.forName("net.irisshaders.iris.pipeline.IrisRenderingPipeline");
                return new DhDepth(compat.getMethod("hasRenderingEnabled"), pipeline.getMethod("getDHCompat"),
                    compat.getMethod("getDepthTex"));
            } catch (ReflectiveOperationException | LinkageError e) {
                Agartha.LOGGER.debug("Iris Distant Horizons depth is unavailable", e);
                return null;
            }
        }

        static int read(Object pipeline) {
            if (ACCESS == null) return 0;
            try {
                if (Boolean.TRUE.equals(ACCESS.enabled.invoke(null))) {
                    return (int) ACCESS.depth.invoke(ACCESS.compat.invoke(pipeline));
                }
            } catch (ReflectiveOperationException e) {
                if (!loggedFailure) {
                    Agartha.LOGGER.warn("Could not read Distant Horizons depth for Agartha's sky", e);
                    loggedFailure = true;
                }
            }
            return 0;
        }
    }

    private static final class VoxyDepth {
        private static final VoxyDepth ACCESS = resolve();

        private final Method pipelineData;
        private final Field pipeline;
        private final Field opaque;
        private final Field translucent;
        private final Method depth;
        private final Field id;
        private boolean loggedFailure;

        private VoxyDepth(Class<?> bridge) throws ReflectiveOperationException {
            pipelineData = bridge.getMethod("voxy$getPipelineData");
            pipeline = pipelineData.getReturnType().getField("thePipeline");
            opaque = pipeline.getType().getField("fb");
            translucent = pipeline.getType().getField("fbTranslucent");
            depth = opaque.getType().getMethod("getDepthTex");
            id = depth.getReturnType().getField("id");
        }

        static VoxyDepth resolve() {
            try {
                return new VoxyDepth(Class.forName("me.cortex.voxy.client.iris.IGetIrisVoxyPipelineData"));
            } catch (ClassNotFoundException absent) {
                return null;
            } catch (ReflectiveOperationException | LinkageError e) {
                Agartha.LOGGER.debug("Voxy shader depth is unavailable", e);
                return null;
            }
        }

        int read(Object pipeline, Field framebuffer) throws ReflectiveOperationException {
            Object texture = depth.invoke(framebuffer.get(pipeline));
            return texture == null ? 0 : id.getInt(texture);
        }
    }
}
