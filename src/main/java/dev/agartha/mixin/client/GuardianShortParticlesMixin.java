package dev.agartha.mixin.client;

import dev.agartha.client.dream.DreamClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In the Guardian fight, particles of past attacks (end rods, portal motes, soul flames) used
 * to drift for up to three seconds and blurred the next telegraph. Every particle there lives
 * at most {@link DreamClient#GUARDIAN_PARTICLE_LIFETIME} ticks and fades within it; telegraphs
 * are re-sent every few ticks, so they stay solid while they last.
 */
@Mixin(ParticleEngine.class)
public abstract class GuardianShortParticlesMixin {
    @Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"))
    private void agartha$shortGuardianParticles(Particle particle, CallbackInfo ci) {
        if (DreamClient.darkGuardianWorld())
            particle.setLifetime(DreamClient.guardianParticleLifetime(particle.getLifetime()));
    }
}
