package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.opengl.GlProgram;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla warns about every uniform block its pipelines do not list; the curve's is bound by us. */
@Mixin(GlProgram.class)
public abstract class HollowCurveUniformNoticeMixin {
    @WrapWithCondition(method = "setupUniforms", at = @At(value = "INVOKE",
            target = "Lorg/slf4j/Logger;warn(Ljava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V", remap = false))
    private boolean agartha$knownBlock(Logger logger, String message, Object first, Object second) {
        return !"AgarthaHollow".equals(first);
    }
}
