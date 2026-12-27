package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sodium's frustum, tested where the bent chunks are drawn. Its coordinates are relative to the camera. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.viewport.frustum.SimpleFrustum", remap = false)
public abstract class HollowCurveSodiumFrustumMixin {
    /** Sodium's Viewport.CHUNK_SECTION_PADDED_RADIUS. */
    private static final float SECTION_RADIUS = 9.125F;

    @Shadow public abstract boolean testAab(float minX, float minY, float minZ, float maxX, float maxY, float maxZ);

    @Inject(method = "testSection", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$testBentSection(float x, float y, float z, CallbackInfoReturnable<Boolean> cir) {
        if (HollowCurve.active()) cir.setReturnValue(agartha$testCube(x, y, z, SECTION_RADIUS));
    }

    @Inject(method = "testSectionExpanded", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void agartha$testBentSectionExpanded(float x, float y, float z, float radius, CallbackInfoReturnable<Boolean> cir) {
        if (HollowCurve.active()) cir.setReturnValue(agartha$testCube(x, y, z, Math.max(radius, SECTION_RADIUS)));
    }

    private boolean agartha$testCube(float x, float y, float z, float radius) {
        return testAab(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
    }

    @ModifyVariable(method = {"testAab", "intersectAab"}, at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0)
    private float agartha$lowerEdge(float value, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return HollowCurve.active() ? value + HollowCurve.lowestLift(minX, minZ, maxX, maxZ) : value;
    }

    @ModifyVariable(method = {"testAab", "intersectAab"}, at = @At("HEAD"), argsOnly = true, ordinal = 4, remap = false, require = 0)
    private float agartha$upperEdge(float value, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return HollowCurve.active() ? value + HollowCurve.highestLift(minX, minZ, maxX, maxZ) : value;
    }
}
