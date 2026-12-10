package dev.agartha.vril;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where each glyph sits on the glyph wheel: Glyph Compendium order, grouped by Path, rather than
 * alphabetical, so related glyphs stay together and every glyph keeps its place as more are learned.
 */
public final class GlyphOrder {
    public static final List<String> FORMS = List.of("self", "touch", "projectile", "ring", "cone", "beam", "rune");
    public static final List<String> KEEPER = List.of("light", "heal", "radiance", "ward", "restore", "grow", "barrier",
            "cleanse", "bless", "last_light", "dawn");
    public static final List<String> HOLLOW = List.of("shadow", "devour", "shadowsight", "shadowstep", "drain", "fear", "silence",
            "blast", "hollow_step", "thrall", "void_collapse");
    public static final List<String> WAYFARER = List.of("dash", "glide", "satchel", "stride", "windcut", "steed", "push",
            "waterstride", "hover", "recall", "homeward", "rift");
    public static final List<String> SEEKER = List.of("sense", "mark", "truestrike", "remembrance", "reveal", "far_eye",
            "gate", "dispel", "truesight", "hindsight");
    public static final List<String> PATHLESS = List.of("edge", "frost", "ember", "tidebreath", "slumber");
    public static final List<String> MODIFIERS = List.of("power", "focus", "duration", "radius", "range", "linger",
            "split", "invert", "leyline", "echo", "delay", "quicken");

    /** One ring holds this many glyphs; the Pathless column this many Effects. */
    public static final int RING_SEGMENTS = 12, PATHLESS_COLUMN = 6;

    private static final Map<String, Integer> RANK = new HashMap<>();

    static {
        int i = 0;
        for (List<String> group : List.of(FORMS, KEEPER, HOLLOW, WAYFARER, SEEKER, PATHLESS, MODIFIERS)) {
            for (String id : group) RANK.put(id, i++);
        }
    }

    private GlyphOrder() {
    }

    /** The glyph's place (by id path); glyphs not listed sort after every listed one. */
    public static int rank(String glyph) {
        return RANK.getOrDefault(glyph, Integer.MAX_VALUE);
    }
}
