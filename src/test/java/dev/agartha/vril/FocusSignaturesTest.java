package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.item.VrilFocusItem.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

class FocusSignaturesTest {
    private static final List<String> FORMS = List.of("touch", "projectile", "ring", "cone", "beam", "rune", "self");

    /** Strength per Vril: what a focus gets out of a cast of that Form. */
    private static float value(Kind kind, String form) {
        return kind.strengthFactor(form) / kind.costFactor(form);
    }

    @Test
    void everyHeldFocusIsBestAtSomeForm() {
        for (Kind kind : List.of(Kind.STAFF, Kind.ROD, Kind.MOONGLASS, Kind.BONE)) {
            boolean best = FORMS.stream().anyMatch(form -> java.util.Arrays.stream(Kind.values())
                    .filter(other -> other != kind).allMatch(other -> value(kind, form) > value(other, form)));
            assertTrue(best, kind + " should beat every other focus at one Form");
        }
    }

    @Test
    void onlyTheSpiritwoodStaffLeadsRituals() {
        for (Kind kind : Kind.values()) assertEquals(kind == Kind.STAFF, kind.rituals(), kind.name());
    }

    @Test
    void boneFocusCarriesShort() {
        assertEquals(VrilBalance.BONE_FOCUS_RANGE, Kind.BONE.rangeFactor("projectile"));
        assertEquals(VrilBalance.BONE_FOCUS_RANGE, Kind.BONE.rangeFactor("beam"));
        assertEquals(1F, Kind.BONE.rangeFactor("touch"));
        assertEquals(1F, Kind.MOONGLASS.rangeFactor("beam"));
    }

    @Test
    void rootedAfterStandingStillAndSpentByACast() {
        var s = new FocusSignatures.State();
        for (int i = 1; i < VrilBalance.ROOTED_TICKS; i++) FocusSignatures.tickRooted(s, true, true);
        assertFalse(s.rooted());
        assertTrue(FocusSignatures.tickRooted(s, true, true));
        var plan = FocusSignatures.plan(s, Kind.STAFF, "ring", false, 0);
        assertEquals(VrilBalance.ROOTED_COST, plan.cost());
        assertEquals(FocusSignatures.Plan.NONE, FocusSignatures.plan(s, Kind.ROD, "ring", false, 0));
        FocusSignatures.commit(s, Kind.STAFF, "ring", plan, 0);
        assertFalse(s.rooted());
        for (int i = 0; i < VrilBalance.ROOTED_TICKS; i++) FocusSignatures.tickRooted(s, true, true);
        FocusSignatures.tickRooted(s, true, false);
        assertFalse(s.rooted(), "moving breaks it");
    }

    @Test
    void rodChargesStackFadeAndSpend() {
        var s = new FocusSignatures.State();
        for (int i = 0; i < 5; i++) FocusSignatures.addCharge(s, 100);
        assertEquals(VrilBalance.ROD_MAX_CHARGES, s.charges(100));
        var plan = FocusSignatures.plan(s, Kind.ROD, "touch", false, 101);
        assertEquals(1F + VrilBalance.ROD_CHARGE_STRENGTH * 3, plan.strength(), 1e-6);
        assertEquals(0, s.charges(100 + VrilBalance.ROD_CHARGE_TICKS));
        FocusSignatures.commit(s, Kind.ROD, "touch", plan, 101);
        assertEquals(0, s.charges(102));
    }

    @Test
    void weaveNeedsTwoFormsThenAThird() {
        var s = new FocusSignatures.State();
        FocusSignatures.commit(s, Kind.MOONGLASS, "beam", FocusSignatures.plan(s, Kind.MOONGLASS, "beam", false, 0), 0);
        FocusSignatures.commit(s, Kind.MOONGLASS, "beam", FocusSignatures.plan(s, Kind.MOONGLASS, "beam", false, 10), 10);
        assertFalse(s.weaveReady(11), "the same Form twice weaves nothing");
        FocusSignatures.commit(s, Kind.MOONGLASS, "ring", FocusSignatures.plan(s, Kind.MOONGLASS, "ring", false, 20), 20);
        assertTrue(s.weaveReady(21));
        assertEquals(FocusSignatures.Plan.NONE, FocusSignatures.plan(s, Kind.MOONGLASS, "ring", false, 30));
        var woven = FocusSignatures.plan(s, Kind.MOONGLASS, "projectile", false, 30);
        assertTrue(woven.weave());
        FocusSignatures.commit(s, Kind.MOONGLASS, "projectile", woven, 30);
        assertFalse(s.weaveReady(31));
    }

    @Test
    void weaveWindowCloses() {
        var s = new FocusSignatures.State();
        FocusSignatures.commit(s, Kind.MOONGLASS, "beam", FocusSignatures.Plan.NONE, 0);
        FocusSignatures.commit(s, Kind.MOONGLASS, "ring", FocusSignatures.Plan.NONE, VrilBalance.WEAVE_WINDOW + 1);
        assertFalse(s.weaveReady(VrilBalance.WEAVE_WINDOW + 2));
    }

    @Test
    void overcastOnlyOnCooldownAndThenRests() {
        var s = new FocusSignatures.State();
        assertEquals(FocusSignatures.Plan.NONE, FocusSignatures.plan(s, Kind.BONE, "touch", false, 0));
        var plan = FocusSignatures.plan(s, Kind.BONE, "touch", true, 0);
        assertTrue(plan.overcast());
        assertEquals(VrilBalance.OVERCAST_COST, plan.cost());
        FocusSignatures.commit(s, Kind.BONE, "touch", plan, 0);
        assertFalse(FocusSignatures.plan(s, Kind.BONE, "touch", true, VrilBalance.OVERCAST_COOLDOWN - 1).overcast());
        assertTrue(FocusSignatures.plan(s, Kind.BONE, "touch", true, VrilBalance.OVERCAST_COOLDOWN).overcast());
    }

    @Test
    void reflexOpensOnAHitOncePerRest() {
        var s = new FocusSignatures.State();
        assertTrue(FocusSignatures.onHurt(s, 0));
        assertFalse(FocusSignatures.onHurt(s, 5));
        assertTrue(FocusSignatures.plan(s, Kind.GAUNTLET, "touch", true, 10).reflex());
        assertFalse(FocusSignatures.plan(s, Kind.GAUNTLET, "touch", true, VrilBalance.REFLEX_WINDOW).reflex());
        assertTrue(FocusSignatures.onHurt(s, VrilBalance.REFLEX_COOLDOWN));
    }
}
