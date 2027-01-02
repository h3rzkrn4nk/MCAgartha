package dev.agartha.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.agartha.entity.SkyWhale;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** DH fades every vanilla pixel into the LOD behind it, including entities in open air. */
@Pseudo
@Mixin(targets = {
        "com.seibel.distanthorizons.common.render.blaze.postProcessing.BlazeVanillaFadeRenderer",
        "com.seibel.distanthorizons.common.render.openGl.postProcessing.fade.GlDhVanillaFadeShader"
}, remap = false)
public abstract class DistantHorizonsWhaleFadeMixin {
    @ModifyExpressionValue(method = {"render", "onApplyUniforms"}, at = @At(value = "INVOKE",
            target = "Lcom/seibel/distanthorizons/core/util/RenderUtil;getNearClipPlaneInBlocks()F"),
            require = 0, remap = false)
    private float agartha$keepWhaleInFrontOfLods(float nearClip) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (!camera.isDetached() || camera.entity() == null || !(camera.entity().getVehicle() instanceof SkyWhale whale)) {
            return nearClip;
        }
        // Both DH backends start the vanilla fade at (nearClip + 16) * 1.5. Keep the whole
        // whale inside that distance without changing where DH draws the terrain itself.
        double clear = camera.position().distanceTo(whale.position()) + SkyWhale.SHADOW_LENGTH / 2 + 8;
        return Math.max(nearClip, (float) (clear / 1.5 - 16));
    }
}
