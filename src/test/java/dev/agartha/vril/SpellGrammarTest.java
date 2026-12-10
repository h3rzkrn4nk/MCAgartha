package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class SpellGrammarTest {
    private static final ResourceLocation SELF = id("self");
    private static final ResourceLocation PROJECTILE = id("projectile");
    private static final ResourceLocation HEAL = id("heal");
    private static final ResourceLocation SHADOW = id("shadow");
    private static final ResourceLocation POWER = id("power");

    private static final Glyph G_SELF = glyph(Glyph.Kind.FORM, 2, 1, 0, 1, 0, 0, List.of());
    private static final Glyph G_PROJECTILE = glyph(Glyph.Kind.FORM, 6, 1, 0, 1, 0, 0, List.of());
    private static final Glyph G_HEAL = glyph(Glyph.Kind.EFFECT, 18, 1, 4, 1, 0, 60, List.of());
    private static final Glyph G_SHADOW = glyph(Glyph.Kind.EFFECT, 14, 1, 6, 1, 0.02F, 20, List.of(PROJECTILE));
    private static final Glyph G_POWER = new Glyph(Glyph.Kind.MODIFIER, VrilPath.NONE, 0, 0, 1.6F, 0, 1.75F, 0, 0,
            List.of(), VrilBalance.STRONG_MAGIC_FIELD, Glyph.Source.SHRINE, id("glyph/x"));

    /** More distinct Modifiers, to reach the length limit (three Modifiers, the Moonglass Staff's). */
    private static final List<ResourceLocation> EXTRA_MODIFIERS = List.of(id("radius"), id("range"), id("focus"));

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("agartha", path);
    }

    private static Glyph glyph(Glyph.Kind kind, float cost, float costMul, float magnitude, float magMul,
            float corruption, int cooldown, List<ResourceLocation> forms) {
        return new Glyph(kind, VrilPath.NONE, 0, cost, costMul, magnitude, magMul, corruption, cooldown, forms,
                0F, Glyph.Source.AWAKENING, id("glyph/x"));
    }

    private static SpellGrammar.Entry e(ResourceLocation id) {
        Glyph g = id.equals(SELF) ? G_SELF : id.equals(PROJECTILE) ? G_PROJECTILE : id.equals(HEAL) ? G_HEAL
                : id.equals(SHADOW) ? G_SHADOW : id.equals(POWER) || EXTRA_MODIFIERS.contains(id) ? G_POWER : null;
        return new SpellGrammar.Entry(id, g);
    }

    private static SpellGrammar.Problem check(ResourceLocation... ids) {
        Set<ResourceLocation> known = new HashSet<>(List.of(SELF, PROJECTILE, HEAL, SHADOW, POWER));
        known.addAll(EXTRA_MODIFIERS);
        return SpellGrammar.check(Arrays.stream(ids).map(SpellGrammarTest::e).toList(), known);
    }

    @Test void validSpells() {
        assertEquals(SpellGrammar.Problem.NONE, check(SELF, HEAL));
        assertEquals(SpellGrammar.Problem.NONE, check(PROJECTILE, SHADOW, POWER));
    }

    @Test void orderAndShape() {
        assertEquals(SpellGrammar.Problem.TOO_SHORT, check(SELF));
        assertEquals(SpellGrammar.Problem.FORM_FIRST, check(HEAL, SELF));
        assertEquals(SpellGrammar.Problem.EFFECT_SECOND, check(SELF, PROJECTILE));
        assertEquals(SpellGrammar.Problem.MODIFIERS_LAST, check(SELF, HEAL, SHADOW));
        assertEquals(SpellGrammar.Problem.DUPLICATE_MODIFIER, check(SELF, HEAL, POWER, POWER));
        assertEquals(SpellGrammar.Problem.NONE, check(SELF, HEAL, POWER, EXTRA_MODIFIERS.get(0), EXTRA_MODIFIERS.get(1)));
        assertEquals(SpellGrammar.Problem.TOO_LONG, check(SELF, HEAL, POWER, EXTRA_MODIFIERS.get(0),
                EXTRA_MODIFIERS.get(1), EXTRA_MODIFIERS.get(2)));
    }

    @Test void bindingAndKnowledge() {
        assertEquals(SpellGrammar.Problem.DOES_NOT_BIND, check(SELF, SHADOW));
        assertEquals(SpellGrammar.Problem.UNKNOWN_GLYPH, check(SELF, id("nonexistent")));
        assertEquals(SpellGrammar.Problem.NOT_KNOWN, SpellGrammar.check(List.of(e(SELF), e(HEAL)), Set.of(SELF)));
    }

    @Test void costMagnitudeCorruptionCooldown() {
        List<Glyph> bolt = List.of(G_PROJECTILE, G_SHADOW);
        assertEquals(20F, SpellGrammar.cost(bolt), 1e-5);
        assertEquals(6F, SpellGrammar.magnitude(bolt), 1e-5);
        assertEquals(0.02F, SpellGrammar.corruption(bolt), 1e-6);
        assertEquals(20, SpellGrammar.cooldown(bolt));

        List<Glyph> strong = List.of(G_PROJECTILE, G_SHADOW, G_POWER);
        assertEquals(32F, SpellGrammar.cost(strong), 1e-4);
        assertEquals(10.5F, SpellGrammar.magnitude(strong), 1e-4);
        // Power still works away from a field, at x1.5 the cost; the strength is unchanged.
        assertEquals(32F, SpellGrammar.cost(strong, VrilBalance.STRONG_MAGIC_FIELD), 1e-4);
        assertEquals(48F, SpellGrammar.cost(strong, 0F), 1e-4);
        assertEquals(20F, SpellGrammar.cost(bolt, 0F), 1e-5);

        // Only the Effect sets the cooldown; the minimum pause applies when it has none.
        assertEquals(60, SpellGrammar.cooldown(List.of(G_SELF, G_HEAL, G_POWER)));
        assertEquals(VrilBalance.MIN_CAST_COOLDOWN, SpellGrammar.cooldown(List.of(G_SELF, G_POWER)));
    }
}
