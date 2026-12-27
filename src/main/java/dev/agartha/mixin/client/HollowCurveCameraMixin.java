package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The curve is centred on the camera; culling needs it before the frame is drawn. */
@Mixin(LevelRenderer.class)
public abstract class HollowCurveCameraMixin {
    @Inject(method = "prepareCullFrustum", at = @At("HEAD"))
    private void agartha$centreHollowCurve(Vec3 camera, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
        HollowCurve.setCamera(camera.x, camera.z);
    }
}
