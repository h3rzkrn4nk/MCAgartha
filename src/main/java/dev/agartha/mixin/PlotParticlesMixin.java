package dev.agartha.mixin;

import dev.agartha.entity.WhalePlots;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Particles in the plots of whale decks are seen at the whale. */
@Mixin(ServerLevel.class)
abstract class PlotParticlesMixin {
    @Inject(method = "sendParticles(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDIDDDD)I", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow, double x, double y, double z,
            int count, double xDist, double yDist, double zDist, double speed, CallbackInfoReturnable<Integer> cir) {
        if (!WhalePlots.is((ServerLevel) (Object) this)) return;
        WhalePlots.forward(x, y, z, 32, new ClientboundLevelParticlesPacket(particle, overrideLimiter, alwaysShow, x, y, z,
                (float) xDist, (float) yDist, (float) zDist, (float) speed, count));
        cir.setReturnValue(0);
    }
}
