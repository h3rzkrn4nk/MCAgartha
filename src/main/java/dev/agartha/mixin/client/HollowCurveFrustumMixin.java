package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.FrustumIntersection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Chunks, entities and block entities are culled where they are drawn, not where they are. */
@Mixin(Frustum.class)
public abstract class HollowCurveFrustumMixin {
    @Shadow private double camX;
    @Shadow private double camZ;

    @WrapOperation(method = "cubeInFrustum(DDDDDD)I", at = @At(value = "INVOKE",
            target = "Lorg/joml/FrustumIntersection;intersectAab(FFFFFF)I", remap = false))
    private int agartha$cullBent(FrustumIntersection frustum, float minX, float minY, float minZ,
                                 float maxX, float maxY, float maxZ, Operation<Integer> original) {
        if (HollowCurve.active()) {
            // The frustum may stand behind the camera (offsetFrustum); the curve is centred on the camera.
            float x = (float) (camX - HollowCurve.cameraX()), z = (float) (camZ - HollowCurve.cameraZ());
            minY += HollowCurve.lowestLift(minX + x, minZ + z, maxX + x, maxZ + z);
            maxY += HollowCurve.highestLift(minX + x, minZ + z, maxX + x, maxZ + z);
        }
        return original.call(frustum, minX, minY, minZ, maxX, maxY, maxZ);
    }
}
