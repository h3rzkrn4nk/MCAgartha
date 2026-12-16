package dev.agartha.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.agartha.compat.C2meTerrainOpenCl;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.ishland.c2me.opts.accel.opencl.common.compiler.GeneratedCLSource", remap = false)
abstract class C2meOpenClAquiferMixin {
    @Shadow @Final private Reference2IntLinkedOpenHashMap<Object> globalDynamicDataOffsets;
    @Unique private volatile String agartha$aquiferSource;

    @ModifyReturnValue(method = "getGeneratedSource", at = @At("RETURN"))
    private String agartha$bindAquiferColumns(String source) {
        String patched = agartha$aquiferSource;
        if (patched == null) {
            patched = C2meTerrainOpenCl.bindAquiferColumns(source, globalDynamicDataOffsets);
            agartha$aquiferSource = patched;
        }
        return patched;
    }
}
