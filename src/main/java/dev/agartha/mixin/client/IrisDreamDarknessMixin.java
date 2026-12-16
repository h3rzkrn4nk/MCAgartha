package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderDreamFog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blends dream dimming with the player's actual Darkness effect. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CapturedRenderingState", remap = false)
public abstract class IrisDreamDarknessMixin {
    @Inject(method = "getDarknessLightFactor()F", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void agartha$dreamDarkness(CallbackInfoReturnable<Float> callback) {
        float dim = ShaderDreamFog.lightFactor();
        if (dim > callback.getReturnValueF()) callback.setReturnValue(dim);
    }
}
