package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class AvatarFightTest {
    @Test void mirrorHeadingsRoundTripThroughTheBlockState() {
        for (int heading = 0; heading < 8; heading++) {
            Direction facing = MirrorHeadings.headingFacing(heading);
            assertEquals(heading, MirrorHeadings.heading(facing, MirrorHeadings.headingDiagonal(heading)));
        }
        double[] south = MirrorHeadings.headingVector(0), west = MirrorHeadings.headingVector(2);
        assertEquals(1, south[1], 1e-9);
        assertEquals(-1, west[0], 1e-9);
    }

    @Test void healthGrowsHalfAgainPerExtraPlayer() {
        assertEquals(AvatarFight.BASE_HEALTH, AvatarFight.maxHealth(0));
        assertEquals(AvatarFight.BASE_HEALTH, AvatarFight.maxHealth(1));
        assertEquals(AvatarFight.BASE_HEALTH * 2, AvatarFight.maxHealth(3));
    }

    @Test void everyPhaseIsPlayedInOrder() {
        float max = 600;
        assertEquals("", AvatarFight.nextPhase(AvatarFight.CORONA, max, max));
        assertEquals(AvatarFight.ECLIPSE, AvatarFight.nextPhase(AvatarFight.CORONA, max * AvatarFight.ECLIPSE_AT, max));
        assertEquals("", AvatarFight.nextPhase(AvatarFight.ECLIPSE, max * .5F, max));
        assertEquals(AvatarFight.BLACK_NOON, AvatarFight.nextPhase(AvatarFight.ECLIPSE, max * AvatarFight.NOON_AT, max));
        assertEquals("", AvatarFight.nextPhase(AvatarFight.BLACK_NOON, 1, max));
        // A phase's floor stops a big hit from skipping the next one.
        assertEquals(max * AvatarFight.ECLIPSE_AT, AvatarFight.phaseFloor(AvatarFight.CORONA, max));
        assertEquals(0, AvatarFight.phaseFloor(AvatarFight.BLACK_NOON, max));
        assertEquals(0, ArenaBossFight.limit(max * AvatarFight.ECLIPSE_AT, AvatarFight.phaseFloor(AvatarFight.CORONA, max), 50));
        for (String phase : AvatarFight.PHASES)
            assertEquals(AvatarFight.phaseHealth(phase, max) <= max, true);
    }

    @Test void collapseAlwaysLeavesASafeRing() {
        for (double r = 0; r < HeartSite.CHAMBER_RADIUS; r += .5)
            assertNotEquals(AvatarFight.collapseBurns(true, r), AvatarFight.collapseBurns(false, r), "radius " + r);
    }

    @Test void eclipseBeamIsANarrowLineFromTheCentre() {
        assertTrue(AvatarFight.inBeam(10, 0, 20, 0));
        assertTrue(AvatarFight.inBeam(10, 0, 5, 1));
        assertFalse(AvatarFight.inBeam(10, 0, 5, 3));
        assertFalse(AvatarFight.inBeam(10, 0, -10, 0), "the beam runs only one way");
    }

    @Test void endingsHaveDistinctMarks() {
        assertEquals(3, AvatarFight.Ending.values().length);
        for (AvatarFight.Ending e : AvatarFight.Ending.values()) {
            assertNotEquals(AvatarFight.VICTORY_MARK, e.mark);
            assertSame(e, AvatarFight.Ending.of(e.id));
        }
    }

    @Test void poseFollowsTheFight() {
        assertEquals(BossPose.IDLE, AvatarFight.pose(AvatarFight.CORONA, 0, false, false, false));
        assertEquals(BossPose.CHARGE, AvatarFight.pose(AvatarFight.CORONA, 0, false, false, true));
        assertEquals(BossPose.DIVE, AvatarFight.pose(AvatarFight.CORONA, 0, false, true, true), "the pulse wind-up wins over a cast");
        assertEquals(BossPose.SHROUD, AvatarFight.pose(AvatarFight.ECLIPSE, 0, false, false, false));
        assertEquals(BossPose.CHARGE, AvatarFight.pose(AvatarFight.ECLIPSE, 0, true, false, false), "charging an eclipse beam");
        assertEquals(BossPose.DOWN, AvatarFight.pose(AvatarFight.ECLIPSE, 40, true, false, false), "staggered on the lens");
        assertEquals(BossPose.ENRAGED, AvatarFight.pose(AvatarFight.BLACK_NOON, 0, false, false, false));
        assertEquals(BossPose.CHARGE, AvatarFight.pose(AvatarFight.BLACK_NOON, 0, false, false, true));
    }

    @Test void newPosesAreAppended() {
        // Poses sync by ordinal: the Sunwarden's and the Gale's keep their numbers.
        assertEquals(4, BossPose.DOWN.ordinal());
        assertEquals(5, BossPose.SHROUD.ordinal());
        assertEquals(6, BossPose.ENRAGED.ordinal());
    }
}
