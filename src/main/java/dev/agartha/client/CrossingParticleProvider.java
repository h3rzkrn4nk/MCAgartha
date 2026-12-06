package dev.agartha.client;

import dev.agartha.registry.AgarthaParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class CrossingParticleProvider {
    private CrossingParticleProvider() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(
                AgarthaParticles.RUNE.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                        new RuneParticle(level, x, y, z, xd, yd, zd, sprites, random)
        );
        event.registerSpriteSet(
                AgarthaParticles.LIGHT_SHAFT_TEAL.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd, random) ->
                        new LightShaftParticle(level, x, y, z, xd, yd, zd, sprites, random)
        );
    }

    private abstract static class CrossingParticle extends SimpleAnimatedParticle {
        private final int session = CrossingAnimation.particleSession();
        /** Only particles born during a crossing end with it; the same runes spawned by rituals,
         *  meditation and the Kindling burst (no crossing playing) live out their lifetime. */
        private final boolean crossing = CrossingAnimation.isActive();
        private final ClientLevel sourceLevel;

        CrossingParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, float gravity) {
            super(level, x, y, z, sprites, gravity);
            sourceLevel = level;
        }

        @Override public void tick() {
            if (crossing && !CrossingAnimation.shouldEmitParticles(session, sourceLevel)) {
                remove();
                return;
            }
            super.tick();
        }
    }

    private static final class RuneParticle extends CrossingParticle {
        private RuneParticle(
                ClientLevel level,
                double x,
                double y,
                double z,
                double xd,
                double yd,
                double zd,
                SpriteSet sprites,
                RandomSource random
        ) {
            super(level, x, y, z, sprites, -0.02F);
            this.xd = xd;
            this.yd = yd;
            this.zd = zd;
            this.lifetime = 48 + random.nextInt(24);
            this.quadSize = 0.22F + random.nextFloat() * 0.16F;
            this.setColor(0x7BEDE0);
            this.setFadeColor(0xE2C690);
            this.setSpriteFromAge(sprites);
        }
    }

    private static final class LightShaftParticle extends CrossingParticle {
        private LightShaftParticle(
                ClientLevel level,
                double x,
                double y,
                double z,
                double xd,
                double yd,
                double zd,
                SpriteSet sprites,
                RandomSource random
        ) {
            super(level, x, y, z, sprites, -0.01F);
            this.xd = xd;
            this.yd = Math.max(0.03, yd);
            this.zd = zd;
            this.lifetime = 36 + random.nextInt(20);
            this.quadSize = 0.34F + random.nextFloat() * 0.24F;
            this.setColor(0x83F7E5);
            this.setSpriteFromAge(sprites);
        }
    }
}
