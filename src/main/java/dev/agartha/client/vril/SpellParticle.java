package dev.agartha.client.vril;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.RandomSource;

/** A short-lived spell mote: animated through its sprite set, drifting and fading. */
final class SpellParticle extends SimpleAnimatedParticle {
    SpellParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites, RandomSource random, int color, int fadeColor) {
        super(level, x, y, z, sprites, 0F);
        this.xd = xd + (random.nextFloat() - 0.5F) * 0.02F;
        this.yd = yd + random.nextFloat() * 0.02F;
        this.zd = zd + (random.nextFloat() - 0.5F) * 0.02F;
        this.lifetime = 14 + random.nextInt(10);
        this.quadSize = 0.10F + random.nextFloat() * 0.06F;
        this.setColor(color);
        this.setFadeColor(fadeColor);
        this.setSpriteFromAge(sprites);
    }
}
