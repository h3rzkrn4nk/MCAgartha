package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderDreamFog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shader packs add a "cave" minimum light scaled by the brightness option (Iris's
 * screenBrightness uniform), so the dark lesson labyrinths stayed faintly visible under a pack.
 * There the uniform reads 0: unlit stone is black, while block light (the Light spell) is
 * untouched. The target is Iris's supplier of that uniform, which reads the gamma option.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisDreamBrightnessMixin {
    @Inject(method = "lambda$generalCommonUniforms$2()D", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$darkLessonBrightness(CallbackInfoReturnable<Double> callback) {
        if (ShaderDreamFog.zeroBrightness()) callback.setReturnValue(0.0);
    }
}
