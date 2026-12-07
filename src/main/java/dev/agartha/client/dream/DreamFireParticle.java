package dev.agartha.client.dream;

import dev.agartha.registry.AgarthaParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Animated blue fire used by the advancing Fire-trial hazard. */
public final class DreamFireParticle extends SimpleAnimatedParticle {
    private DreamFireParticle(ClientLevel level,double x,double y,double z,double xd,double yd,double zd,
            SpriteSet sprites,RandomSource random) {
        super(level,x,y,z,sprites,-.015F);
        this.xd=xd;this.yd=yd;this.zd=zd;
        this.lifetime=18+random.nextInt(12);
        this.quadSize=.24F+random.nextFloat()*.18F;
        this.setSpriteFromAge(sprites);
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AgarthaParticles.DREAM_FIRE.get(),sprites ->
                (type,level,x,y,z,xd,yd,zd,random) -> new DreamFireParticle(level,x,y,z,xd,yd,zd,sprites,random));
    }
}