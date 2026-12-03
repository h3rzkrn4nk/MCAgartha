package dev.agartha.mixin.client;

import dev.agartha.client.sky.AgarthaSkyboxRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
public abstract class IrisSkyCompositeMixin {
    // Pack deferred/composite programs can generate the entire sky without sampling the sky draw.
    @Inject(method = "finalizeLevelRendering()V", at = @At("RETURN"))
    private void agartha$drawSkyAfterShaders(CallbackInfo ci) {
        AgarthaSkyboxRenderer.renderAfterShaders(this);
    }
}
