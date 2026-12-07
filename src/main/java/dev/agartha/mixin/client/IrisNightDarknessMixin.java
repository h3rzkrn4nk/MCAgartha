package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderNight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Agartha nights under shader packs: raises the Darkness-effect light uniform (see
 * {@link ShaderNight#lightFactor()}). A real Darkness effect still wins when stronger.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CapturedRenderingState", remap = false)
public abstract class IrisNightDarknessMixin {
    @Inject(method = "getDarknessLightFactor()F", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void agartha$nightDarkness(CallbackInfoReturnable<Float> callback) {
        float dim = Math.max(ShaderNight.lightFactor(), dev.agartha.client.compat.ShaderDreamFog.lightFactor());
        if (dim > callback.getReturnValueF()) callback.setReturnValue(dim);
    }
}
