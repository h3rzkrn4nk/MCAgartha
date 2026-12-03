package dev.agartha.client.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

public final class IrisSkyPipelines {
    private IrisSkyPipelines() {}

    private static MethodHandle inUse;
    private static boolean resolved;

    /** Whether Iris is rendering with a shader pack (false without Iris). */
    public static boolean shaderPackInUse() {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object instance = api.getMethod("getInstance").invoke(null);
                inUse = MethodHandles.publicLookup()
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
}
