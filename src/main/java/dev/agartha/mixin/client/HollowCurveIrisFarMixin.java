package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import dev.agartha.client.sky.SkyFogOcclusion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shader packs hide the end of the loaded land in fog of their own sky colour, measured by the
 * {@code far} uniform. On curved land the far shore goes on from there, and that fog stood before it
 * as a pale bank. Open biomes report a larger {@code far}, which moves the fog out past the land;
 * hazy biomes keep theirs.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CameraUniforms", remap = false)
public abstract class HollowCurveIrisFarMixin {
    /** Packs raise distance / far to a high power, so this leaves about 1 % of the fog at the land's edge. */
    private static final float OPEN_FAR = 1.4F;

    @Inject(method = "getRenderDistanceInBlocks()I", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void agartha$openFar(CallbackInfoReturnable<Integer> callback) {
        if (!HollowCurve.active()) return;
        float open = 1.0F - SkyFogOcclusion.current();
        callback.setReturnValue(Math.round(callback.getReturnValueI() * (1.0F + (OPEN_FAR - 1.0F) * open)));
    }
}
