package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurveShaders;
import java.util.LinkedHashMap;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bends every shader pack's world and shadow programs after Iris has translated them. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.transform.TransformPatcher", remap = false)
public abstract class HollowCurveIrisShaderMixin {
    @Inject(method = {"patchVanilla", "patchSodium"}, at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$bendPackShaders(CallbackInfoReturnable<Map<Object, String>> cir) {
        Map<Object, String> stages = cir.getReturnValue();
        if (stages == null) return;
        // Iris caches the map it returned, so leave that one as it is.
        Map<Object, String> bent = new LinkedHashMap<>(stages);
        bent.replaceAll((stage, source) -> source != null && "VERTEX".equals(((Enum<?>) stage).name())
                ? HollowCurveShaders.iris(source) : source);
        cir.setReturnValue(bent);
    }
}
