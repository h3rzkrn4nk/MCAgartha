package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Guardian fight is almost unlit, which would hide the attack telegraphs and the falling
 * water. During the fight every particle is drawn at full brightness.
 */
@Mixin(Particle.class)
public abstract class GuardianBrightParticlesMixin {
    @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true)
    private void agartha$brightGuardianParticles(float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (DreamClient.darkGuardianWorld()) cir.setReturnValue(0xF000F0);
    }
}
