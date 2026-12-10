package dev.agartha.vril;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Spell grammar (design §6 "Casting"): exactly one Form, then one Effect that binds with it,
 * then up to {@link #MAX_MODIFIERS} distinct Modifiers. Pure: glyph data is passed in.
 */
public final class SpellGrammar {
    /** The most any focus holds (the Moonglass Staff); each focus sets its own ({@link dev.agartha.item.VrilFocusItem.Kind}). */
    public static final int MAX_MODIFIERS = 3;
    public static final int MAX_LENGTH = 2 + MAX_MODIFIERS;

    public enum Problem {
        NONE,
        TOO_SHORT,
        TOO_LONG,
        UNKNOWN_GLYPH,
        NOT_KNOWN,
        FORM_FIRST,
        EFFECT_SECOND,
        MODIFIERS_LAST,
        DUPLICATE_MODIFIER,
        DOES_NOT_BIND
    }

    /** A glyph id with its data, or null data if the id is not registered. */
    public record Entry(ResourceLocation id, Glyph glyph) {}

    private SpellGrammar() {
    }

    /**
     * Checks a spell sequence.
     *
     * @param sequence the glyphs in casting order, with their data (null if unregistered)
     * @param known the glyph ids the caster has learned
     */
    public static Problem check(List<Entry> sequence, Set<ResourceLocation> known) {
        if (sequence.size() < 2) return Problem.TOO_SHORT;
        if (sequence.size() > MAX_LENGTH) return Problem.TOO_LONG;
        for (Entry e : sequence) {
            if (e.glyph() == null) return Problem.UNKNOWN_GLYPH;
            if (!known.contains(e.id())) return Problem.NOT_KNOWN;
        }
        if (sequence.get(0).glyph().kind() != Glyph.Kind.FORM) return Problem.FORM_FIRST;
        Entry effect = sequence.get(1);
        if (effect.glyph().kind() != Glyph.Kind.EFFECT) return Problem.EFFECT_SECOND;
        Set<ResourceLocation> modifiers = new HashSet<>();
        for (Entry e : sequence.subList(2, sequence.size())) {
            if (e.glyph().kind() != Glyph.Kind.MODIFIER) return Problem.MODIFIERS_LAST;
            if (!modifiers.add(e.id())) return Problem.DUPLICATE_MODIFIER;
        }
        List<ResourceLocation> forms = effect.glyph().forms();
        if (!forms.isEmpty() && !forms.contains(sequence.get(0).id())) return Problem.DOES_NOT_BIND;
        return Problem.NONE;
    }

    /** Vril cost in a full field: the glyphs' costs summed, times every modifier's cost multiplier. */
    public static float cost(List<Glyph> spell) {
        return cost(spell, 1F);
    }

    /** Vril cost where the Vril field is {@code field} (0..1): as {@link #cost(List)}, times
     *  {@link VrilBalance#WEAK_FIELD_COST_MULTIPLIER} for each glyph whose {@code min_field} isn't met. */
    public static float cost(List<Glyph> spell, float field) {
        float sum = 0F;
        float multiplier = 1F;
        for (Glyph g : spell) {
            sum += g.cost();
            if (g.kind() == Glyph.Kind.MODIFIER) multiplier *= g.costMultiplier();
            if (g.minField() > 0F && field < g.minField()) multiplier *= VrilBalance.WEAK_FIELD_COST_MULTIPLIER;
        }
        return sum * multiplier;
    }

    /** Effect strength: the effect's magnitude times every modifier's magnitude multiplier. */
    public static float magnitude(List<Glyph> spell) {
        float base = 0F;
        float multiplier = 1F;
        for (Glyph g : spell) {
            if (g.kind() == Glyph.Kind.EFFECT) base = g.magnitude();
            if (g.kind() == Glyph.Kind.MODIFIER) multiplier *= g.magnitudeMultiplier();
        }
        return base * multiplier;
    }

    /** Corruption per cast: the sum over all glyphs. */
    public static float corruption(List<Glyph> spell) {
        float sum = 0F;
        for (Glyph g : spell) sum += g.corruption();
        return sum;
    }

    /** Cooldown the cast puts on its Effect (the second glyph): the Effect's own, at least
     *  {@link VrilBalance#MIN_CAST_COOLDOWN}. Forms and modifiers add none. */
    public static int cooldown(List<Glyph> spell) {
        int effect = spell.size() >= 2 ? spell.get(1).cooldown() : 0;
        return Math.max(VrilBalance.MIN_CAST_COOLDOWN, effect);
    }
}
