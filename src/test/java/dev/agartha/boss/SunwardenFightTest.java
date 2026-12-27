package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SunwardenFightTest {
    @Test void threeCleanPatternsEarnAnOpeningEvenWithAHitBetweenThem() {
        int count = SunwardenFight.dodgeProgress(0, false);
        count = SunwardenFight.dodgeProgress(count, true);
        assertEquals(1, count);
        count = SunwardenFight.dodgeProgress(count, false);
        assertTrue(count < SunwardenFight.REQUIRED_DODGES);
        assertEquals(SunwardenFight.REQUIRED_DODGES, SunwardenFight.dodgeProgress(count, false));
    }

    @Test void phasesFollowHealth() {
        assertEquals("", SunwardenFight.nextPhase(SunwardenFight.BLADE, SunwardenFight.MAX_HEALTH));
        assertEquals(SunwardenFight.MIRRORS, SunwardenFight.nextPhase(SunwardenFight.BLADE, SunwardenFight.phaseFloor(SunwardenFight.BLADE)));
        assertEquals(SunwardenFight.OVERCHARGE, SunwardenFight.nextPhase(SunwardenFight.MIRRORS, SunwardenFight.phaseFloor(SunwardenFight.MIRRORS)));
        assertEquals("", SunwardenFight.nextPhase(SunwardenFight.OVERCHARGE, 1));
        for (String phase : SunwardenFight.PHASES)
            assertTrue(SunwardenFight.phaseHealth(phase) > SunwardenFight.phaseFloor(phase), phase);
    }

    @Test void hitsStopAtThePhaseFloor() {
        assertEquals(10, ArenaBossFight.limit(200, 180, 10));
        assertEquals(5, ArenaBossFight.limit(185, 180, 10));
        assertEquals(0, ArenaBossFight.limit(180, 180, 10));
    }

    /** Every sunlit mirror can be solved: turned onto another mirror, which is turned onto the ward. */
    @Test void everyMirrorCourtCanBeSolved() {
        int[][] spots = SunwardenFight.MIRROR_SPOTS;
        for (int sunlit = 0; sunlit < spots.length; sunlit++) {
            boolean solvable = false;
            for (int first = 0; first < 8 && !solvable; first++) {
                double[] d = MirrorHeadings.headingVector(first);
                // The first leg may not strike the ward itself (it would only glance off).
                if (strikes(spots[sunlit], d, 0, 0, SunwardenFight.WARD_RADIUS)) continue;
                for (int other = 0; other < spots.length && !solvable; other++) {
                    if (other == sunlit || !strikes(spots[sunlit], d, spots[other][0], spots[other][1], SunwardenFight.MIRROR_REACH)) continue;
                    for (int second = 0; second < 8 && !solvable; second++)
                        solvable = strikes(spots[other], MirrorHeadings.headingVector(second), 0, 0, SunwardenFight.WARD_RADIUS);
                }
            }
            assertTrue(solvable, "sunlit mirror " + sunlit);
        }
    }

    private static boolean strikes(int[] from, double[] d, double tx, double tz, double reach) {
        double mx = tx - from[0], mz = tz - from[1], along = mx * d[0] + mz * d[1];
        return along > .5 && along < SunwardenFight.RADIUS * 2 && Math.abs(mx * d[1] - mz * d[0]) <= reach;
    }

    @Test void pillarsShadeTheFarSideOnly() {
        assertTrue(SunwardenFight.shaded(0, 0, 9, 0, 7, 0));
        assertFalse(SunwardenFight.shaded(0, 0, 0, 9, 7, 0));
        assertFalse(SunwardenFight.shaded(0, 0, 5, 0, 7, 0), "in front of the pillar");
    }

    @Test void everyOverchargePatternLeavesSafeGround() {
        for (int pattern = 0; pattern < SunwardenFight.PATTERNS; pattern++)
            for (int half = 0; half < 24; half += 6) {
                int safe = 0, burnt = 0;
                for (double x = -9; x <= 9; x += .5)
                    for (double z = -9; z <= 9; z += .5) {
                        if (Math.hypot(x, z) > SunwardenFight.RADIUS - 1) continue;
                        if (SunwardenFight.burns(pattern, half, x, z)) burnt++; else safe++;
                    }
                assertTrue(safe > 20 && burnt > 20, "pattern " + pattern + " half " + half + ": " + safe + " safe, " + burnt + " burnt");
            }
    }

    @Test void overchargeQuickens() {
        assertEquals(SunwardenFight.FIRST_TELEGRAPH, SunwardenFight.patternTelegraph(0));
        assertTrue(SunwardenFight.patternTelegraph(3) < SunwardenFight.patternTelegraph(2));
        assertEquals(SunwardenFight.LAST_TELEGRAPH, SunwardenFight.patternTelegraph(100));
    }
}
