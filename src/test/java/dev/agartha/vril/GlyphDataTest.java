package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The shipped glyph and ritual data: decodes, binds, has icons, lang and a Java implementation. */
class GlyphDataTest {
    private static final Path RESOURCES = Path.of(System.getProperty("agartha.resources", "src/main/resources"));
    private static final Path GLYPHS = RESOURCES.resolve("data/agartha/agartha/glyph");

    private static Map<ResourceLocation, Glyph> glyphs() throws IOException {
        Map<ResourceLocation, Glyph> out = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(GLYPHS)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                Glyph glyph = Glyph.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
                        .getOrThrow(message -> new AssertionError(file + ": " + message));
                out.put(ResourceLocation.fromNamespaceAndPath("agartha", name), glyph);
            }
        }
        return out;
    }

    /** The Wayfarer glyphs, brought forward from phase 6 with the Vril Steed (phase 5). */
    private static List<ResourceLocation> ids(String... paths) {
        return java.util.Arrays.stream(paths).map(GlyphDataTest::glyph).toList();
    }

    private static final java.util.Set<String> WAYFARER_GLYPHS = java.util.Set.of("dash", "glide", "satchel", "steed",
            "stride", "push", "waterstride", "hover", "recall", "homeward", "rift", "windcut");

    @Test void debugWayshrineTeachesEveryUnknownGlyph() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = glyphs();
        VrilData data = new VrilData();
        assertEquals(glyphs.size(), Spells.debugGlyphs(glyphs, data).size(), "no Path, tier or source needed");
        for (String name : List.of("hindsight", "cone", "shadowsight", "truesight", "leyline")) {
            assertTrue(Spells.debugGlyphs(glyphs, data).contains(glyph(name)), name);
        }
        data.learn(glyph("hindsight"));
        assertFalse(Spells.debugGlyphs(glyphs, data).contains(glyph("hindsight")), "nothing already known");
    }

    @Test void prototypeShipsSixToEightGlyphsPlusTheWayfarers() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = glyphs();
        long core = glyphs.values().stream().filter(g -> g.path() != VrilPath.WAYFARER).count();
        // Phase 4 shipped 8; phase 6 grows toward the 1.0 set of 56 (Glyph Compendium).
        assertTrue(core >= 6 && core <= 56, "between the phase 4 set and the 1.0 set, found " + core);
        assertEquals(68, glyphs.size(), "the whole Glyph Compendium: 7 Forms, 49 Effects, 12 Modifiers");
        java.util.Set<String> wayfarer = new java.util.TreeSet<>();
        glyphs.forEach((id, g) -> { if (g.path() == VrilPath.WAYFARER) wayfarer.add(id.getPath()); });
        assertEquals(new java.util.TreeSet<>(WAYFARER_GLYPHS), wayfarer);
    }

    @Test void wayfarerGlyphsAreSelfSpells() throws IOException {
        for (Map.Entry<ResourceLocation, Glyph> e : glyphs().entrySet()) {
            if (e.getValue().path() == VrilPath.WAYFARER) assertEquals(Glyph.Kind.EFFECT, e.getValue().kind(), e.getKey().toString());
            // Movement and the Wayfarer's burdens are cast on yourself alone (Stride and Push reach others).
            if (GlyphEffects.SELF_ONLY.contains(e.getKey().getPath())) {
                assertEquals(List.of(glyph("self")), e.getValue().forms(), e.getKey() + " is cast on yourself");
            }
        }
        assertEquals(2, glyphs().get(glyph("steed")).tier(), "the Vril Steed is Wayfarer tier 2 (design §8)");
    }

    @Test void everyGlyphIsImplementedAndConsistent() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = glyphs();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Glyph> entry : glyphs.entrySet()) {
            String name = entry.getKey().getPath();
            Glyph g = entry.getValue();
            switch (g.kind()) {
                case FORM -> { if (!Spells.FORMS.contains(name)) problems.add(name + ": form not implemented"); }
                case EFFECT -> { if (!Spells.EFFECTS.contains(name)) problems.add(name + ": effect not implemented"); }
                case MODIFIER -> { }
            }
            for (ResourceLocation form : g.forms()) {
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

    @Test void everyPathHasTierOneAndTwoGlyphs() throws IOException {
        for (VrilPath path : VrilPath.AWAKENABLE) {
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
        for (ResourceLocation id : glyphs().keySet()) {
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
        assertEquals("minecraft:diamond", offerings.get(0).getAsJsonObject().get("item").getAsString());
        assertEquals("agartha:raw_vael", offerings.get(1).getAsJsonObject().get("item").getAsString());
        assertEquals("kindle_wayshrine", ritual.get("result").getAsString());
        assertTrue(ritual.get("duration").getAsInt() > 0);
        assertTrue(ritual.get("attunement").getAsInt() > 0);
    }

    private static ResourceLocation glyph(String name) {
        return ResourceLocation.fromNamespaceAndPath("agartha", name);
    }

    @Test void playersStartWithNoGlyphsAndFirstLessonsBuildASpell() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = glyphs();
        assertTrue(glyphs.values().stream().noneMatch(g -> g.learnedFrom() == Glyph.Source.AWAKENING),
                "no glyph comes free with a Path");
        assertEquals(List.of(glyph("leyline")), glyphs.entrySet().stream()
                .filter(e -> e.getValue().learnedFrom() == Glyph.Source.LEYLINE_NODE).map(Map.Entry::getKey).toList(),
                "only the Leyline modifier is learned at a node");
        assertEquals(List.of(glyph("cone"), glyph("delay"), glyph("echo"), glyph("ember"), glyph("frost"),
                glyph("last_light"), glyph("quicken"), glyph("remembrance"), glyph("silence"), glyph("slumber"),
                glyph("tidebreath"), glyph("waterstride")), Spells.relicPool(glyphs, new VrilData()));

        // Hollow: Self doesn't bind with Shadow, so the first lesson is a Form Shadow binds with
        // (Projectile, Ring or Touch), then Shadow (Drain waits for tier 2), then anything left.
        VrilData hollow = new VrilData();
        hollow.awaken(VrilPath.HOLLOW);
        assertEquals(List.of(glyph("projectile"), glyph("ring"), glyph("rune"), glyph("self"), glyph("touch")),
                Spells.lessonPool(glyphs, hollow), "Self for Shadowstep");
        hollow.learn(glyph("projectile"));
        assertEquals(List.of(glyph("shadow")), Spells.lessonPool(glyphs, hollow));
        hollow.learn(glyph("shadow"));
        // A shrine teaches only what the Path's tier allows: Drain, Fear, Beam and Edge wait for tier 2.
        // Invert is the Wayshrine's (so a scroll can teach it too), and Shadowsight comes only in the
        // Hollow's lesson dream.
        assertEquals(ids("devour", "duration", "focus", "invert", "linger", "power", "radius", "range", "ring", "rune",
                "self", "shadowstep", "split", "touch"), Spells.lessonPool(glyphs, hollow));
        assertFalse(Spells.lessonPool(glyphs, hollow, ShrineType.HOLLOW_ALTAR).contains(glyph("invert")));

        // Keeper: any Form first, then Heal (Ward is tier 2; Light is dreamt).
        VrilData keeper = new VrilData();
        keeper.awaken(VrilPath.KEEPER);
        assertEquals(List.of(glyph("projectile"), glyph("ring"), glyph("rune"), glyph("self"), glyph("touch")),
                Spells.lessonPool(glyphs, keeper));
        keeper.learn(glyph("self"));
        assertEquals(List.of(glyph("heal")), Spells.lessonPool(glyphs, keeper));
        keeper.learn(glyph("heal"));
        // Then Invert, early: Heal inverted is Wither, a Keeper's first way to hurt.
        assertEquals(List.of(glyph("invert")), Spells.lessonPool(glyphs, keeper));
        assertEquals(List.of(glyph("invert")), Spells.lessonPool(glyphs, keeper, ShrineType.WAYSHRINE));
        keeper.learn(glyph("invert"));
        assertEquals(ids("duration", "focus", "linger", "power", "projectile", "radiance", "radius",
                "range", "ring", "rune", "split", "touch"), Spells.lessonPool(glyphs, keeper));
        assertFalse(Spells.lessonPool(glyphs, keeper).contains(glyph("light")), "Light is learned in a dream");
        keeper.setTier(VrilPath.KEEPER, VrilBalance.MAX_TIER);
        assertFalse(Spells.lessonPool(glyphs, keeper).contains(glyph("dawn")), "Dawn comes only with the faction choice");
        assertTrue(Spells.lessonPool(glyphs, keeper).contains(glyph("cleanse")), "tier 4 glyphs open at tier 4");

        // Wayfarer: most Wayfarer Effects are cast on yourself; Stride also reaches others by Touch,
        // Ring or Rune. Then a tier 1 Effect (the Steed waits for tier 2; Dash and Glide are dreamt), then anything left.
        VrilData wayfarer = new VrilData();
        wayfarer.awaken(VrilPath.WAYFARER);
        assertEquals(List.of(glyph("projectile"), glyph("ring"), glyph("rune"), glyph("self"), glyph("touch")),
                Spells.lessonPool(glyphs, wayfarer));
        wayfarer.learn(glyph("self"));
        assertEquals(List.of(glyph("satchel"), glyph("stride")), Spells.lessonPool(glyphs, wayfarer));
        wayfarer.learn(glyph("satchel"));
        assertEquals(ids("duration", "focus", "invert", "linger", "power", "projectile", "radius", "range",
                "ring", "rune", "split", "stride", "touch", "windcut"), Spells.lessonPool(glyphs, wayfarer));

        // Seeker: Mark and Truestrike bind Touch, Projectile or Beam (tier 2); Sense, Self or Ring.
        VrilData seeker = new VrilData();
        seeker.awaken(VrilPath.SEEKER);
        assertEquals(List.of(glyph("projectile"), glyph("ring"), glyph("self"), glyph("touch")),
                Spells.lessonPool(glyphs, seeker));
        seeker.learn(glyph("ring"));
        assertEquals(List.of(glyph("sense")), Spells.lessonPool(glyphs, seeker));
    }

    @Test void everyEffectFitsTheWheel() throws IOException {
        Map<ResourceLocation, Glyph> glyphs = glyphs();
        Map<VrilPath, Integer> perPath = new java.util.EnumMap<>(VrilPath.class);
        int forms = 0, modifiers = 0;
        for (Map.Entry<ResourceLocation, Glyph> e : glyphs.entrySet()) {
            Glyph g = e.getValue();
            assertTrue(GlyphOrder.rank(e.getKey().getPath()) < Integer.MAX_VALUE, e.getKey() + " has a place on the wheel");
            switch (g.kind()) {
                case FORM -> forms++;
                case MODIFIER -> modifiers++;
                case EFFECT -> perPath.merge(g.path(), 1, Integer::sum);
            }
        }
        assertTrue(forms <= GlyphOrder.RING_SEGMENTS && modifiers <= GlyphOrder.RING_SEGMENTS);
        perPath.forEach((path, n) -> assertTrue(n <= (path == VrilPath.NONE ? GlyphOrder.PATHLESS_COLUMN
                : GlyphOrder.RING_SEGMENTS), path + " has " + n + " Effects: more than its ring holds"));
        for (VrilPath path : VrilPath.AWAKENABLE) {
            List<String> order = switch (path) {
                case KEEPER -> GlyphOrder.KEEPER;
                case HOLLOW -> GlyphOrder.HOLLOW;
                case WAYFARER -> GlyphOrder.WAYFARER;
                case SEEKER -> GlyphOrder.SEEKER;
                default -> List.of();
            };
            for (String id : order) assertEquals(path, glyphs.get(glyph(id)).path(), id + " sits in its Path's ring");
        }
    }

    @Test void everyEffectHasItsOwnIcon() throws IOException {
        Map<ResourceLocation, ResourceLocation> seen = new java.util.HashMap<>();
        for (Map.Entry<ResourceLocation, Glyph> e : glyphs().entrySet()) {
            if (e.getValue().kind() != Glyph.Kind.EFFECT) continue;
            ResourceLocation other = seen.put(e.getValue().icon(), e.getKey());
            assertNull(other, e.getKey() + " shares its icon with " + other);
        }
    }

    @Test void everyPathHasADamageEffectFromTierOne() throws IOException {
        for (VrilPath path : VrilPath.AWAKENABLE) {
            assertTrue(glyphs().entrySet().stream().anyMatch(e -> e.getValue().path() == path
                    && e.getValue().tier() == 1 && e.getValue().learnedFrom() == Glyph.Source.SHRINE
                    && GlyphEffects.DAMAGE.contains(e.getKey().getPath())
                    && GlyphEffects.nature(e.getKey().getPath(), false) == GlyphEffects.Nature.HARMFUL),
                    path + " can fight from tier 1");
        }
    }
}
