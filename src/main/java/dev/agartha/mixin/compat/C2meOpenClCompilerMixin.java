package dev.agartha.mixin.compat;

import dev.agartha.compat.C2meTerrainOpenCl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.accel.opencl.common.compiler.OpenCLCGenRegistry", remap = false)
abstract class C2meOpenClCompilerMixin {
    @Inject(method = "doCLGen", at = @At("HEAD"), cancellable = true)
    private static void agartha$emitDensity(@Coerce Object node, @Coerce Object context,
            String target, CallbackInfoReturnable<String> callback) {
        String source = C2meTerrainOpenCl.emit(node, context, target);
        if (source != null) {
            callback.setReturnValue(source);
        }
    }
}
