package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderBiomeFog;
import dev.agartha.client.compat.ShaderNight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Packs fog distant terrain (Distant Horizons LODs included) toward their own night
 * horizon colour, a fixed pale blue that Agartha's fog colour cannot reach; it showed as
 * a light band under the black night sky. The Darkness fog uniform is raised so far
 * terrain fades to black instead (see {@link ShaderNight#fogFactor()}). Sky pixels are
 * not fogged. Hazy biomes' fog uses the same uniform
 * ({@link ShaderBiomeFog#darknessFog()}), and so does the dreams' fog
 * ({@link dev.agartha.client.compat.ShaderDreamFog}). A real Darkness effect still wins when stronger.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisNightFogMixin {
    @Inject(method = "getDarknessFactor()F", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$nightFog(CallbackInfoReturnable<Float> callback) {
        float fog = Math.max(Math.max(ShaderNight.fogFactor(), ShaderBiomeFog.darknessFog()),
                dev.agartha.client.compat.ShaderDreamFog.darknessFog());
        if (fog > callback.getReturnValueF()) callback.setReturnValue(fog);
    }
}
