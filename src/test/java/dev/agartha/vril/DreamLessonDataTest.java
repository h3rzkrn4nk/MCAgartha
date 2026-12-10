package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.agartha.boss.DreamLessons;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Lesson dreams and deeds: which glyphs they teach, and the counters behind the deeds. */
class DreamLessonDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));

    private static Glyph glyph(String name) throws IOException {
        return Glyph.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(
                RESOURCES.resolve("data/agartha/agartha/glyph/" + name + ".json")))).getOrThrow();
    }

    @Test void dreamGlyphsAreTaughtByTheirPathsLesson() throws IOException {
        List<String> taught = new ArrayList<>();
        for (DreamLessons.Lesson lesson : DreamLessons.ALL) {
            for (String effect : lesson.effects()) {
                Glyph g = glyph(effect);
                assertEquals(Glyph.Source.DREAM, g.learnedFrom(), effect + " is learned in a dream");
                assertEquals(lesson.path(), g.path(), effect + " belongs to " + lesson.stage() + "'s Path");
                for (String form : lesson.forms()) {
                    assertTrue(g.forms().isEmpty() || g.forms().contains(ResourceLocation.fromNamespaceAndPath("agartha", form)),
                            effect + " binds with the lent Form " + form);
                }
                if (!taught.contains(effect)) taught.add(effect);
            }
            for (String form : lesson.forms()) assertEquals(Glyph.Kind.FORM, glyph(form).kind(), form + " is a Form");
        }
        assertEquals(List.of("shadowsight", "hollow_step", "light", "dash", "glide", "far_eye"), taught);
        assertEquals(4, glyph("hollow_step").tier(), "the Hollow Step lesson waits for Hollow 4");
    }

    @Test void seekerDeedsTeachTruesightAndReveal() throws IOException {
        Glyph truesight = glyph("truesight");
        assertEquals(Glyph.Source.DEED, truesight.learnedFrom());
        assertEquals(2, truesight.tier(), "Truesight is a tier 2 glyph");
        assertEquals(Glyph.Source.DEED, glyph("reveal").learnedFrom());

        VrilData data = new VrilData();
        assertFalse(Deeds.done(data, "truesight"));
        for (String kind : Deeds.ORE_KINDS) {
            for (int i = 0; i < Deeds.ORES_EACH; i++) {
                assertFalse(Deeds.done(data, "truesight"), "not before every ore");
                data.countDeed(Deeds.oreKey(kind));
            }
        }
        assertTrue(Deeds.done(data, "truesight"));
        for (int i = 0; i < Deeds.CHESTS - 1; i++) data.countDeed(Deeds.CHEST_KEY);
        assertFalse(Deeds.done(data, "reveal"));
        data.countDeed(Deeds.CHEST_KEY);
        assertTrue(Deeds.done(data, "reveal"));
        assertFalse(Deeds.done(data, "light"), "no deed teaches a dream glyph");
    }

    @Test void hindsightIsTheSeekersFactionGlyph() throws IOException {
        Glyph hindsight = glyph("hindsight");
        assertEquals(Glyph.Source.FACTION, hindsight.learnedFrom());
        assertEquals(VrilPath.SEEKER, hindsight.path());
        assertEquals(5, hindsight.tier());
        assertEquals(List.of(ResourceLocation.fromNamespaceAndPath("agartha", "self")), hindsight.forms());
        JsonObject lang = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        for (String key : List.of("glyph.agartha.hindsight", "glyph.agartha.hindsight.desc", "glyph.agartha.hindsight.special.5",
                "glyph.agartha.hindsight.special.10", "message.agartha.hindsight.dream", "message.agartha.hindsight.nothing",
                "message.agartha.hindsight.blocked", "message.agartha.hindsight.back", "message.agartha.hindsight.back_to_mark",
                "message.agartha.hindsight.marked", "message.agartha.hindsight.mark_faded")) {
            assertTrue(lang.has(key), key);
        }
    }

    @Test void truesightsFirstPingIsShort() {
        assertTrue(GlyphEffects.TRUESIGHT_PING < 15, "level 1's outlines hold only a moment");
    }

    @Test void forgettingALentGlyphClearsTheSpellThatUsedIt() {
        VrilData data = new VrilData();
        ResourceLocation self = ResourceLocation.fromNamespaceAndPath("agartha", "self");
        ResourceLocation light = ResourceLocation.fromNamespaceAndPath("agartha", "light");
        data.learn(self);
        data.learn(light);
        data.prepare(List.of(self, light));
        assertTrue(data.forget(light));
        assertFalse(data.glyphs().contains(light));
        assertTrue(data.prepared().isEmpty());
        assertFalse(data.forget(light), "forgetting twice changes nothing");
    }

    @Test void newMessagesHaveEnglish() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        List<String> keys = new ArrayList<>(List.of("message.agartha.hollow.sleep_by_day", "message.agartha.glyph_wheel.no_focus", "message.agartha.deed.ore",
                "message.agartha.deed.chests", "screen.agartha.wayshrine.progress.source.dream",
                "screen.agartha.wayshrine.progress.source.deed.truesight",
                "screen.agartha.wayshrine.progress.source.deed.reveal"));
        for (String kind : Deeds.ORE_KINDS) keys.add("message.agartha.deed.ore." + kind);
        for (String key : keys) if (!lang.has(key)) missing.add(key);
        assertEquals(List.of(), missing);
    }
}
