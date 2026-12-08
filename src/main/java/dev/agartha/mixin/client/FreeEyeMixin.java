package dev.agartha.mixin.client;

import dev.agartha.entity.SpellEye;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla stops a player moving while the camera is on another entity. Looking through a free
 * {@link SpellEye} (the Seeker lesson's Far Eye) the player still walks and reports where they are.
 */
@Mixin(LocalPlayer.class)
public abstract class FreeEyeMixin {
    @Inject(method = "isControlledCamera", at = @At("HEAD"), cancellable = true)
    private void agartha$walkUnderTheEye(CallbackInfoReturnable<Boolean> cir) {
        if (Minecraft.getInstance().getCameraEntity() instanceof SpellEye eye && eye.freeBody()) cir.setReturnValue(true);
    }
}
