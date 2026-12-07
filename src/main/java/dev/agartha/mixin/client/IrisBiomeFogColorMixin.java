package dev.agartha.mixin.client;

import dev.agartha.client.compat.ShaderBiomeFog;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feeds the dreams' and the hazy biomes' fog colour to the shader fogColor uniform (see {@link ShaderBiomeFog}). */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CapturedRenderingState", remap = false)
public abstract class IrisBiomeFogColorMixin {
    @Inject(method = "getFogColor()Lorg/joml/Vector3d;", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void agartha$biomeFogColor(CallbackInfoReturnable<Vector3d> callback) {
        float[] dream = dev.agartha.client.compat.ShaderDreamFog.color();
        if (dream != null) {
            callback.setReturnValue(new Vector3d(dream[0], dream[1], dream[2]));
            return;
        }
        float s = ShaderBiomeFog.strength();
        if (s <= 0.0F) return;
        Vector3d base = callback.getReturnValue();
        float[] fog = ShaderBiomeFog.color();
        callback.setReturnValue(new Vector3d(
                base.x + (fog[0] - base.x) * s,
                base.y + (fog[1] - base.y) * s,
                base.z + (fog[2] - base.z) * s));
    }
}
