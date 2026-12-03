package dev.agartha.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client effect toggles and the opt-in server debug trigger setting. */
public final class AgarthaConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.BooleanValue ATMOSPHERE_PARTICLES;
    public static final ModConfigSpec.BooleanValue CUSTOM_SKYBOX;
    public static final ModConfigSpec.BooleanValue BIOME_FOG;
    public static final ModConfigSpec.BooleanValue CROSSING_EFFECTS;
    public static final ModConfigSpec.BooleanValue SEAM_PORTAL;
    public static final ModConfigSpec.BooleanValue DEBUG_CROSSING_BLOCK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("effects");
        ATMOSPHERE_PARTICLES = builder
                .comment("Biome atmosphere particles: motes, sun shafts, ash, embers, vril rain, spring steam.")
                .define("atmosphere_particles", true);
        CUSTOM_SKYBOX = builder
                .comment("Agartha sky dome, clouds, sun and corona. When disabled the vanilla sky is rendered.")
                .define("custom_skybox", true);
        BIOME_FOG = builder
                .comment("Biome-specific fog distance and fog color.")
                .define("biome_fog", true);
        CROSSING_EFFECTS = builder
                .comment("Crossing and maw visual effects: fog, camera motion, overlays and particles.")
                .define("crossing_effects", true);
        SEAM_PORTAL = builder
                .comment("Polar Maw seams are a window up the other side's Maw to its sky,",
                        "instead of a flat painting. The painting stays under shader packs.")
                .define("seam_portal", true);
        builder.pop();
        SPEC = builder.build();

        ModConfigSpec.Builder serverBuilder = new ModConfigSpec.Builder();
        serverBuilder.push("debug");
        DEBUG_CROSSING_BLOCK = serverBuilder
                .comment("Allow operators to activate agartha:crossing_debug_trigger blocks.")
                .define("crossing_debug_block", false);
        serverBuilder.pop();
        SERVER_SPEC = serverBuilder.build();
    }

    private AgarthaConfig() {
    }

    public static boolean atmosphereParticles() {
        return ATMOSPHERE_PARTICLES.get();
    }

    public static boolean customSkybox() {
        return CUSTOM_SKYBOX.get();
    }

    public static boolean biomeFog() {
        return BIOME_FOG.get();
    }

    public static boolean crossingEffects() {
        return CROSSING_EFFECTS.get();
    }

    public static boolean seamPortal() {
        return SEAM_PORTAL.get();
    }

    public static boolean debugCrossingBlock() {
        return DEBUG_CROSSING_BLOCK.get();
    }
}
