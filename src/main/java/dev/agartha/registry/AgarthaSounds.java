package dev.agartha.registry;

import dev.agartha.Agartha;
import dev.agartha.boss.BossPhaseMusic;
import dev.agartha.vril.Spells;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Agartha's music, ambience, voices and gameplay cues. */
public final class AgarthaSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, Agartha.MOD_ID);

    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> VOICES = new HashMap<>();

    public static final DeferredHolder<SoundEvent, SoundEvent> DREAM_OFFER = sound("dream.offer");
    public static final DeferredHolder<SoundEvent, SoundEvent> THRESHOLD = sound("crossing.threshold");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURNING = sound("crossing.turning");
    public static final DeferredHolder<SoundEvent, SoundEvent> COMBAT = sound("music.combat");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAND_MUSIC = sound("music.land");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_MUSIC = sound("music.water");
    public static final DeferredHolder<SoundEvent, SoundEvent> CAVE_MUSIC = sound("music.cave");

    static {
        cues("music.combat", BossPhaseMusic.PHASES.toArray(String[]::new));
        // Biome ambience, named by the biomes themselves (dev/generators/biome_ambience.py).
        for (String place : new String[] {"shore", "cliffs", "sea", "meadow.day", "meadow.night", "forest.day", "forest.night", "jungle.day", "jungle.night", "cold", "dreaming", "volcanic",
                "shadow", "cave.crystal", "cave.roots"}) {
            sound("ambient." + place + ".additions");
        }
        // The steady beds under them (client/biome/BiomeBeds).
        for (String place : new String[] {"shore", "cliffs", "sea", "meadow.day", "meadow.night", "forest.day", "forest.night", "jungle.day", "jungle.night", "cold", "cave.roots"}) {
            sound("ambient." + place);
        }
        voices("sky_whale", "ambient", "call", "breath", "hurt", "death", "eat");
        voices("vril_steed", "ambient", "hurt", "death", "step", "jump", "charge", "roar", "dive", "summon", "dismiss");
        voices("vael_man", "ambient", "greet", "accept", "refuse", "hurt", "death");
        voices("vael_woman", "ambient", "greet", "accept", "refuse", "hurt", "death");
        voices("vael_golem", "rise", "step", "strike", "hurt", "death");
        voices("hollowed", "cast", "shoot", "fuse");
        voices("hollowed_drowned", "ambient", "hurt", "death");
        voices("drowned_warden", "ambient", "hurt", "death", "surge", "burst", "lash");
        voices("hollow_king", "ambient", "hurt", "death");
        voices("crystal_colossus", "step");
        voices("guardian_of_the_threshold", "ambient", "hurt", "death", "form_shift", "telegraph", "sentinel_strike",
                "reflection_cast", "tide_collapse", "current_reverse", "core_exposed", "phase", "contract");
        voices("shadow_fish", "vanish");
        voices("spirit_skiff", "vanish");
        voices("vael_tidefarer", "sail");
        cues("block.atlantis", "door_close", "door_open", "lamp", "lift", "pass", "reset", "tick", "unlock");
        cues("block.bronze", "break", "fall", "hit", "place", "step");
        cues("block.crystal", "break", "fall", "hit", "place", "step");
        cues("block.dead_vael_roots", "settle", "tear");
        cues("block.gale_chime", "ring");
        cues("block.geyser", "burst", "fall", "gurgle");
        cues("block.heart_of_the_sun", "mend", "release", "wake");
        cues("block.hollow_throne", "basin", "bell", "quake", "refuse", "seal", "souls");
        cues("block.hollowed", "break", "fall", "hit", "place", "step");
        cues("block.mill", "grind", "pour");
        cues("block.offering_bowl", "begin", "bind", "chime", "cleanse", "fail", "kindle", "passage", "sigil");
        cues("block.puzzle", "door", "horn", "light", "place", "turn");
        cues("block.star_lens", "align", "step");
        cues("block.vril_crystal", "drain", "empty");
        cues("block.wayshrine", "begin", "dim", "exhaust", "travel");
        cues("block.whispering_cairn", "answer", "shard", "whisper");
        cues("climb", "breath", "clip", "fail", "pick_ice", "pick_rock", "piton_set", "piton_turn", "rope_drop",
                "rope_snap", "rope_tie", "scrape", "strain", "unclip", "wear");
        cues("crossing", "arrive", "rise");
        cues("dream.air", "platform_crumble", "platform_warn", "wind");
        cues("dream", "enter", "wake");
        cues("dream.fire", "close", "roar", "trees_close");
        cues("dream.guardian", "victory");
        cues("dream.intro", "assemble", "seal");
        cues("dream.mirror", "crack", "footsteps", "heartbeat", "lunge", "inhale", "exhale");
        cues("dream.trial", "fail", "pass");
        cues("dream.water", "current", "deep", "stray", "stray_near", "wall");
        cues("entity.avatar", "beam", "bolt", "bolt_aim", "collapse", "defeat", "echoes", "eclipse_charge",
                "eclipse_land", "pulse", "pulse_charge", "sunfall", "sunfall_warn", "wake");
        cues("entity.boss", "deflect", "reward", "victory");
        cues("entity.dinosaur", "bite", "strike");
        cues("entity.gale", "crumble", "crumble_warn", "defeat", "dive", "dive_warn", "exposed", "flap", "gust",
                "gust_warn", "inhale", "lock", "shockwave", "storm", "strike_warn", "thunder");
        cues("entity.great_canopy_bird", "flap");
        cues("entity.hollow_king", "cast", "cast_warn", "cleave", "cleave_warn", "collapse_warn", "defeat", "fall",
                "guard", "lights_out", "quench", "rage", "roar", "rubble", "summon");
        cues("entity.sky_whale", "swim");
        cues("entity.spirit_deer", "phase");
        cues("entity.spirit_skiff", "glide", "summon");
        cues("entity.sunwarden", "charge", "flare", "flare_warn", "glare", "overcharge", "pattern", "pattern_warn",
                "phase", "pillars", "shatter", "spear", "spear_warn", "step", "wake");
        cues("entity.vael_man", "farewell");
        cues("entity.vael_tidefarer", "sailing");
        cues("entity.vael_woman", "farewell");
        cues("item.compass", "lock");
        cues("item.diving_gear", "equip");
        cues("item.executioner", "sentence");
        cues("item.glyph_chisel", "carve");
        cues("item.hollowbone", "call");
        cues("item.scroll", "read");
        cues("item.sounding_line", "cast", "echo", "reel", "run");
        cues("item.sunblade", "burst");
        cues("item.whale_whistle", "blow");
        cues("quest", "done", "start", "step");
        cues("spell", "awaken", "blast", "blink", "blood", "burnout", "burnout_end",
                "devour", "dome", "hindsight", "learn", "leyline", "mark", "meditate", "meditate_done", "mirror",
                "omen", "quake", "rescue", "reveal", "tier");
        for (String effect : Spells.EFFECTS.stream().sorted().toList()) {
            String name = castName(effect);
            VOICES.put(name, sound(name));
        }
        cues("ui.journal", "open");
    }

    private AgarthaSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static void voices(String creature, String... sounds) {
        for (String sound : sounds) {
            String name = "entity." + creature + "." + sound;
            VOICES.put(name, sound(name));
        }
    }

    private static void cues(String group, String... sounds) {
        for (String sound : sounds) VOICES.put(group + "." + sound, sound(group + "." + sound));
    }

    /** Any sound of ours by its full name, for instance {@code cue("spell.blast")}. */
    public static SoundEvent cue(String name) {
        return holder(name).get();
    }

    private static String castName(String effect) {
        // Keep the original dark event ID for resource packs.
        return "spell.cast_" + (effect.equals("shadow") ? "dark" : effect);
    }

    public static SoundEvent cast(String effect) {
        return cue(castName(effect));
    }

    public static DeferredHolder<SoundEvent, SoundEvent> holder(String name) {
        return java.util.Objects.requireNonNull(VOICES.get(name), name);
    }

    /** A creature's sound, for instance {@code voice("sky_whale", "call")}. */
    public static SoundEvent voice(String creature, String sound) {
        return cue("entity." + creature + "." + sound);
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
