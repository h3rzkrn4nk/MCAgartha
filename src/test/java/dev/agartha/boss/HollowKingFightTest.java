package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import dev.agartha.entity.HollowKing.Action;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilPath;

class HollowKingFightTest {
    @Test void onlyAnActiveHollowPathInheritsTheCrownAndBlade() {
        var paths = new VrilData();
        assertFalse(HollowThrone.inheritsRegalia(paths));
        paths.awaken(VrilPath.KEEPER);
        assertFalse(HollowThrone.inheritsRegalia(paths));
        paths.awaken(VrilPath.HOLLOW);
        assertTrue(HollowThrone.inheritsRegalia(paths));
        paths.quiet(VrilPath.HOLLOW);
        assertFalse(HollowThrone.inheritsRegalia(paths));
    }

    @Test void cleaveStopsAtTheBackAndTheOuterRim() {
        assertTrue(HollowKingFight.hits(Action.CLEAVE,6,0,0,2));
        assertFalse(HollowKingFight.hits(Action.CLEAVE,6.1,0,0,10));
        assertFalse(HollowKingFight.hits(Action.CLEAVE,-1,0,0,10));
        assertTrue(HollowKingFight.hits(Action.CLEAVE,2,4,Math.PI/2,10));
    }

    @Test void forkHasThreeDistinctLanesWithSafeGaps() {
        for (int i=-1; i<=1; i++) {
            double angle = i*Math.PI/6;
            assertTrue(HollowKingFight.hits(Action.FORK,8*Math.cos(angle),8*Math.sin(angle),0,10));
        }
        assertFalse(HollowKingFight.hits(Action.FORK,8*Math.cos(Math.PI/12),8*Math.sin(Math.PI/12),0,10));
        assertFalse(HollowKingFight.hits(Action.BOLT,7,4,0,10));
        assertFalse(HollowKingFight.hits(Action.FORK,12,0,0,10));
    }

    @Test void courtTeachesTheBoltAndDrainNeverCleavesFromTheAir() {
        assertEquals(Action.BOLT,HollowKingFight.chooseAttack(HollowKingFight.COURT,0,3));
        assertEquals(Action.CLEAVE,HollowKingFight.chooseAttack(HollowKingFight.COURT,1,3));
        assertEquals(Action.FORK,HollowKingFight.chooseAttack(HollowKingFight.DRAIN,1,3));
        assertEquals(Action.FORK,HollowKingFight.chooseAttack(HollowKingFight.COLLAPSE,0,10));
    }

    @Test void phasesFollowHealth() {
        assertEquals("", HollowKingFight.nextPhase(HollowKingFight.COURT, HollowKingFight.MAX_HEALTH));
        assertEquals(HollowKingFight.DRAIN, HollowKingFight.nextPhase(HollowKingFight.COURT, HollowKingFight.phaseFloor(HollowKingFight.COURT)));
        assertEquals(HollowKingFight.COLLAPSE, HollowKingFight.nextPhase(HollowKingFight.DRAIN, HollowKingFight.phaseFloor(HollowKingFight.DRAIN)));
        assertEquals("", HollowKingFight.nextPhase(HollowKingFight.COLLAPSE, 1));
        for (String phase : HollowKingFight.PHASES)
            assertTrue(HollowKingFight.phaseHealth(phase) > HollowKingFight.phaseFloor(phase), phase);
    }

    @Test void theDrainTakesVrilBeforeItWounds() {
        assertArrayEquals(new float[]{6, HollowKingFight.DRAIN_WOUND}, HollowKingFight.drain(10), "the dark takes Vril and health");
        assertArrayEquals(new float[]{0, HollowKingFight.DRAIN_WOUND}, HollowKingFight.drain(1.5F));
        assertArrayEquals(new float[]{0, HollowKingFight.EMPTY_DRAIN_WOUND}, HollowKingFight.drain(0), "an empty well wounds deeper");
    }

    @Test void poolsShelter() {
        double[][] pools = {{0, 0, 0, 0}, {10, 10, 0, 0}};
        assertTrue(HollowKingFight.inPool(1, 1, pools));
        assertTrue(HollowKingFight.inPool(10, 12, pools));
        assertFalse(HollowKingFight.inPool(5, 5, pools));
    }

    @Test void theCollapseQuickens() {
        assertEquals(HollowKingFight.FIRST_GAP, HollowKingFight.fallGap(0));
        assertTrue(HollowKingFight.fallGap(5) < HollowKingFight.fallGap(4));
        assertEquals(HollowKingFight.LAST_GAP, HollowKingFight.fallGap(100));
        // The gap runs after a stone lands: even at its fastest, a second of respite between falls.
        assertTrue(HollowKingFight.fallGap(100) >= 20);
        assertEquals(3, HollowKingFight.stones(1));
    }

    @Test void hollowCastersHitHarder() {
        assertEquals(10, HollowKingFight.hollowHit(10, false));
        assertEquals(12.5F, HollowKingFight.hollowHit(10, true));
    }

    @Test void torchesAndLanternsScatterSummons() {
        assertTrue(HollowKingFight.bright(14), "torch");
        assertTrue(HollowKingFight.bright(15), "lantern, glowstone");
        assertTrue(HollowKingFight.bright(10), "soul torch");
        assertFalse(HollowKingFight.bright(7), "redstone torch");
    }

    /** Soul circles stand on open nave floor: clear of the pillar bases (generate_warrens_and_settlements.py throne_room). */
    @Test void soulCirclesAreOnOpenFloor() {
        int[] pillarX = {5, 9, 19, 23}, pillarZ = {5, 13, 19, 24};
        for (int[] c : HollowKingFight.CIRCLES) {
            assertTrue(c[1] >= 12 && c[1] <= 27 && c[0] >= 1 && c[0] <= 27, "in the nave");
            for (int px : pillarX) for (int pz : pillarZ)
                assertFalse(Math.abs(c[0] - px) <= 1 && Math.abs(c[1] - pz) <= 1, "circle " + c[0] + "," + c[1] + " on a pillar");
        }
    }
}
