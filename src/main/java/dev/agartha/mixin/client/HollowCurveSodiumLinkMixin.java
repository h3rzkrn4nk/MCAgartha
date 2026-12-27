package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurveUniform;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium links its own programs, past {@link HollowCurveLinkMixin}. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.GlProgram$Builder", remap = false)
public abstract class HollowCurveSodiumLinkMixin {
    @Shadow @Final private int program;

    @Inject(method = "link", at = @At("RETURN"), remap = false, require = 0)
    private void agartha$connectHollowCurve(CallbackInfoReturnable<Object> cir) {
        HollowCurveUniform.connect(program);
    }
}
