package dev.agartha.mixin.client;

import dev.agartha.client.hollow.HollowCurve;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The curve is centred on the camera; culling needs it before the frame is drawn. */
@Mixin(LevelRenderer.class)
public abstract class HollowCurveCameraMixin {
    @Inject(method = "cullTerrain", at = @At("HEAD"))
    private void agartha$centreHollowCurve(Camera camera, Frustum frustum, boolean spectator, CallbackInfo ci) {
        HollowCurve.setCamera(camera.position().x, camera.position().z);
    }
}
