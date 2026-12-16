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
    public static final ModConfigSpec.BooleanValue CORRUPTION_EFFECTS;
    public static final ModConfigSpec.BooleanValue SHADER_BIOME_FOG;
    public static final ModConfigSpec.BooleanValue LEYLINE_SPARKS;
    public static final ModConfigSpec.BooleanValue HIDE_UNBOUND_EFFECTS;
    public static final ModConfigSpec.BooleanValue DEBUG_CROSSING_BLOCK;
    public static final ModConfigSpec.BooleanValue WAYSHRINE_TEACHES_ALL;
    public static final ModConfigSpec.DoubleValue DREAM_CHANCE;
    public static final ModConfigSpec.DoubleValue LESSON_DREAM_CHANCE;
    public static final ModConfigSpec.DoubleValue DREAM_VRIL_COST;
    public static final ModConfigSpec.IntValue DREAM_ATTUNEMENT_COST;
    public static final ModConfigSpec.DoubleValue DREAM_CORRUPTION_COST;
    public static final ModConfigSpec.IntValue HOSTILE_MOB_CAP;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.translation("agartha.configuration.effects").push("effects");
        ATMOSPHERE_PARTICLES = builder
                .comment("Biome atmosphere particles: motes, sun shafts, ash, embers, vril rain, spring steam.")
                .translation("agartha.configuration.atmosphere_particles")
                .define("atmosphere_particles", true);
        CUSTOM_SKYBOX = builder
                .comment("Agartha sky dome, clouds, sun and corona. When disabled the vanilla sky is rendered.")
                .translation("agartha.configuration.custom_skybox")
                .define("custom_skybox", true);
        BIOME_FOG = builder
                .comment("Biome-specific fog distance and fog color.")
                .translation("agartha.configuration.biome_fog")
                .define("biome_fog", true);
        CROSSING_EFFECTS = builder
                .comment("Crossing and maw visual effects: fog, camera motion, overlays and particles.")
                .translation("agartha.configuration.crossing_effects")
                .define("crossing_effects", true);
        SEAM_PORTAL = builder
                .comment("Polar Maw seams are a window up the other side's Maw to its sky,",
                        "instead of a flat painting.")
                .translation("agartha.configuration.seam_portal")
                .define("seam_portal", true);
        CORRUPTION_EFFECTS = builder
                .comment("Corruption cues while Touched: the screen-edge overlay and occasional whispers.")
                .translation("agartha.configuration.corruption_effects")
                .define("corruption_effects", true);
        SHADER_BIOME_FOG = builder
                .comment("Under a shader pack, hazy biomes (Mistwood, Foggy Hills, the Dreaming biomes,",
                        "Azure Caverns) pass their fog to the pack. Needs biome_fog.")
                .translation("agartha.configuration.shader_biome_fog")
                .define("shader_biome_fog", true);
        LEYLINE_SPARKS = builder
                .comment("Violet sparks rising from leylines and their node wells.")
                .translation("agartha.configuration.leyline_sparks")
                .define("leyline_sparks", true);
        HIDE_UNBOUND_EFFECTS = builder
                .comment("Glyph wheel: hide Effects that don't bind with the chosen Form instead of showing them locked.",
                        "Also toggled on a kindled Wayshrine's Inscribe tab.")
                .translation("agartha.configuration.hide_unbound_effects")
                .define("hide_unbound_effects", false);
        builder.pop();
        SPEC = builder.build();

        ModConfigSpec.Builder serverBuilder = new ModConfigSpec.Builder();
        serverBuilder.translation("agartha.configuration.debug").push("debug");
        DEBUG_CROSSING_BLOCK = serverBuilder
                .comment("Allow operators to activate agartha:crossing_debug_trigger blocks.")
                .translation("agartha.configuration.crossing_debug_block")
                .define("crossing_debug_block", false);
        serverBuilder.pop();
        serverBuilder.translation("agartha.configuration.shrines").push("shrines");
        WAYSHRINE_TEACHES_ALL = serverBuilder
                .comment("Shrines teach every Path's shrine glyphs, as before the faction shrines (Hollow Altar, Waystone, Star Lens) generated.")
                .translation("agartha.configuration.wayshrine_teaches_all")
                .define("wayshrine_teaches_all", false);
        serverBuilder.pop();
        serverBuilder.push("guardian_prototype");
        DREAM_CHANCE = serverBuilder.comment("Chance per eligible night (0..1). Operator chance off bypasses this roll.")
                .defineInRange("dream_chance", 0.25, 0.0, 1.0);
        LESSON_DREAM_CHANCE = serverBuilder.comment("Chance per sleep of a lesson dream (0..1), when one of the sleeper's active Paths",
                        "still has a dream glyph to teach at their tier. Recent meditation increases this chance.",
                        "Rolled before the trial dream; failing a lesson costs nothing.")
                .defineInRange("lesson_dream_chance", 0.15, 0.0, 1.0);
        DREAM_VRIL_COST = serverBuilder.comment("Fraction of current Vril drained on trial or Guardian defeat.")
                .defineInRange("failure_vril_fraction", 0.05, 0.0, 1.0);
        DREAM_ATTUNEMENT_COST = serverBuilder.comment("Available attunement spent on trial failure; lifetime earned is preserved.")
                .defineInRange("failure_attunement", 2, 0, 100);
        DREAM_CORRUPTION_COST = serverBuilder.comment("Corruption fraction gained on trial failure, clamped to existing Vril rules.")
                .defineInRange("failure_corruption", 0.02, 0.0, 1.0);
        serverBuilder.pop();
        serverBuilder.translation("agartha.configuration.spawning").push("spawning");
        HOSTILE_MOB_CAP = serverBuilder
                .comment("Maximum number of hostile (monster-category) mobs present in the Agartha dimension.",
                        "Ambient spawns (natural, chunk generation, spawners, structures) are refused at or above the cap.",
                        "Commands, spawn eggs and dispensers are exempt, as are mobs that arrived by other means.",
                        "70 matches vanilla's per-player monster cap. 0 disables the cap.")
                .translation("agartha.configuration.hostile_mob_cap")
                .defineInRange("hostile_mob_cap", 70, 0, 1000);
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

    public static boolean corruptionEffects() {
        return CORRUPTION_EFFECTS.get();
    }

    public static boolean shaderBiomeFog() {
        return SHADER_BIOME_FOG.get();
    }

    public static boolean leylineSparks() {
        return LEYLINE_SPARKS.get();
    }

    public static boolean hideUnboundEffects() {
        return HIDE_UNBOUND_EFFECTS.get();
    }

    public static void setHideUnboundEffects(boolean hide) {
        HIDE_UNBOUND_EFFECTS.set(hide);
        HIDE_UNBOUND_EFFECTS.save();
    }

    /** Whether any shrine teaches every Path's glyphs; false (shrine-specific lessons) before the
     *  server config loads. */
    public static boolean wayshrineTeachesAll() {
        return SERVER_SPEC.isLoaded() && WAYSHRINE_TEACHES_ALL.get();
    }

    public static boolean debugCrossingBlock() {
        return DEBUG_CROSSING_BLOCK.get();
    }

    /** Whether the story quests run. They are unfinished, so players have no setting for them: only
     *  the {@code -Dagartha.quests=true} development flag and the quest validation turn them on. */
    public static boolean questsEnabled() {
        return Boolean.getBoolean("agartha.quests")
                || System.getProperty("agartha.validate", "").contains("quest");
    }

    /** The hostile mob cap for the Agartha dimension (0 disables it); 70 before the server config loads. */
    public static int hostileMobCap() {
        return SERVER_SPEC.isLoaded() ? HOSTILE_MOB_CAP.get() : 70;
    }
}
