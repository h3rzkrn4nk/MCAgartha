package dev.agartha.config;

import dev.agartha.boss.DreamBalance;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client effect toggles and the opt-in server debug trigger setting. */
public final class AgarthaConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec.BooleanValue ATMOSPHERE_PARTICLES;
    public static final ModConfigSpec.BooleanValue CUSTOM_SKYBOX;
    public static final ModConfigSpec.DoubleValue HOLLOW_CURVATURE;
    public static final ModConfigSpec.BooleanValue BIOME_FOG;
    public static final ModConfigSpec.BooleanValue PLANTS_3D;
    public static final ModConfigSpec.IntValue PLANTS_3D_DISTANCE;
    public static final ModConfigSpec.BooleanValue CROSSING_EFFECTS;
    public static final ModConfigSpec.BooleanValue SEAM_PORTAL;
    public static final ModConfigSpec.BooleanValue CORRUPTION_EFFECTS;
    public static final ModConfigSpec.BooleanValue SHADER_BIOME_FOG;
    public static final ModConfigSpec.BooleanValue LEYLINE_SPARKS;
    public static final ModConfigSpec.BooleanValue BOSS_MARKERS;
    public static final ModConfigSpec.BooleanValue BOSS_MUSIC;
    public static final ModConfigSpec.BooleanValue AGARTHA_MUSIC;
    public static final ModConfigSpec.BooleanValue VANILLA_MUSIC;
    public static final ModConfigSpec.IntValue VANILLA_MIX;
    public static final ModConfigSpec.BooleanValue NOW_PLAYING_IN_CHAT;
    public static final ModConfigSpec.BooleanValue HIDE_UNBOUND_EFFECTS;
    public static final ModConfigSpec.BooleanValue JOURNAL_HINTS;
    public static final ModConfigSpec.BooleanValue SHOW_DISCOVERIES;
    /** The categories of the client settings menu, by the end of their translation key. The file keeps all of these settings
     *  but the music under "effects", so that nobody's choices are lost. The music also has a page for each playlist:
     *  {@link MusicSettings#PAGES}. */
    public static final Map<String, List<ModConfigSpec.ConfigValue<?>>> CATEGORIES = new LinkedHashMap<>();
    public static final ModConfigSpec.BooleanValue DEBUG_CROSSING_BLOCK;
    public static final ModConfigSpec.BooleanValue VRIL_REGENERATION_ELSEWHERE;
    public static final ModConfigSpec.BooleanValue WAYSHRINE_TEACHES_ALL;
    public static final ModConfigSpec.DoubleValue DREAM_CHANCE;
    public static final ModConfigSpec.DoubleValue LESSON_DREAM_CHANCE;
    public static final ModConfigSpec.DoubleValue DREAM_VRIL_COST;
    public static final ModConfigSpec.IntValue DREAM_ATTUNEMENT_COST;
    public static final ModConfigSpec.DoubleValue DREAM_CORRUPTION_COST;
    public static final ModConfigSpec.IntValue HOSTILE_MOB_CAP;
    public static final ModConfigSpec.BooleanValue HAMLET_RAIDS;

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
        HOLLOW_CURVATURE = builder
                .comment("How strongly distant land in Agartha curves up toward the far shore, as on the inside of a sphere.",
                        "Visual only. 0 draws it flat, 1 is the default. Stays flat while Distant Horizons or Voxy is installed.")
                .translation("agartha.configuration.hollow_curvature")
                .defineInRange("hollow_curvature", 1.0, 0.0, 2.0);
        BIOME_FOG = builder
                .comment("Biome-specific fog distance and fog color.")
                .translation("agartha.configuration.biome_fog")
                .define("biome_fog", true);
        PLANTS_3D = builder
                .comment("Agartha's small plants as 3D models: flowers, grasses, mushrooms, roots and passionfruit vines. In Agartha, Minecraft's own small plants too.",
                        "When disabled they are flat pictures that cross, like Minecraft's own, which is also less work for the graphics card.")
                .translation("agartha.configuration.plants_3d")
                .define("plants_3d", true);
        PLANTS_3D_DISTANCE = builder
                .comment("How many blocks away plants in Agartha keep all their detail, by whole chunks. Up to twice as far they are simpler models, beyond that pictures of themselves.",
                        "Higher values cost frame rate. Only counts while plants_3d is on.")
                .translation("agartha.configuration.plants_3d_distance")
                .defineInRange("plants_3d_distance", 40, 16, 256);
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
        BOSS_MARKERS = builder
                .comment("Show boss attacks and safe zones on the floor: red to leave, teal to stand in, dashed yellow to jump.",
                        "Shown at every particle setting. When disabled only the particles warn.")
                .translation("agartha.configuration.boss_markers")
                .define("boss_markers", true);
        BOSS_MUSIC = builder
                .comment("Loop the theme for the current boss phase in Agartha. When disabled the music of the area goes on.")
                .translation("agartha.configuration.boss_music")
                .define("boss_music", true);
        HIDE_UNBOUND_EFFECTS = builder
                .comment("Glyph wheel: hide Effects that don't bind with the chosen Form instead of showing them locked.",
                        "Also toggled on a kindled Wayshrine's Inscribe tab.")
                .translation("agartha.configuration.hide_unbound_effects")
                .define("hide_unbound_effects", false);
        JOURNAL_HINTS = builder
                .comment("Journal (J): show a vague hint about where to go next. Also toggled in the journal itself (H).")
                .translation("agartha.configuration.journal_hints")
                .define("journal_hints", false);
        SHOW_DISCOVERIES = builder
                .comment("Say \"New in your journal\" above the hotbar when you find a new biome or creature.",
                        "When disabled the journal still records them.")
                .translation("agartha.configuration.show_discoveries")
                .define("show_discoveries", true);
        builder.pop();
        CATEGORIES.put("world", List.of(PLANTS_3D, PLANTS_3D_DISTANCE, CUSTOM_SKYBOX, HOLLOW_CURVATURE, BIOME_FOG, SHADER_BIOME_FOG));
        CATEGORIES.put("effects", List.of(ATMOSPHERE_PARTICLES, LEYLINE_SPARKS, CORRUPTION_EFFECTS, CROSSING_EFFECTS, SEAM_PORTAL));
        CATEGORIES.put("interface", List.of(BOSS_MARKERS, SHOW_DISCOVERIES, JOURNAL_HINTS, HIDE_UNBOUND_EFFECTS));
        builder.comment("Which music plays in Agartha. Changes apply at once.")
                .translation("agartha.configuration.music").push("music");
        AGARTHA_MUSIC = builder
                .comment("Play the music written for Agartha, boss themes included.")
                .translation("agartha.configuration.agartha_music")
                .define("agartha_music", true);
        VANILLA_MUSIC = builder
                .comment("Play pieces from Minecraft's own soundtrack in Agartha.")
                .translation("agartha.configuration.vanilla_music")
                .define("vanilla_music", true);
        VANILLA_MIX = builder
                .comment("How many percent of the pieces on land, at sea and in caves are Minecraft's: 0 for none, 100 for all.",
                        "Only counts while both kinds of music are on.")
                .translation("agartha.configuration.vanilla_mix")
                .defineInRange("vanilla_mix", 25, 0, 100);
        NOW_PLAYING_IN_CHAT = builder
                .comment("Say \"Now playing\" and the name of the piece in chat whenever the music changes, in every dimension.",
                        "Only you see it.")
                .translation("agartha.configuration.now_playing_in_chat")
                .define("now_playing_in_chat", false);
        CATEGORIES.put("music", List.of(AGARTHA_MUSIC, VANILLA_MUSIC, VANILLA_MIX, NOW_PLAYING_IN_CHAT));
        MusicSettings.define(builder);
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
        serverBuilder.translation("agartha.configuration.vril").push("vril");
        VRIL_REGENERATION_ELSEWHERE = serverBuilder
                .comment("Vril comes back by itself in dimensions other than Agartha's, such as the Overworld and the Nether.",
                        "When disabled, time, shrines, Vril crystals and the Paths' light and travel refill it in Agartha only.",
                        "Items, spells and kills still give Vril everywhere.")
                .translation("agartha.configuration.vril_regeneration_other_dimensions")
                .define("vril_regeneration_other_dimensions", true);
        serverBuilder.pop();
        serverBuilder.push("guardian_prototype");
        DREAM_CHANCE = serverBuilder.comment("Guardian dream chance per eligible night (0..1). Operator chance off bypasses this roll.")
                .defineInRange("dream_chance", DreamBalance.CHANCE, 0.0, 1.0);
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
        HAMLET_RAIDS = serverBuilder.comment("Allow Hollow Omens and raids on all living Vael settlements.")
                .translation("agartha.configuration.hamlet_raids").define("hamlet_raids", true);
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

    /** Strength of the hollow world's inward curve; 0 (flat) before the client config loads. */
    public static double hollowCurvature() {
        return SPEC.isLoaded() ? HOLLOW_CURVATURE.get() : 0.0;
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

    /** Whether the journal shows its next-step hint; on before the client config loads. */
    public static boolean journalHints() {
        return SPEC.isLoaded() && JOURNAL_HINTS.get();
    }

    public static void setJournalHints(boolean show) {
        JOURNAL_HINTS.set(show);
        JOURNAL_HINTS.save();
    }

    /** Whether new journal entries are announced above the hotbar; on before the client config loads. */
    public static boolean showDiscoveries() {
        return !SPEC.isLoaded() || SHOW_DISCOVERIES.get();
    }

    /** Whether Vril regenerates outside Agartha's dimensions; on before the server config loads. */
    public static boolean vrilRegenerationElsewhere() {
        return !SERVER_SPEC.isLoaded() || VRIL_REGENERATION_ELSEWHERE.get();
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

    /** Faction reputation (standing) is frozen at Neutral by default: every NPC, shrine and price treats
     *  every player alike, and nothing standing-gated is withheld. Enable explicitly for development. */
    public static boolean reputationEnabled() {
        return Boolean.parseBoolean(System.getProperty("agartha.reputation", "false"));
    }

    /** The hostile mob cap for the Agartha dimension (0 disables it); 70 before the server config loads. */
    public static int hostileMobCap() {
        return SERVER_SPEC.isLoaded() ? HOSTILE_MOB_CAP.get() : 70;
    }
}
