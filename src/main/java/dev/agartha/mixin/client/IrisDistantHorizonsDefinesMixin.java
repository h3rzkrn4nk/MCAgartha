package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.shader.StandardMacros", remap = false)
public abstract class IrisDistantHorizonsDefinesMixin {
    /**
     * Iris 1.11.4's frame check can keep the old DH state while no pack is active.
     * Shader preprocessing must read the same setting as Iris's DH pipeline constructor.
     */
    @Redirect(
        method = "createStandardEnvironmentDefines",
        at = @At(value = "INVOKE", target = "Lnet/irisshaders/iris/compat/dh/DHCompat;hasRenderingEnabled()Z"),
        require = 0
    )
    private static boolean agartha$dhRenderingEnabledForShaderDefines() {
        try {
            String api = "com.seibel.distanthorizons.api.";
            Object configs = Class.forName(api + "DhApi$Delayed").getField("configs").get(null);
            if (configs != null) {
                Object graphics = Class.forName(api + "interfaces.config.IDhApiConfig")
                        .getMethod("graphics").invoke(configs);
                Object renderingEnabled = Class.forName(api + "interfaces.config.client.IDhApiGraphicsConfig")
                        .getMethod("renderingEnabled").invoke(graphics);
                return Boolean.TRUE.equals(Class.forName(api + "interfaces.config.IDhApiConfigValue")
                        .getMethod("getValue").invoke(renderingEnabled));
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            Agartha.LOGGER.debug("Could not read the Distant Horizons render setting during Iris shader loading", e);
        }

        try {
            return Boolean.TRUE.equals(Class.forName("net.irisshaders.iris.compat.dh.DHCompat")
                    .getMethod("hasRenderingEnabled").invoke(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not query Iris's Distant Horizons compatibility", e);
        }
    }
}
