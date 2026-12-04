package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** The shipped glyph and ritual data: decodes, binds, has icons, lang and a Java implementation. */
class GlyphDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path GLYPHS = RESOURCES.resolve("data/agartha/agartha/glyph");

    private static Map<Identifier, Glyph> glyphs() throws IOException {
        Map<Identifier, Glyph> out = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(GLYPHS)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                Glyph glyph = Glyph.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                        .getOrThrow(message -> new AssertionError(file + ": " + message));
                out.put(Identifier.fromNamespaceAndPath("agartha", name), glyph);
            }
        }
        return out;
    }

    @Test void prototypeShipsSixToEightGlyphs() throws IOException {
        int count = glyphs().size();
        assertTrue(count >= 6 && count <= 8, "phase 4 targets 6-8 glyphs, found " + count);
    }

    @Test void everyGlyphIsImplementedAndConsistent() throws IOException {
        Map<Identifier, Glyph> glyphs = glyphs();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<Identifier, Glyph> entry : glyphs.entrySet()) {
            String name = entry.getKey().getPath();
            Glyph g = entry.getValue();
            switch (g.kind()) {
                case FORM -> { if (!Spells.FORMS.contains(name)) problems.add(name + ": form not implemented"); }
                case EFFECT -> { if (!Spells.EFFECTS.contains(name)) problems.add(name + ": effect not implemented"); }
                case MODIFIER -> { }
            }
            for (Identifier form : g.forms()) {
                Glyph f = glyphs.get(form);
                if (f == null || f.kind() != Glyph.Kind.FORM) problems.add(name + ": binds with non-form " + form);
            }
            if (g.learnedFrom() == Glyph.Source.SHRINE && g.path() != VrilPath.NONE && g.tier() < 1) {
                problems.add(name + ": a Path's shrine glyph needs a tier of at least 1");
            }
            if (g.tier() > VrilBalance.MAX_TIER) problems.add(name + ": tier beyond the prototype's " + VrilBalance.MAX_TIER);
            Path icon = RESOURCES.resolve("assets/" + g.icon().getNamespace() + "/textures/gui/sprites/"
                    + g.icon().getPath() + ".png");
            if (!Files.exists(icon)) problems.add(name + ": missing icon " + icon);
        }
        assertEquals(List.of(), problems);
    }

    @Test void bothPrototypePathsHaveTierOneAndTwoGlyphs() throws IOException {
        for (VrilPath path : List.of(VrilPath.KEEPER, VrilPath.HOLLOW)) {
            for (int tier = 1; tier <= 2; tier++) {
                int t = tier;
                assertTrue(glyphs().values().stream().anyMatch(g -> g.path() == path && g.tier() == t),
                        path + " has no tier " + tier + " glyph");
            }
        }
    }

    @Test void everyGlyphHasNameAndDescription() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("assets/agartha/lang/en_us.json"))).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        for (Identifier id : glyphs().keySet()) {
            String key = Spells.glyphKey(id);
            if (!lang.has(key)) missing.add(key);
            if (!lang.has(key + ".desc")) missing.add(key + ".desc");
        }
        assertEquals(List.of(), missing);
    }

    @Test void kindlingRitualIsComplete() throws IOException {
        JsonObject ritual = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("data/agartha/agartha/ritual/kindling.json"))).getAsJsonObject();
        var offerings = ritual.get("offering").getAsJsonArray();
        assertEquals("minecraft:diamond", offerings.get(0).getAsString());
        assertEquals("agartha:raw_vael", offerings.get(1).getAsString());
        assertEquals("kindle_wayshrine", ritual.get("result").getAsString());
        assertTrue(ritual.get("duration").getAsInt() > 0);
        assertTrue(ritual.get("attunement").getAsInt() > 0);
    }

    private static Identifier glyph(String name) {
        return Identifier.fromNamespaceAndPath("agartha", name);
    }

    @Test void playersStartWithNoGlyphsAndFirstLessonsBuildASpell() throws IOException {
        Map<Identifier, Glyph> glyphs = glyphs();
        assertTrue(glyphs.values().stream().allMatch(g -> g.learnedFrom() == Glyph.Source.SHRINE),
                "every glyph is a shrine lesson: none comes free with a Path or a leyline node");

        // Hollow: Self doesn't bind with Shadow, so the first lesson is Projectile, then Shadow
        // (Drain waits for tier 2), then anything left.
        VrilData hollow = new VrilData();
        hollow.awaken(VrilPath.HOLLOW);
        assertEquals(List.of(glyph("projectile")), Spells.lessonPool(glyphs, hollow));
        hollow.learn(glyph("projectile"));
        assertEquals(List.of(glyph("shadow")), Spells.lessonPool(glyphs, hollow));
        hollow.learn(glyph("shadow"));
        assertEquals(List.of(glyph("drain"), glyph("power"), glyph("self")), Spells.lessonPool(glyphs, hollow));

        // Keeper: either Form first, then Light or Heal (Ward is tier 2).
        VrilData keeper = new VrilData();
        keeper.awaken(VrilPath.KEEPER);
        assertEquals(List.of(glyph("projectile"), glyph("self")), Spells.lessonPool(glyphs, keeper));
        keeper.learn(glyph("self"));
        assertEquals(List.of(glyph("heal"), glyph("light")), Spells.lessonPool(glyphs, keeper));
        keeper.learn(glyph("light"));
        assertEquals(List.of(glyph("heal"), glyph("power"), glyph("projectile"), glyph("ward")), Spells.lessonPool(glyphs, keeper));
    }
}
