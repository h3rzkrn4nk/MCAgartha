package dev.agartha.mixin.client;

import dev.agartha.client.ExecutionerSwing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class ExecutionerSwingMixin {
    @Inject(method = "setupAttackAnimation", at = @At("HEAD"), cancellable = true)
    private void agartha$executioner(HumanoidRenderState state, CallbackInfo ci) {
        if (ExecutionerSwing.poseArms((HumanoidModel<?>) (Object) this, state)) ci.cancel();
    }
}
