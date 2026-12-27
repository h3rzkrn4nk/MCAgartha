package dev.agartha.mixin.client;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.agartha.client.hollow.HollowCurveUniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla and Iris link their programs here; a bent one needs the curve's uniform buffer. */
@Mixin(GlStateManager.class)
public abstract class HollowCurveLinkMixin {
    @Inject(method = "glLinkProgram", at = @At("TAIL"))
    private static void agartha$connectHollowCurve(int program, CallbackInfo ci) {
        HollowCurveUniform.connect(program);
    }
}
