package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Chunks, entities and block entities are culled where they are drawn, not where they are. */
@Mixin(Frustum.class)
public abstract class HollowCurveFrustumMixin {
    @Shadow private double camX;
    @Shadow private double camZ;

    // Every section and entity is tested each frame: two plain @ModifyArg create no objects, a @WrapOperation would box each number.

    @ModifyArg(method = "cubeInFrustum(DDDDDD)I", index = 1, at = @At(value = "INVOKE",
            target = "Lorg/joml/FrustumIntersection;intersectAab(FFFFFF)I", remap = false))
    private float agartha$liftBottom(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (!HollowCurve.active()) return minY;
        // The frustum may stand behind the camera (offsetFrustum); the curve is centred on the camera.
        float x = (float) (camX - HollowCurve.cameraX()), z = (float) (camZ - HollowCurve.cameraZ());
        return minY + HollowCurve.lowestLift(minX + x, minZ + z, maxX + x, maxZ + z);
    }

    @ModifyArg(method = "cubeInFrustum(DDDDDD)I", index = 4, at = @At(value = "INVOKE",
            target = "Lorg/joml/FrustumIntersection;intersectAab(FFFFFF)I", remap = false))
    private float agartha$liftTop(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (!HollowCurve.active()) return maxY;
        float x = (float) (camX - HollowCurve.cameraX()), z = (float) (camZ - HollowCurve.cameraZ());
        return maxY + HollowCurve.highestLift(minX + x, minZ + z, maxX + x, maxZ + z);
    }
}
