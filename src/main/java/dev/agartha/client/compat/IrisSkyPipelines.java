package dev.agartha.client.compat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.agartha.Agartha;

/**
 * Iris only maps the vanilla render pipelines to shader programs. The skybox's own
 * additive (stars, glow) and translucent (clouds, starry shore) pipelines were unknown
 * to it, so under a shader pack the night layers, which use them most, rendered wrong.
 * They are assigned to the pack's textured-sky program, like vanilla END_SKY.
 * Reflection keeps Iris optional.
 */
public final class IrisSkyPipelines {
    private IrisSkyPipelines() {}

    private static java.lang.invoke.MethodHandle inUse;
    private static boolean resolved;

    /** Whether Iris is rendering with a shader pack (false without Iris). */
    public static boolean shaderPackInUse() {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object instance = api.getMethod("getInstance").invoke(null);
                inUse = java.lang.invoke.MethodHandles.publicLookup()
                    .unreflect(api.getMethod("isShaderPackInUse")).bindTo(instance);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                inUse = null;
            }
        }
        if (inUse == null) return false;
        try {
            return (boolean) inUse.invoke();
        } catch (Throwable e) {
            return false;
        }
    }

    public static void assign(RenderPipeline... pipelines) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Object instance = api.getMethod("getInstance").invoke(null);
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object skyTextured = Enum.valueOf((Class) program, "SKY_TEXTURED");
            var assign = api.getMethod("assignPipeline", RenderPipeline.class, program);
            for (RenderPipeline pipeline : pipelines) assign.invoke(instance, pipeline, skyTextured);
        } catch (ClassNotFoundException absent) {
            // Iris not installed.
        } catch (ReflectiveOperationException | RuntimeException e) {
            Agartha.LOGGER.warn("Could not assign Agartha sky pipelines to Iris programs", e);
        }
    }
}
