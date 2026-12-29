package dev.agartha.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.IntStream;
import net.minecraft.locale.Language;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import org.junit.jupiter.api.Test;

/** The client settings menu and the music settings in it. */
class SettingsMenuTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources"), "assets/agartha");

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject();
    }

    private static List<ConfigValue<?>> inMenu() {
        var settings = new ArrayList<ConfigValue<?>>();
        AgarthaConfig.CATEGORIES.values().forEach(settings::addAll);
        MusicSettings.PAGES.values().forEach(page -> settings.addAll(page.settings()));
        return settings;
    }

    private static void collect(UnmodifiableConfig section, List<ConfigValue<?>> settings) {
        for (var entry : section.entrySet()) {
            if (entry.getRawValue() instanceof UnmodifiableConfig inner) collect(inner, settings);
            else settings.add(entry.getRawValue());
        }
    }

    @Test void theMenuShowsEveryClientSettingOnce() {
        var settings = new ArrayList<ConfigValue<?>>();
        collect(AgarthaConfig.SPEC.getValues(), settings);
        var menu = inMenu();
        assertEquals(new HashSet<>(settings), new HashSet<>(menu));
        assertEquals(settings.size(), menu.size());
    }

    @Test void everythingInTheMenuHasAName() throws IOException {
        var lang = read("lang/en_us.json");
        var missing = new TreeSet<String>();
        for (String text : List.of("music_some", "music_by", "music_kept_off")) {
            if (!lang.has("agartha.configuration." + text)) missing.add(text);
        }
        var described = new ArrayList<>(AgarthaConfig.CATEGORIES.keySet());
        described.add("music");
        AgarthaConfig.CATEGORIES.values().forEach(settings -> settings.forEach(setting -> described.add(setting.getPath().getLast())));
        MusicSettings.PAGES.forEach((name, page) -> {
            described.add("music_" + name);
            described.addAll(page.switches().keySet());
            page.groups().keySet().forEach(group -> {
                if (!lang.has("agartha.configuration." + group)) missing.add(group);
            });
        });
        for (String name : described) {
            if (!lang.has("agartha.configuration." + name) || !lang.has("agartha.configuration." + name + ".tooltip")) missing.add(name);
        }
        for (var setting : inMenu()) {
            String key = setting.getSpec().getTranslationKey();
            // Minecraft names its own pieces from 1.21.6 on.
            if (!lang.has(key) && !Language.getInstance().has(key)) missing.add(key);
        }
        assertEquals(new TreeSet<>(), missing);
    }

    @Test void everyPieceInEveryPlaylistHasASwitch() throws IOException {
        var pieces = new TreeSet<String>();
        var vanilla = new TreeSet<String>();
        for (var event : read("sounds.json").entrySet()) {
            if (!event.getKey().startsWith("music.")) continue;
            for (var sound : event.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = sound.getAsJsonObject().get("name").getAsString();
                String piece = event.getKey() + name.substring(name.lastIndexOf('/'));
                pieces.add(piece);
                if (name.startsWith("minecraft:")) vanilla.add(piece);
            }
        }
        inMenu();
        assertEquals(pieces, new TreeSet<>(MusicSettings.PIECES.keySet()));
        var shownAsVanilla = new TreeSet<String>();
        MusicSettings.PAGES.forEach((name, page) -> page.groups().getOrDefault("music_vanilla", List.of())
                .forEach(piece -> shownAsVanilla.add("music." + name + "/" + piece.getPath().getLast())));
        assertEquals(vanilla, shownAsVanilla);
    }

    /** Runs a test on the default settings. */
    private static void withSettings(Runnable test) throws ReflectiveOperationException {
        var file = CommentedConfig.inMemory();
        AgarthaConfig.SPEC.correct(file);
        // The loader keeps its loaded configs to itself, and only it may make one.
        var loaded = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructors()[0];
        loaded.setAccessible(true);
        AgarthaConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) loaded.newInstance(file, null, null));
        try {
            test.run();
        } finally {
            AgarthaConfig.SPEC.acceptConfig(null);
        }
    }

    @Test void switchingAPieceOffAppliesAtOnceAndToItsPlaylistOnly() throws ReflectiveOperationException {
        withSettings(() -> {
            assertTrue(MusicSettings.PIECES.values().stream().allMatch(MusicSettings.Piece::plays));
            MusicSettings.PIECES.get("music.land/river_road").setting().set(false);
            assertFalse(MusicSettings.plays("music.land", "music/river_road"));
            assertTrue(MusicSettings.plays("music.water", "music/river_road"));
            assertTrue(MusicSettings.anyPlays("music.land"));

            var water = MusicSettings.PAGES.get("water").switches();
            water.get("music_vanilla").forEach(piece -> piece.set(false));
            assertFalse(MusicSettings.plays("music.water", "music/game/wet_hands"));
            assertTrue(MusicSettings.plays("music.land", "music/game/wet_hands"));
            assertTrue(MusicSettings.anyPlays("music.water"));
            water.get("music_agartha").forEach(piece -> piece.set(false));
            assertFalse(MusicSettings.anyPlays("music.water"));

            MusicSettings.PIECES.get("music.combat.court/the_king_stands").setting().set(false);
            assertFalse(MusicSettings.anyPlays("music.combat.court"));
            assertTrue(MusicSettings.anyPlays("music.combat.drain"));
            assertTrue(MusicSettings.anyPlays("music.combat"));

            // Sounds without a setting, such as the game's own stand-in for a missing one.
            assertTrue(MusicSettings.plays("music.land", "empty"));
            assertTrue(MusicSettings.anyPlays("music.menu"));
        });
    }

    private static void assertPlays(boolean agartha, boolean vanilla, boolean bosses) {
        assertEquals(agartha, MusicSettings.plays("music.land", "music/river_road"));
        assertEquals(vanilla, MusicSettings.plays("music.land", "music/game/creative/aria_math"));
        assertEquals(agartha || vanilla, MusicSettings.anyPlays("music.land"));
        assertEquals(bosses, MusicSettings.anyPlays("music.combat.court"));
    }

    @Test void theMixCountsWhileBothKindsOfMusicAreOn() throws ReflectiveOperationException {
        withSettings(() -> {
            AgarthaConfig.VANILLA_MIX.set(30);
            assertPlays(true, true, true);
            assertEquals(30, IntStream.range(0, 100).filter(roll -> MusicSettings.vanillaNext(true, true, roll)).count());
            assertTrue(MusicSettings.vanillaNext(false, true, 99), "the only kind left in a playlist");
            assertFalse(MusicSettings.vanillaNext(true, false, 0), "the only kind left in a playlist");

            AgarthaConfig.VANILLA_MIX.set(0);
            assertPlays(true, false, true);
            AgarthaConfig.AGARTHA_MUSIC.set(false);
            assertPlays(false, true, false);

            AgarthaConfig.AGARTHA_MUSIC.set(true);
            AgarthaConfig.VANILLA_MIX.set(100);
            assertPlays(false, true, true);
            AgarthaConfig.VANILLA_MUSIC.set(false);
            assertPlays(true, false, true);
            AgarthaConfig.AGARTHA_MUSIC.set(false);
            assertPlays(false, false, false);
        });
    }
}
