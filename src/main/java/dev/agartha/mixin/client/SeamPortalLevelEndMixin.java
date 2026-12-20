package dev.agartha.mixin.client;

import dev.agartha.client.seam.SeamPortalRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The Maw seam window is drawn when the level is finished so it overlays the translucent
 * return glass; shader packs also composite at the end of renderLevel.
 */
@Mixin(LevelRenderer.class)
public abstract class SeamPortalLevelEndMixin {
    /** A sky deferred for a shader pack belongs to one frame only. */
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void agartha$clearPendingSky(CallbackInfo ci) {
        dev.agartha.client.sky.AgarthaSkyboxRenderer.clearPendingSky();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void agartha$drawSeamPortalAfterLevel(CallbackInfo ci) {
        SeamPortalRenderer.renderAfterLevel();
    }
}
