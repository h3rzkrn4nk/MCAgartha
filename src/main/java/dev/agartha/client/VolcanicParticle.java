package dev.agartha.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/** What volcanoes put in the air: falling flakes of ash, the column over a crater and the lava it throws. */
final class VolcanicParticle extends SimpleAnimatedParticle {
    private static final int GREY = 0x3C3533, PALE = 0x6B625E, LAVA = 0xFFE2B8, CRUST = 0xC8502A, EMBERS = 0xE0662C, FLAME = 0xFFA040;
    private final boolean glows;
    private final float growth, wind;
    private float thickness = 0.92F;
    /** Ticks a puff takes to lose the glow it started with. */
    private int cools;
    /** How light a grey it cools to. */
    private float shade = 1;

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

    /**
     * One puff of the column: it climbs, swelling and leaning with the wind; about 40 blocks from a rumbling crater
     * and twice as far with the {@code fury} of an eruption, which also lights it from below.
     */
    static VolcanicParticle plume(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random, float fury) {
        VolcanicParticle puff = new VolcanicParticle(level, x, y, z, sprites, random, -0.4F, 0.95F + 0.015F * Math.min(1, fury * 2),
                130 + (int) (70 * fury), 2 + 2.2F * fury, fury > 0 ? 3.2F : 1.6F, 0.005F, false);
        puff.yd = 0.3 + 0.2 * random.nextDouble() + 1.9 * fury * (0.4 + 0.6 * random.nextDouble());
        if (fury > 0) {
            double angle = random.nextDouble() * Math.PI * 2, out = 0.4 * fury * random.nextDouble();
            puff.xd = Math.cos(angle) * out;
            puff.zd = Math.sin(angle) * out;
            puff.shade = 0.8F + 0.9F * random.nextFloat();
            puff.cools = 30 + (int) (40 * fury * random.nextFloat());
            puff.setColor(EMBERS);
        }
        return puff;
    }

    /** The smoke behind a rock in flight, burning where it has just been. */
    static VolcanicParticle trail(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        VolcanicParticle puff = new VolcanicParticle(level, x, y, z, sprites, random, -0.02F, 0.9F, 34, 0.7F, 0.8F, 0.001F, false);
        puff.thickness = 0.7F;
        puff.cools = 12;
        puff.setColor(FLAME);
        return puff;
    }

    /** One gout of lava, thrown up and falling back: a splash, or with {@code fury} a part of the fountain. */
    static VolcanicParticle lava(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random, float fury) {
        float power = 0.35F + 1.75F * fury;
        VolcanicParticle gout = new VolcanicParticle(level, x, y, z, sprites, random, 1, 0.98F, 40 + (int) (50 * fury),
                0.3F + 1.3F * fury * random.nextFloat(), 0, 0, true);
        double angle = random.nextDouble() * Math.PI * 2, out = (0.03 + 0.3 * random.nextDouble()) * power;
        gout.xd = Math.cos(angle) * out;
        gout.zd = Math.sin(angle) * out;
        gout.yd = (0.7 + 0.75 * random.nextDouble()) * power;
        return gout;
    }

    @Override
    public void tick() {
        super.tick();
        xd += wind;
        float left = 1 - age / (float) lifetime;
        // Lava burns out by shrinking; ash thins out.
        setAlpha(glows ? 1 : Math.min(thickness, left * 3));
        if (age < cools) {
            float share = 1F / (cools - age + 1);
            setColor(rCol + ((GREY >> 16 & 0xFF) / 255F * shade - rCol) * share, gCol + ((GREY >> 8 & 0xFF) / 255F * shade - gCol) * share,
                    bCol + ((GREY & 0xFF) / 255F * shade - bCol) * share);
        }
    }

    @Override
    public float getQuadSize(float partial) {
        float gone = Math.min(1, (age + partial) / lifetime);
        return quadSize * (glows ? Math.min(1, (1 - gone) * 2.5F) : 1 + growth * gone);
    }

    @Override
    public int getLightCoords(float partial) {
        BlockPos pos = BlockPos.containing(x, y, z);
        return glows || age < cools || !level.hasChunkAt(pos) ? super.getLightCoords(partial) : LevelRenderer.getLightCoords(level, pos);
    }
}
