package dev.agartha.client.biome;

/**
 * The four kinds of fog a biome can have, by how far a player sees through them. Distances are shares of the biome fog
 * range, which is the view distance or 192 blocks, whichever is less.
 */
public enum FogDensity {
    /** Open air: the biome's own fog distances apply and the sky stays clear. */
    CLEAR(0.0F, 0.0F, 0.0F, 0.0F),
    /** A thin haze: distant land pales, the sky overhead stays visible. About 140 blocks. */
    HAZE(0.32F, 0.72F, 0.5F, 0.15F),
    /** Fog that hides the surroundings but not the next hill, and most of the sky. About 90 blocks. */
    MIST(0.14F, 0.46F, 0.92F, 0.78F),
    /** Thick fog: only what is near shows, and the Black Sun is a faint ring. About 50 blocks. */
    MURK(0.04F, 0.26F, 1.0F, 0.96F),
    /** The dream itself: a few steps of ground and nothing beyond, no sky at all. About 30 blocks. */
    SHROUD(0.0F, 0.15F, 1.0F, 1.0F);

    private final float near, far, lowSky, overhead;

    FogDensity(float near, float far, float lowSky, float overhead) {
        this.near = near;
        this.far = far;
        this.lowSky = lowSky;
        this.overhead = overhead;
    }

    /** Fraction of the remaining change to apply this frame, with a one-second time constant. */
    public static float fadeStep(float seconds) {
        return 1.0F - (float) Math.exp(-seconds);
    }

    /** Where the fog starts. */
    public float near() { return near; }
    /** Where the fog hides everything. */
    public float far() { return far; }
    /** How much of the sky near the horizon the fog hides, 0 to 1. */
    public float lowSky() { return lowSky; }
    /** How much of the sky straight up the fog hides, 0 to 1. */
    public float overhead() { return overhead; }
}
