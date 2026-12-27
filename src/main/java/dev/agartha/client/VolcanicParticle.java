package dev.agartha.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/** What volcanoes put in the air: falling flakes of ash, the column over a crater and the lava it throws. */
final class VolcanicParticle extends SimpleAnimatedParticle {
    private static final int GREY = 0x3C3533, PALE = 0x6B625E, LAVA = 0xFFE2B8, CRUST = 0xC8502A;
    private final boolean glows;
    private final float growth, wind;

    private VolcanicParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random,
            float gravity, float friction, int lifetime, float size, float growth, float wind, boolean glows) {
        super(level, x, y, z, sprites, gravity);
        this.friction = friction;
        this.lifetime = lifetime + random.nextInt(lifetime / 3);
        this.quadSize = size * (0.7F + 0.6F * random.nextFloat());
        this.growth = growth;
        this.wind = wind;
        this.glows = glows;
        this.hasPhysics = false;
        setColor(glows ? LAVA : GREY);
        setFadeColor(glows ? CRUST : PALE);
        setSpriteFromAge(sprites);
    }

    /** Ash fall: a flake sinking slowly. */
    static VolcanicParticle flake(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        VolcanicParticle flake = new VolcanicParticle(level, x, y, z, sprites, random, 0.14F, 0.91F, 110, 0.10F, 0, 0.002F, false);
        // The sprite is dark already.
        flake.setColor(0xF0E8E4);
        flake.setFadeColor(0xF0E8E4);
        return flake;
    }

    /** One puff of the column: it climbs about 40 blocks, swelling and leaning with the wind. */
    static VolcanicParticle plume(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        VolcanicParticle puff = new VolcanicParticle(level, x, y, z, sprites, random, -0.4F, 0.95F, 130, 2.0F, 1.6F, 0.005F, false);
        puff.yd = 0.3 + 0.2 * random.nextDouble();
        return puff;
    }

    /** One gout of lava, thrown up and falling back. */
    static VolcanicParticle lava(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        VolcanicParticle gout = new VolcanicParticle(level, x, y, z, sprites, random, 1, 0.98F, 50, 0.55F, 0, 0, true);
        double angle = random.nextDouble() * Math.PI * 2, out = 0.05 + 0.25 * random.nextDouble();
        gout.xd = Math.cos(angle) * out;
        gout.zd = Math.sin(angle) * out;
        gout.yd = 0.7 + 0.6 * random.nextDouble();
        return gout;
    }

    @Override
    public void tick() {
        super.tick();
        xd += wind;
        float left = 1 - age / (float) lifetime;
        setAlpha(Math.min(glows ? 1 : 0.92F, left * 3));
    }

    @Override
    public float getQuadSize(float partial) {
        return quadSize * (1 + growth * (age + partial) / lifetime);
    }

    @Override
    public int getLightCoords(float partial) {
        BlockPos pos = BlockPos.containing(x, y, z);
        return glows || !level.hasChunkAt(pos) ? super.getLightCoords(partial) : LevelRenderer.getLightCoords(level, pos);
    }
}
