package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurveShaders;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bends Sodium's terrain shader (see {@link HollowCurveShaders}). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader", remap = false)
public abstract class HollowCurveSodiumShaderMixin {
    @Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$bendTerrain(Identifier name, CallbackInfoReturnable<String> cir) {
        if (name.getPath().endsWith(".vsh")) cir.setReturnValue(HollowCurveShaders.sodium(cir.getReturnValue()));
    }
}
