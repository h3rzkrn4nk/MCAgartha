package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderNight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.custom.cached.FloatCachedUniform", remap = false)
public abstract class IrisNightVolumetricsMixin {
    @Unique
    private boolean agartha$volumetricUniform;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void agartha$identifyUniform(String name, @Coerce Object frequency, @Coerce Object supplier, CallbackInfo ci) {
        agartha$volumetricUniform = name.equals("maxBlindnessDarkness");
    }

    // Adjust the pack's combined uniform when it reaches GLSL. Keep the underlying Darkness
    // uniforms separate so the light shafts don't control the brightness of nearby terrain.
    @ModifyArg(method = "push(I)V", at = @At(value = "INVOKE",
            target = "Lnet/irisshaders/iris/gl/IrisRenderSystem;uniform1f(IF)V"), index = 1, require = 0)
    private float agartha$dimMoonShafts(float original) {
        return agartha$volumetricUniform ? Math.max(original, ShaderNight.volumetricDarkness()) : original;
    }
}
