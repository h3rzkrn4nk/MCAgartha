package dev.agartha.mixin.client;

import dev.agartha.Agartha;
import dev.agartha.client.compat.ShaderNight;
import dev.agartha.client.compat.ShaderPackClouds;
import java.util.function.DoubleSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers Agartha's lighting and cloud controls on the optional Iris uniform API. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisNightLightingUniformsMixin {
    @Unique
    private static boolean agartha$lightingUniformsUnavailable;

    @Inject(method = "generalCommonUniforms", at = @At("HEAD"), require = 0)
    private static void agartha$nightLighting(@Coerce Object holder, @Coerce Object notifier,
            @Coerce Object directives, CallbackInfo ci) {
        if (agartha$lightingUniformsUnavailable) return;
        try {
            Class<?> type = Class.forName("net.irisshaders.iris.gl.uniform.UniformHolder");
            Class<?> frequency = Class.forName("net.irisshaders.iris.gl.uniform.UniformUpdateFrequency");
            Object perFrame = frequency.getField("PER_FRAME").get(null);
            var uniform = type.getMethod("uniform1f", frequency, String.class, DoubleSupplier.class);
            uniform.invoke(holder, perFrame, "agarthaSkyDimming", (DoubleSupplier) ShaderNight::skyDimming);
            uniform.invoke(holder, perFrame, "agarthaBlockDimming", (DoubleSupplier) ShaderNight::blockDimming);
            uniform.invoke(holder, perFrame, "agarthaHideClouds", (DoubleSupplier) ShaderPackClouds::hiding);
        } catch (ReflectiveOperationException | LinkageError e) {
            agartha$lightingUniformsUnavailable = true;
            Agartha.LOGGER.warn("Could not register Agartha's shader uniforms", e);
        }
    }
}
