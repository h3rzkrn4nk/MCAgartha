package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GuardianFightTest {
    @Test void burstDamageCannotSkipObjectivesOrTheNextPhase() {
        float forms=GuardianFight.phaseHealth("guardian_forms"),fin=GuardianFight.phaseHealth("collapsing_threshold");
        // Astral 100–75%, forms 75–45%, collapsing threshold 45–0% of 745.
        assertEquals(186.25F, GuardianFight.limitPhaseDamage("astral_trials", 745, 1000), .01);
        assertEquals(0, GuardianFight.limitPhaseDamage("astral_trials", forms, 1000), .01);
        assertEquals("", GuardianFight.nextPhase("astral_trials", forms, 2, 0));
        assertEquals("guardian_forms", GuardianFight.nextPhase("astral_trials", forms, 3, 0));
        assertEquals(223.5F, GuardianFight.limitPhaseDamage("guardian_forms", forms, 1000), .01);
        assertEquals(0, GuardianFight.limitPhaseDamage("guardian_forms", fin, 1000), .01);
        assertEquals("", GuardianFight.nextPhase("guardian_forms", fin, 3, 3));
        assertEquals("collapsing_threshold", GuardianFight.nextPhase("guardian_forms", fin, 3, 7));
        // The collapsing threshold stops at the desperate (30%) and last-stand (12%) thresholds too.
        float desperate=GuardianFight.MAX_HEALTH*GuardianFight.DESPERATE,last=GuardianFight.MAX_HEALTH*GuardianFight.LAST_STAND;
        assertEquals(fin-desperate, GuardianFight.limitPhaseDamage("collapsing_threshold", fin, 1000), .01);
        assertTrue(GuardianFight.reachesThreshold("collapsing_threshold", fin, 1000));
        assertFalse(GuardianFight.reachesThreshold("collapsing_threshold", fin, 5));
        assertEquals(desperate-last, GuardianFight.limitPhaseDamage("collapsing_threshold", desperate, 1000), .01);
        assertEquals(last, GuardianFight.limitPhaseDamage("collapsing_threshold", last, 1000), .01, "the last stretch runs to 0");
        assertFalse(GuardianFight.reachesThreshold("collapsing_threshold", last, 1000), "the killing blow isn't a threshold");
        assertTrue(GuardianFight.reachesThreshold("astral_trials", 745, 1000));
    }

    @Test void everyHitDealsOneMoreHeartAndLowHealthVolleysMixSpells() {
        assertEquals(6*.85F+1, GuardianFight.hitDamage(6), .0001);
        assertEquals(9*.85F+1, GuardianFight.hitDamage(9), .0001);
        var random=net.minecraft.util.RandomSource.create(99);
        var desperate=new java.util.HashSet<Integer>(); var last=new java.util.HashSet<Integer>();
        for(int i=0;i<200;i++) {
            assertEquals(0, GuardianFight.volleySpells(.31F, random), "a plain collapse mark above 30%");
            desperate.add(GuardianFight.volleySpells(.2F, random));
            last.add(GuardianFight.volleySpells(.1F, random));
        }
        assertEquals(java.util.Set.of(1,2), desperate);
        assertEquals(java.util.Set.of(2,3), last);
        for(var style:GuardianFight.Style.values())
            assertTrue(GuardianFight.spellRadius(style)<GuardianFight.ASTRAL_EXTRA_MIN+GuardianFight.ASTRAL_RADIUS,
                    "spells placed 5–7 blocks apart never cover every way out: "+style);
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
        assertEquals(745,GuardianFight.phaseHealth("astral_trials"),.01);
        assertEquals(558.75,GuardianFight.phaseHealth("guardian_forms"),.01);
        assertEquals(335.25,GuardianFight.phaseHealth("collapsing_threshold"),.01);
        assertTrue(GuardianFight.TELEGRAPH>=20 && GuardianFight.ASTRAL_CYCLE<90 && GuardianFight.FORMS_CYCLE<60,
                "the Guardian casts faster but still telegraphs for at least a second");
        assertTrue(GuardianFight.WATER_FORM_TELEGRAPH>GuardianFight.FORMS_TELEGRAPH
                && GuardianFight.WATER_FORM_CYCLE>GuardianFight.FORMS_CYCLE && 180%GuardianFight.WATER_FORM_CYCLE==0,
                "the rain winds up longer, leaves a wider gap and fits the 180-tick form window");
        assertEquals(5,GuardianFight.formRadius(0),.0001,"the Sentinel slam reaches 5 blocks");
        assertTrue(GuardianFight.formRadius(0)>GuardianFight.formRadius(1) && GuardianFight.formRadius(0)>GuardianFight.formRadius(2));
        // The Sentinel lands close enough that its slam threatens a player who stands still.
        assertTrue(GuardianFight.SENTINEL_CLOSE_MIN<GuardianFight.SENTINEL_RADIUS
                && GuardianFight.SENTINEL_CLOSE_MAX>GuardianFight.SENTINEL_RADIUS);
        assertTrue(GuardianFight.SENTINEL_CLOSE_TELEPORT_CHANCE>.5F);
        assertTrue(GuardianFight.PLATFORM_LIGHT>=7 && GuardianFight.PLATFORM_LIGHT<GuardianFight.GLOW_LIGHT+1);
        assertEquals(32,GuardianFight.collapseSafeRadius(0),.0001);
        assertEquals(8,GuardianFight.collapseSafeRadius(100000),.0001);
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

    @Test void astralCurrentsChannelSlightlyLongerAndComeOneToThreeAtATime() {
        assertTrue(GuardianFight.ASTRAL_TELEGRAPH>GuardianFight.TELEGRAPH && GuardianFight.ASTRAL_TELEGRAPH<=GuardianFight.TELEGRAPH+4,
                "only slightly longer");
        assertTrue(GuardianFight.ASTRAL_CYCLE>=75,"more spaced out");
        var random=net.minecraft.util.RandomSource.create(7);
        for(int trial=0;trial<500;trial++) {
            int count=1+trial%3;
            double[][] out=new double[3][2];
            GuardianFight.placeCurrents(0,0,count,random,out);
            assertEquals(0,out[0][0],1e-9); assertEquals(0,out[0][1],1e-9);
            for(int i=1;i<count;i++) {
                double d=Math.hypot(out[i][0],out[i][1]);
                assertTrue(d>=GuardianFight.ASTRAL_EXTRA_MIN-1e-9 && d<=GuardianFight.ASTRAL_EXTRA_MAX+1e-9);
            }
            // There is always a reachable spot, within 6 blocks, outside every circle.
            boolean escape=false;
            for(int a=0;a<72 && !escape;a++) {
                double x=Math.cos(a*Math.PI/36)*4.5,z=Math.sin(a*Math.PI/36)*4.5;
                boolean clear=true;
                for(int i=0;i<count;i++) clear&=Math.hypot(x-out[i][0],z-out[i][1])>=GuardianFight.ASTRAL_RADIUS+.3;
                escape=clear;
            }
            assertTrue(escape,"no escape from "+count+" currents");
        }
    }

    @Test void vulnerabilityPlatformSitsBesideTheGuardianNotOnIt() {
        double[] beside=GuardianFight.besideGuardian(0,8,0,0);
        assertEquals(3,Math.hypot(beside[0]-0,beside[1]-8),1e-9);
        assertTrue(beside[1]<8,"toward the player");
        // Rounded to blocks, the 3x3 platform never covers the Guardian's footprint (half-width .7).
        for(double gx=-20;gx<=20;gx+=3.7) for(double gz=-20;gz<=20;gz+=4.1) {
            double[] b=GuardianFight.besideGuardian(gx,gz,gx+5,gz-2);
            long cx=Math.round(b[0]),cz=Math.round(b[1]);
            boolean overlapX=Math.abs(cx-gx)<1.5+.7, overlapZ=Math.abs(cz-gz)<1.5+.7;
            assertFalse(overlapX && overlapZ,"platform covers the guardian at "+gx+","+gz);
            assertTrue(Math.hypot(b[0],b[1])<=DreamArena.GUARDIAN_RADIUS-1);
        }
    }

    @Test void exposedCoreOnABurningFloorStillSpawnsPlatformsNearThePlayer() {
        assertTrue(GuardianFight.needsRescuePlatform(true,50,Double.POSITIVE_INFINITY));
        assertTrue(GuardianFight.needsRescuePlatform(true,50,20),"only the far platform beside the Guardian");
        assertFalse(GuardianFight.needsRescuePlatform(true,50,3),"a platform is already within reach");
        assertFalse(GuardianFight.needsRescuePlatform(false,50,20),"floor not burning");
        assertFalse(GuardianFight.needsRescuePlatform(true,0,20),"not vulnerable: the attack cycle spawns platforms");
    }

    @Test void theFightOpensWithAShortCalm() {
        assertTrue(GuardianFight.START_GRACE>=40 && GuardianFight.START_GRACE<=80,"short: 2-4 seconds");
    }

    @Test void guardianSpellsCostMoreAndTrialsStayFree() {
        assertEquals(1.3F, DreamEncounterManager.GUARDIAN_VRIL_COST, 1e-6);
    }
}
