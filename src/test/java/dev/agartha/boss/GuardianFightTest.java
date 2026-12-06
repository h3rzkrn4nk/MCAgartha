package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GuardianFightTest {
    @Test void burstDamageCannotSkipObjectivesOrTheNextPhase() {
        assertEquals(56, GuardianFight.limitPhaseDamage("astral_trials", 168, 1000));
        assertEquals(0, GuardianFight.limitPhaseDamage("astral_trials", 112, 1000));
        assertEquals("", GuardianFight.nextPhase("astral_trials", 112, 2, 0));
        assertEquals("guardian_forms", GuardianFight.nextPhase("astral_trials", 112, 3, 0));
        assertEquals(56, GuardianFight.limitPhaseDamage("guardian_forms", 112, 1000));
        assertEquals(0, GuardianFight.limitPhaseDamage("guardian_forms", 56, 1000));
        assertEquals("", GuardianFight.nextPhase("guardian_forms", 56, 3, 3));
        assertEquals("collapsing_threshold", GuardianFight.nextPhase("guardian_forms", 56, 3, 7));
        assertEquals(56, GuardianFight.limitPhaseDamage("collapsing_threshold", 56, 1000));
    }

    @Test void allPhasesRequireTheSelectedNumberOfDodges() {
        for(String phase:new String[]{"astral_trials","guardian_forms","collapsing_threshold"}) {
            int min=GuardianFight.minimumDodges(phase),max=GuardianFight.maximumDodges(phase);
            assertTrue(min>3 && max>min);
            var random=net.minecraft.util.RandomSource.create(7531);
            var rolls=new java.util.HashSet<Integer>();
            for(int i=0;i<200;i++) {
                int rolled=GuardianFight.rollDodgeRequirement(phase,random);
                assertTrue(rolled>=min && rolled<=max);
                rolls.add(rolled);
            }
            assertEquals(max-min+1,rolls.size());
            for(int required=min;required<=max;required++) {
                assertFalse(GuardianFight.exposureReady(phase,required-1,required));
                assertTrue(GuardianFight.exposureReady(phase,required,required));
            }
        }
        assertFalse(GuardianFight.platformOverdue(GuardianFight.PLATFORM_GRACE));
        assertTrue(GuardianFight.platformOverdue(GuardianFight.PLATFORM_GRACE+1));
        assertTrue(GuardianFight.PLATFORM_LIFETIME>=160);
        assertEquals(110,GuardianFight.PHASE_EXPOSURE_TICKS_FOR_TEST);
        assertTrue(GuardianFight.phaseHealth("astral_trials")>=168);
        assertTrue(GuardianFight.phaseHealth("guardian_forms")>=112);
        assertTrue(GuardianFight.phaseHealth("collapsing_threshold")>=56);
    }

    @Test void visualTexturesFollowTheFightForms() {
        assertEquals(1,GuardianFight.visualPhase("astral_trials",0));
        assertEquals(2,GuardianFight.visualPhase("guardian_forms",0));
        assertEquals(3,GuardianFight.visualPhase("guardian_forms",180));
        assertEquals(4,GuardianFight.visualPhase("guardian_forms",360));
        assertEquals(4,GuardianFight.visualPhase("collapsing_threshold",0));
    }

    @Test void allPhasesRequireDodgesBeforeBriefExposure() {
        assertTrue(GuardianFight.dodgeGated("astral_trials"));
        assertTrue(GuardianFight.dodgeGated("guardian_forms"));
        assertTrue(GuardianFight.dodgeGated("collapsing_threshold"));
        assertTrue(GuardianFight.attacksPaused("astral_trials",1));
        assertTrue(GuardianFight.attacksPaused("guardian_forms",80));
        assertFalse(GuardianFight.attacksPaused("guardian_forms",0));
        assertTrue(GuardianFight.attacksPaused("collapsing_threshold",80));
        assertFalse(GuardianFight.phaseDamageAllowed("astral_trials",0));
        assertFalse(GuardianFight.phaseDamageAllowed("guardian_forms",0));
        assertTrue(GuardianFight.phaseDamageAllowed("guardian_forms",1));
        assertFalse(GuardianFight.phaseDamageAllowed("collapsing_threshold",0));
        assertTrue(GuardianFight.phaseDamageAllowed("collapsing_threshold",1));
    }

    @Test void guardianFacesThePlayerAndRepelsMoreStronglyInLaterPhases() {
        assertEquals(0,GuardianFight.facingYaw(0,1),.0001);
        assertEquals(-180,GuardianFight.facingYaw(0,-1),.0001);
        double astral=GuardianFight.repulsionStrength("astral_trials",1);
        double forms=GuardianFight.repulsionStrength("guardian_forms",1);
        double finalPhase=GuardianFight.repulsionStrength("collapsing_threshold",1);
        assertTrue(astral>0 && astral<forms && forms<finalPhase);
        assertEquals(0,GuardianFight.repulsionStrength("guardian_forms",4));
        assertEquals(.10,GuardianFight.astralCurrentPush(100),.000001);
        assertEquals(-.10,GuardianFight.astralCurrentPush(220),.000001);
        assertEquals(.85F,GuardianFight.DAMAGE_SCALE,.00001);
    }
}
