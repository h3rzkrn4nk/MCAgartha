package dev.agartha.mixin.client;

import dev.agartha.client.seam.SeamPortalRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Under a shader pack the Maw seam window is drawn when the level is finished: Iris
 * composites the frame at the end of renderLevel, after every render stage event, and its
 * final pass would cover anything drawn earlier. Without a pack nothing is pending.
 */
@Mixin(LevelRenderer.class)
public abstract class SeamPortalLevelEndMixin {
    /** A sky deferred for a shader pack belongs to one frame only. */
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void agartha$clearPendingSky(CallbackInfo ci) {
        dev.agartha.client.sky.AgarthaSkyboxRenderer.clearPendingSky();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void agartha$drawSeamPortalAfterShaders(CallbackInfo ci) {
        SeamPortalRenderer.renderAfterLevel();
    }
}
