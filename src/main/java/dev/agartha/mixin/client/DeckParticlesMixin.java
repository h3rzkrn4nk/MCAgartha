package dev.agartha.mixin.client;

import dev.agartha.client.WhaleDeckClient;
import java.util.function.BiConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flames, smoke and crackling of blocks on a whale's deck, which its blocks make in their plot, appear on the whale. */
@Mixin(ClientLevel.class)
abstract class DeckParticlesMixin {
    @Shadow
    public abstract void addParticle(ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd);

    @Shadow
    public abstract void addParticle(ParticleOptions particle, boolean force, double x, double y, double z, double xd, double yd, double zd);

    @Shadow
    public abstract void addAlwaysVisibleParticle(ParticleOptions particle, double x, double y, double z, double xd, double yd, double zd);

    @Shadow
    public abstract void addAlwaysVisibleParticle(ParticleOptions particle, boolean force, double x, double y, double z, double xd, double yd, double zd);

    @Shadow
    private void playSound(double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch,
            boolean distanceDelay, long seed) {}

    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(ParticleOptions particle, double x, double y, double z,
            double xd, double yd, double zd, CallbackInfo ci) {
        agartha$atWhale(x, y, z, xd, yd, zd, ci, (at, speed) -> addParticle(particle, at.x, at.y, at.z, speed.x, speed.y, speed.z));
    }

    @Inject(method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(ParticleOptions particle, boolean force, double x, double y, double z,
            double xd, double yd, double zd, CallbackInfo ci) {
        agartha$atWhale(x, y, z, xd, yd, zd, ci, (at, speed) -> addParticle(particle, force, at.x, at.y, at.z, speed.x, speed.y, speed.z));
    }

    @Inject(method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeckAlways(ParticleOptions particle, double x, double y, double z,
            double xd, double yd, double zd, CallbackInfo ci) {
        agartha$atWhale(x, y, z, xd, yd, zd, ci, (at, speed) -> addAlwaysVisibleParticle(particle, at.x, at.y, at.z, speed.x, speed.y, speed.z));
    }

    @Inject(method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeckAlways(ParticleOptions particle, boolean force, double x, double y, double z,
            double xd, double yd, double zd, CallbackInfo ci) {
        agartha$atWhale(x, y, z, xd, yd, zd, ci, (at, speed) -> addAlwaysVisibleParticle(particle, force, at.x, at.y, at.z, speed.x, speed.y, speed.z));
    }

    @Unique
    private static void agartha$atWhale(double x, double y, double z, double xd, double yd, double zd, CallbackInfo ci, BiConsumer<Vec3, Vec3> add) {
        Vec3 at = WhaleDeckClient.fromPlot(x, y, z);
        if (at == null) return;
        Vec3 speed = WhaleDeckClient.directionFromPlot(xd, yd, zd);
        ci.cancel();
        WhaleDeckClient.outsidePlot(() -> add.accept(at, speed));
    }

    @Inject(method = "playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V", at = @At("HEAD"), cancellable = true)
    private void agartha$whaleDeck(double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch,
            boolean distanceDelay, long seed, CallbackInfo ci) {
        Vec3 at = WhaleDeckClient.fromPlot(x, y, z);
        if (at == null) return;
        ci.cancel();
        WhaleDeckClient.outsidePlot(() -> playSound(at.x, at.y, at.z, sound, source, volume, pitch, distanceDelay, seed));
    }
}
