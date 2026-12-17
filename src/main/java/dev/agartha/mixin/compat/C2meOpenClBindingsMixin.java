package dev.agartha.mixin.compat;

import dev.agartha.compat.C2meTerrainOpenCl;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.accel.opencl.common.compiler.OpenCLCGen$ContextImpl", remap = false)
abstract class C2meOpenClBindingsMixin {
    @Shadow @Final private Reference2IntLinkedOpenHashMap<Object> globalDynamicDataOffsets;
    @Unique private int agartha$terrainStart = Integer.MAX_VALUE;

    // C2ME .103 compiles erosion, then depth, before the surface and final density.
    // Keep every slot reachable up to this point padded, including reused dependencies.
    @Inject(method = "compileBinding", at = @At("RETURN"))
    private void agartha$markAquiferEnd(@Coerce Object node, String id, CallbackInfo callback) {
        if (id.equals("depth")) agartha$terrainStart = globalDynamicDataOffsets.size();
    }

    @Inject(method = "build", at = @At("HEAD"))
    private void agartha$markTerrainColumns(CallbackInfoReturnable<?> callback) {
        C2meTerrainOpenCl.markTerrainColumns(globalDynamicDataOffsets, agartha$terrainStart);
    }
}
