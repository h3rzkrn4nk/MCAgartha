package dev.agartha.client;

import dev.agartha.registry.AgarthaParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Attack cues refresh every few ticks. Fade the last emission before it can obscure the next pattern. */
final class SunwardenParticle extends SimpleAnimatedParticle {
    private SunwardenParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites) {
        super(level, x, y, z, sprites, 0);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.lifetime = 4;
        this.setSpriteFromAge(sprites);
    }

    @Override public void tick() {
        super.tick();
        setAlpha(Math.clamp((lifetime - age) / 2F, 0F, 1F));
    }

    static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AgarthaParticles.SUN_FLAME.get(), sprites ->
                (type, level, x, y, z, xd, yd, zd, random) -> new SunwardenParticle(level, x, y, z, xd, yd, zd, sprites));
        event.registerSpriteSet(AgarthaParticles.SUN_SPARK.get(), sprites ->
                (type, level, x, y, z, xd, yd, zd, random) -> new SunwardenParticle(level, x, y, z, xd, yd, zd, sprites));
    }
}
