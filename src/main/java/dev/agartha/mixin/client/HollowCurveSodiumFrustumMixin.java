package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Sodium's frustum, tested where the bent chunks are drawn. Its coordinates are relative to the camera. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.viewport.frustum.SimpleFrustum", remap = false)
public abstract class HollowCurveSodiumFrustumMixin {
    @ModifyVariable(method = "testAab", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0)
    private float agartha$lowerEdge(float value, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return HollowCurve.active() ? value + HollowCurve.lowestLift(minX, minZ, maxX, maxZ) : value;
    }

    @ModifyVariable(method = "testAab", at = @At("HEAD"), argsOnly = true, ordinal = 4, remap = false, require = 0)
    private float agartha$upperEdge(float value, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return HollowCurve.active() ? value + HollowCurve.highestLift(minX, minZ, maxX, maxZ) : value;
    }
}
