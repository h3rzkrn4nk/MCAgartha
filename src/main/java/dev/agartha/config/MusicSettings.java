package dev.agartha.config;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

/**
 * A client setting for every piece in every playlist, except the {@link #RESTING} ones, and for every boss theme.
 * The lists repeat assets/agartha/sounds.json, which a server doesn't have; SettingsMenuTest compares them.
 */
public final class MusicSettings {
    /**
     * A page of the music settings. Both maps go by the end of a name's translation key.
     *
     * @param switches the quick switches, and what each of them turns on or off
     * @param groups the pieces, in the groups they are shown in
     */
    public record Page(Map<String, List<BooleanValue>> switches, Map<String, List<BooleanValue>> groups) {
        public List<BooleanValue> settings() {
            return Stream.of(switches, groups).map(Map::values).flatMap(Collection::stream).flatMap(List::stream).distinct().toList();
        }
    }

    /** A piece in one playlist, or the theme of one boss phase. */
    record Piece(String event, BooleanValue setting, boolean vanilla) {
        boolean plays() {
            // The mix is for the playlists. A boss theme only needs its switches.
            return setting.get() && (vanilla ? vanillaPlays() : event.startsWith("music.combat") ? AgarthaConfig.AGARTHA_MUSIC.get() : agarthaPlays());
        }
    }

    /**
     * Songs switched off until they are reworked: they don't play and have no setting. Their files and their entries in
     * sounds.json stay, so taking a name out of this list brings a song back. Finished songs are in
     * dev/asset-generators/songs/playlist.html. Boss themes always play.
     */
    static final Set<String> RESTING = Set.of(
            "a_hundred_fathoms", "a_king_sits_awake", "behind_the_kitchens", "black_sun", "bread_bell", "copper_cradle",
            "drowned_observatory", "empty_baskets", "far_shore", "half_a_hymn", "inverted_rain", "lamps_at_the_bends",
            "lamps_for_the_drowned", "lantern_fields", "leave_the_gate_open", "nine_bearings", "one_blink_and_the_next",
            "past_the_ember_fields", "river_road", "soup_at_the_second_bridge", "stars_below", "the_ferryman_sleeps",
            "the_good_rope", "the_same_shaft", "what_happens_at_the_third");

    public static final Map<String, Page> PAGES = new LinkedHashMap<>();
    /** By event and piece, such as "music.land/river_road". */
    static final Map<String, Piece> PIECES = new LinkedHashMap<>();

    private MusicSettings() {
    }

    static void define(ModConfigSpec.Builder builder) {
        // Ours in the order of their titles; The Far Shore is "far_shore". Minecraft's by artist, then by title.
        playlist(builder, "land", List.of(
                "a_skein_of_silk", "behind_the_kitchens", "bread_bell", "copper_cradle", "empty_baskets",
                "half_a_hymn", "houses_still_up", "inverted_rain", "lamps_at_the_bends", "lantern_fields",
                "leave_the_gate_open", "nine_bearings", "one_blink_and_the_next", "past_the_ember_fields", "river_road",
                "soup_at_the_second_bridge", "stars_below", "far_shore", "the_good_rope", "the_long_watch",
                "the_white_doe", "upward_snow", "wheat_overhead", "where_the_ash_cannot_reach", "white_lake"),
                List.of(
                        "game/creative/aria_math", "menu/beginning_2", "game/creative/biome_fest",
                        "game/creative/blind_spots", "game/clark", "game/danny", "game/creative/dreiton",
                        "game/dry_hands", "menu/floating_trees", "game/haggstrom", "game/creative/haunt_muskie",
                        "game/living_mice", "game/mice_on_venus", "game/minecraft", "menu/moog_city_2",
                        "menu/mutation", "game/subwoofer_lullaby", "game/sweden", "game/creative/taswell",
                        "game/wet_hands",
                        "game/swamp/aerie", "game/endless", "game/swamp/firebugs", "game/infinite_amethyst",
                        "game/swamp/labyrinthine", "game/left_to_bloom", "game/one_more_day", "game/stand_tall",
                        "game/wending",
                        "game/an_ordinary_day", "game/comforting_memories", "game/floating_dream", "game/komorebi",
                        "game/pokopoko", "game/yakusoku",
                        "game/a_familiar_room", "game/bromeliad", "game/crescent_dunes", "game/echo_in_the_wind",
                        "game/featherfall", "game/puzzlebox", "game/watcher",
                        "game/below_and_above", "game/broken_clocks", "game/fireflies", "game/lilypad",
                        "game/os_piano"));
        playlist(builder, "water", List.of(
                "a_hundred_fathoms", "copper_cradle", "drowned_observatory", "inverted_rain", "lamps_for_the_drowned",
                "nine_bearings", "river_road", "far_shore", "the_ferryman_sleeps", "the_good_rope", "upward_snow",
                "white_lake"),
                List.of(
                        "game/water/axolotl", "game/danny", "game/water/dragon_fish", "game/dry_hands",
                        "menu/floating_trees", "game/mice_on_venus", "game/water/shuniji", "game/subwoofer_lullaby",
                        "game/wet_hands",
                        "game/swamp/aerie", "game/infinite_amethyst", "game/left_to_bloom", "game/one_more_day",
                        "game/comforting_memories", "game/floating_dream", "game/yakusoku",
                        "game/a_familiar_room",
                        "game/lilypad"));
        playlist(builder, "cave", List.of(
                "a_king_sits_awake", "a_skein_of_silk", "black_sun", "inverted_rain", "one_blink_and_the_next",
                "past_the_ember_fields", "stars_below", "the_long_watch", "the_same_shaft", "what_happens_at_the_third",
                "where_the_ash_cannot_reach",
                "a_skein_of_silk_muffled", "houses_still_up_muffled", "the_long_watch_muffled", "the_white_doe_muffled",
                "upward_snow_muffled", "white_lake_muffled"),
                List.of(
                        "game/nether/ballad_of_the_cats", "game/nether/concrete_halls", "game/danny",
                        "game/nether/dead_voxel", "game/dry_hands", "game/subwoofer_lullaby", "game/nether/warmth",
                        "game/ancestry", "game/nether/crimson_forest/chrysopoeia", "game/deeper", "game/eld_unknown",
                        "game/endless", "game/swamp/firebugs", "game/infinite_amethyst", "game/swamp/labyrinthine",
                        "game/nether/nether_wastes/rubedo", "game/nether/soulsand_valley/so_below", "game/wending",
                        "game/an_ordinary_day", "game/floating_dream", "game/pokopoko",
                        "game/puzzlebox", "game/watcher",
                        "game/os_piano"));

        builder.translation("agartha.configuration.music_bosses").push("bosses");
        var bosses = new LinkedHashMap<String, List<BooleanValue>>();
        PAGES.put("bosses", new Page(Map.of("boss_music", List.of(AgarthaConfig.BOSS_MUSIC)), bosses));
        // The event of each phase and the piece it loops.
        bosses.put("music_sunwarden", boss(builder,
                "music.combat.blade_of_noon", "glass_and_ember",
                "music.combat.mirror_court", "borrowed_light",
                "music.combat.overcharge", "white_heat"));
        bosses.put("music_hollow_king", boss(builder,
                "music.combat.court", "the_king_stands",
                "music.combat.drain", "light_runs_thin",
                "music.combat.collapse", "the_falling_hall"));
        bosses.put("music_unsung_gale", boss(builder,
                "music.combat.crosswinds", "the_breaking_ring",
                "music.combat.sighting", "copper_and_cloud",
                "music.combat.eye", "nothing_below"));
        bosses.put("music_avatar", boss(builder,
                "music.combat.corona", "a_crown_of_fire",
                "music.combat.eclipse", "a_shadow_answers",
                "music.combat.black_noon", "no_shadow_at_noon"));
        bosses.put("music_drowned_warden", boss(builder,
                "music.combat.wreck", "below_the_keel",
                "music.combat.undertow", "undertow"));
        bosses.put("music_crystal_colossus", boss(builder,
                "music.combat.awakening", "fault_line",
                "music.combat.fracture", "a_thousand_shards"));
        bosses.put("music_other_bosses", boss(builder, "music.combat", "warden_drums"));
        builder.pop();
    }

    private static void playlist(ModConfigSpec.Builder builder, String name, List<String> agartha, List<String> vanilla) {
        builder.translation("agartha.configuration.music_" + name).push(name);
        var groups = new LinkedHashMap<String, List<BooleanValue>>();
        groups.put("music_agartha", agartha.stream().filter(piece -> !RESTING.contains(piece)).map(piece -> piece(builder, "music." + name, piece, false)).toList());
        groups.put("music_vanilla", vanilla.stream().map(piece -> piece(builder, "music." + name, piece, true)).toList());
        PAGES.put(name, new Page(groups, groups));
        builder.pop();
    }

    private static List<BooleanValue> boss(ModConfigSpec.Builder builder, String... phases) {
        var pieces = new ArrayList<BooleanValue>();
        for (int i = 0; i < phases.length; i += 2) pieces.add(piece(builder, phases[i], phases[i + 1], false));
        return pieces;
    }

    private static BooleanValue piece(ModConfigSpec.Builder builder, String event, String path, boolean vanilla) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        var setting = builder.translation((vanilla ? "music." : "agartha.music.") + path.replace('/', '.')).define(name, true);
        PIECES.put(event + "/" + name, new Piece(event, setting, vanilla));
        return setting;
    }

    /** Whether Agartha's pieces may play on land, at sea and in caves. With one kind turned off the mix doesn't count. */
    public static boolean agarthaPlays() {
        return AgarthaConfig.AGARTHA_MUSIC.get() && (AgarthaConfig.VANILLA_MIX.get() < 100 || !AgarthaConfig.VANILLA_MUSIC.get());
    }

    /** Whether Minecraft's pieces may play in Agartha. */
    public static boolean vanillaPlays() {
        return AgarthaConfig.VANILLA_MUSIC.get() && (AgarthaConfig.VANILLA_MIX.get() > 0 || !AgarthaConfig.AGARTHA_MUSIC.get());
    }

    /**
     * Whether the next piece is one of Minecraft's.
     *
     * @param agartha whether a piece of Agartha's may play
     * @param vanilla whether one of Minecraft's may
     * @param roll a random number from 0 to 99
     */
    public static boolean vanillaNext(boolean agartha, boolean vanilla, int roll) {
        int share = AgarthaConfig.SPEC.isLoaded() ? AgarthaConfig.VANILLA_MIX.get() : AgarthaConfig.VANILLA_MIX.getDefault();
        return vanilla && (!agartha || roll < share);
    }

    /** Whether a piece may play in a playlist. Takes sound paths, such as "music.land" and "music/game/sweden". */
    public static boolean plays(String event, String sound) {
        String name = sound.substring(sound.lastIndexOf('/') + 1);
        if (RESTING.contains(name)) return false;
        var piece = PIECES.get(event + "/" + name);
        return piece == null || !AgarthaConfig.SPEC.isLoaded() || piece.plays();
    }

    /** Whether anything may play in a playlist or a boss phase. True for events without settings. */
    public static boolean anyPlays(String event) {
        var pieces = PIECES.values().stream().filter(piece -> piece.event().equals(event)).toList();
        return pieces.isEmpty() || !AgarthaConfig.SPEC.isLoaded() || pieces.stream().anyMatch(Piece::plays);
    }
}
