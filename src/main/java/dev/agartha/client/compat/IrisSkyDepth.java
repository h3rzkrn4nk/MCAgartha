package dev.agartha.client.compat;

import dev.agartha.Agartha;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11C;

/** Borrows the separate LOD depth buffers that an Iris pack can use during compositing. The
 *  LOD renderers own the textures; this only passes their GL ids to the sky shader. */
public final class IrisSkyDepth {
    private static final IrisSkyDepth EMPTY = new IrisSkyDepth(0, 0, 0);

    private final int dh;
    private final int voxyOpaque;
    private final int voxyTranslucent;

    private IrisSkyDepth(int dh, int voxyOpaque, int voxyTranslucent) {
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
        int sceneDepth = Minecraft.getInstance().getMainRenderTarget().getDepthTextureId();
        IrisSkyDepth depth = new IrisSkyDepth(usable(dhDepth, sceneDepth), usable(voxyOpaqueDepth, sceneDepth),
            usable(voxyTranslucentDepth, sceneDepth));
        return depth.hasLods() ? depth : EMPTY;
    }

    public boolean hasLods() {
        return dh > 0 || voxyOpaque > 0 || voxyTranslucent > 0;
    }

    public void bind(ShaderInstance shader) {
        if (!hasLods()) return;
        // An absent renderer can share a populated slot because the masks are ORed.
        int fallback = dh > 0 ? dh : (voxyOpaque > 0 ? voxyOpaque : voxyTranslucent);
        shader.setSampler("DhDepth", dh > 0 ? dh : fallback);
        shader.setSampler("VoxyOpaqueDepth", voxyOpaque > 0 ? voxyOpaque : fallback);
        shader.setSampler("VoxyTranslucentDepth", voxyTranslucent > 0 ? voxyTranslucent : fallback);
    }

    /** A LOD depth texture id, or 0 when there is none or it is the scene's own depth. */
    private static int usable(int id, int sceneDepth) {
        return id > 0 && id != sceneDepth && GL11C.glIsTexture(id) ? id : 0;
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
