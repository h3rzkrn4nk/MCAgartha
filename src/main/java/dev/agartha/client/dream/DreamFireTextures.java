package dev.agartha.client.dream;

import dev.agartha.Agartha;
import net.minecraft.resources.Identifier;

/** Shared animated Dreamfire sprite identifiers for block models, particles, and HUD effects. */
public final class DreamFireTextures {
    public static final Identifier BLOCK_FLAME_0=id("block/fire_0");
    public static final Identifier BLOCK_FLAME_1=id("block/fire_1");
    public static final Identifier PARTICLE_FLAME_0=id("dream_fire_0");
    public static final Identifier PARTICLE_FLAME_1=id("dream_fire_1");

    private DreamFireTextures() {}

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(Agartha.MOD_ID,path); }
}