package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.RegistryOps;
import dev.agartha.compat.Input;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.junit.jupiter.api.Test;

class DreamArenaTest {
    @Test void cellsRemainDisjointAndSpawnAtTheContractHeight() {
        for(int slot : new int[]{0,1,7,50000}) {
            BlockPos o=DreamArena.origin(slot);
            assertEquals(slot*512,o.getX());
            assertEquals(80,o.getY());
            assertEquals(0,o.getZ());
            assertTrue(512>2*DreamArena.BOUNDS);
        }
        assertThrows(IllegalArgumentException.class,()->DreamArena.origin(-1));
        assertThrows(IllegalArgumentException.class,()->DreamArena.origin(50001));
    }

    @Test void guardianArenaHasAnInvisiblePhysicalPerimeter() {
        assertTrue(DreamArena.guardianRim(32,0));
        assertTrue(DreamArena.guardianRim(0,-31));
        assertFalse(DreamArena.guardianRim(28,0));
        assertFalse(DreamArena.guardianRim(33,0));
    }

    @Test void everyAirJumpFitsAConservativeSprintJumpWithLandingMargin() {
        for(int i=1;i<DreamArena.AIR.length;i++) {
            int[] from=DreamArena.AIR[i-1], to=DreamArena.AIR[i];
            int rise=to[1]-from[1];
            assertTrue(rise>=0 && rise<=1,"segment "+i+" vertical step");
            // Three-block-wide platforms: 0.2-block inset on each takeoff/landing edge.
            // We deliberately exclude the player's collision-box overhang from the allowance.
            double dx=Math.max(0,Math.abs(to[0]-from[0])-2.6);
            double dz=Math.max(0,Math.abs(to[2]-from[2])-2.6);
            double distance=Math.hypot(dx,dz);
            double height=0, vy=0.42, horizontal=0, vx=0.28+0.2;
            // Ordinary sprint movement plus vanilla sprint-jump launch impulse and air drag.
            for(int t=0;t<20;t++) {
                height+=vy;
                horizontal+=vx;
                vx=vx*0.91+0.026;
                vy=(vy-0.08)*0.98;
                if(vy<0 && height<=rise) break;
            }
            assertTrue(distance+0.4<horizontal,"segment "+i+": needs "+distance+", available "+horizontal);
        }
    }

    @Test void fireAscentIsContinuousAndEndsAtTheSummit() {
        assertEquals(0,DreamArena.fireHeight(0));
        assertEquals(DreamArena.FIRE_SUMMIT_HEIGHT,DreamArena.fireHeight(DreamArena.FIRE_SUMMIT_Z));
        for(int z=1;z<=DreamArena.FIRE_SUMMIT_Z;z++) {
            int step=DreamArena.fireHeight(z)-DreamArena.fireHeight(z-1);
            assertTrue(step>=0 && step<=1,"unclimbable step at "+z);
        }
    }

    @Test void fireApproachStartsWideAndNarrowsToTheCurrentPathWidth() {
        assertEquals(6,DreamArena.firePathHalfWidth(0));
        int previous=DreamArena.firePathHalfWidth(0);
        for(int z=1;z<=DreamArena.FIRE_PATH_TAPER_LENGTH;z++) {
            int width=DreamArena.firePathHalfWidth(z);
            assertTrue(width<=previous && width>=1,"path must narrow monotonically at z="+z);
            previous=width;
        }
        assertEquals(1,DreamArena.firePathHalfWidth(DreamArena.FIRE_PATH_TAPER_LENGTH));
        assertEquals(1,DreamArena.firePathHalfWidth(DreamArena.FIRE_SUMMIT_Z));
    }

    @Test void waterPocketsAreLargeSpheresDistributedAcrossDepthAndDistance() {
        assertTrue(DreamArena.WATER_POCKETS.length>=120,"pockets: "+DreamArena.WATER_POCKETS.length);
        assertEquals(6,DreamArena.WATER_POCKET_RADIUS);
        var radii=new java.util.HashSet<Integer>();
        for(int[] pocket:DreamArena.WATER_POCKETS) {
            assertTrue(pocket[3]>=DreamArena.WATER_POCKET_MIN_RADIUS && pocket[3]<=DreamArena.WATER_POCKET_MAX_RADIUS);
            radii.add(pocket[3]);
        }
        assertTrue(radii.size()>=4,"bubbles come in different sizes: "+radii);
        var heights=new java.util.HashSet<Integer>();
        var depths=new java.util.HashSet<Integer>();
        for(int[] pocket:DreamArena.WATER_POCKETS) {
            assertEquals(4,pocket.length);
            heights.add(pocket[1]);
            depths.add(pocket[2]);
        }
        assertTrue(heights.size()>=8);
        assertTrue(depths.size()>=10);
        assertTrue(DreamArena.waterPocketInterior(1,0,0));
        assertTrue(DreamArena.waterPocketInterior(0,0,0));
        assertTrue(DreamArena.waterPocketInterior(1,1,0));
        assertTrue(DreamArena.waterPocketInterior(3,0,0));
        assertTrue(DreamArena.waterPocketShell(6,0,0));
        assertTrue(DreamArena.waterPocketShell(4,4,0));
        assertFalse(DreamArena.waterPocketShell(4,1,0));
        for(int i=0;i<DreamArena.WATER_POCKETS.length;i++) {
            int[] p=DreamArena.WATER_POCKETS[i];
            assertTrue(p[1]-p[3]>DreamArena.WATER_BOTTOM_Y && p[1]+p[3]<0,
                    "pocket outside water depth: "+java.util.Arrays.toString(p));
            for(int j=0;j<i;j++) {
                int[] q=DreamArena.WATER_POCKETS[j];
                assertTrue(Math.sqrt(Math.pow(p[0]-q[0],2)+Math.pow(p[1]-q[1],2)+Math.pow(p[2]-q[2],2))>=Math.max(p[3],q[3])+1,
                        "pockets nearly coincide: "+java.util.Arrays.toString(p)+" / "+java.util.Arrays.toString(q));
            }
        }
    }

    @Test void extendedAirRouteHasStableRestIslandsAndPhysicallyDisappearingPlatforms() {
        assertTrue(DreamArena.AIR.length>=31);
        assertTrue(DreamArena.AIR[DreamArena.AIR.length-1][2]>=150);
        for(int i=0;i<DreamArena.AIR.length;i++) {
            boolean visible=false,warning=false,invisible=false;
            for(int tick=0;tick<800;tick+=5) {
                int phase=DreamTrials.airPlatformPhase(i,tick,123);
                var material=DreamTrials.airMaterial(i,tick,123);
                boolean collidable=!material.defaultBlockState().getCollisionShape(
                        net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty();
                if(phase==2) {
                    assertSame(net.minecraft.world.level.block.Blocks.AIR,material);
                    assertFalse(collidable,"disappearing platforms must lose collision");
                } else {
                    assertTrue(collidable);
                    visible|=phase==0;
                    warning|=phase==1;
                }
                invisible|=phase==2;
            }
            assertTrue(visible);
            if(DreamTrials.airSafe(i,123)) {
                assertFalse(warning,"safe island never warns");
                assertFalse(invisible,"safe island must stay solid");
                assertSame(net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ,DreamTrials.airMaterial(i,0,123));
            } else {
                assertTrue(warning,"intermediate platform warns in red before vanishing");
                assertTrue(invisible,"intermediate platform physically disappears");
            }
        }
        assertEquals(180,DreamArena.introTicks("air"));
        assertEquals(240,DreamArena.introTicks("fire"));
        for(String stage:new String[]{"mirror","water","guardian"}) assertEquals(60,DreamArena.introTicks(stage));
    }

    @Test void mirrorRejectsSidewaysGazeAndAllowsSmallForwardJitter() {
        for(float yaw:new float[]{0,10,-10,40,-40,360}) assertTrue(DreamTrials.mirrorFacing(yaw));
        for(float yaw:new float[]{50,-50,90,-90,180}) assertFalse(DreamTrials.mirrorFacing(yaw));
        assertEquals(4,DreamTrials.MIRROR_TURN_TICKS);
        assertEquals(16,DreamTrials.MIRROR_RETREAT_TICKS);
        assertEquals(1.1,DreamTrials.MIRROR_RETREAT_DISTANCE);
        assertEquals(240,DreamTrials.MIRROR_RESET_MIN_TICKS);
        assertEquals(480,DreamTrials.MIRROR_RESET_MAX_TICKS);
        var resetRandom=net.minecraft.util.RandomSource.create(123);
        for(int i=0;i<100;i++) {
            int delay=DreamTrials.mirrorResetDelay(resetRandom);
            assertTrue(delay>=DreamTrials.MIRROR_RESET_MIN_TICKS && delay<=DreamTrials.MIRROR_RESET_MAX_TICKS);
        }
        assertEquals(.5+2.3,DreamTrials.mirrorDisplayX(.5,.5,2.3));
        assertEquals("64.5:0:0:x:0.92:123",DreamTrials.mirrorSurfaceMetadata("x",64.5,.92,123));
        assertEquals("9.5:0:0:y:1.08:456",DreamTrials.mirrorSurfaceMetadata("y",9.5,1.08,456));
        assertTrue(DreamTrials.mirrorParticleCount(0)<DreamTrials.mirrorParticleCount(1));
        assertTrue(DreamTrials.mirrorParticleCount(1)<DreamTrials.mirrorParticleCount(2));
        assertEquals(80,DreamTrials.mirrorCorruptionInterval());
        assertEquals(2,DreamTrials.mirrorCorruptionParticleCount());
        assertEquals(0,DreamTrials.mirrorPhaseStart(0));
        assertEquals(25,DreamTrials.mirrorPhaseStart(1));
        assertEquals(65,DreamTrials.mirrorPhaseStart(2));
        assertTrue(DreamTrials.mirrorSoundInterval(0)>DreamTrials.mirrorSoundInterval(1));
        assertTrue(DreamTrials.mirrorSoundInterval(1)>DreamTrials.mirrorSoundInterval(2));
        assertTrue(DreamTrials.mirrorSoundVolume(0)<DreamTrials.mirrorSoundVolume(1));
        assertTrue(DreamTrials.mirrorSoundVolume(1)<DreamTrials.mirrorSoundVolume(2));
        for(int tick=0;tick<200;tick++) {
            int interval=DreamTrials.mirrorFootstepInterval(123,tick);
            assertTrue(interval>=8 && interval<=160);
        }
    }

    @Test void mirrorHasNoTrialTimeLimit() {
        assertFalse(DreamTrials.hasTimeLimit("mirror"));
        assertFalse(DreamTrials.hasTimeLimit("water"));
        for(String stage:new String[]{"air","fire"}) assertTrue(DreamTrials.hasTimeLimit(stage));
    }

    @Test void waterSwimmingIsEquallyFastInEveryDirection() {
        Input[] keys={new Input(true,false,false,false,false,false,false),new Input(false,true,false,false,false,false,false),
            new Input(false,false,true,false,false,false,false),new Input(false,false,false,true,false,false,false),
            new Input(false,false,false,false,true,false,false),new Input(false,false,false,false,false,true,false)};
        for(float yaw:new float[]{0,37,90,215}) for(Input key:keys) {
            net.minecraft.world.phys.Vec3 v=net.minecraft.world.phys.Vec3.ZERO;
            for(int tick=0;tick<60;tick++) v=DreamTrials.waterSwimVelocity(v,key,yaw,0,net.minecraft.world.phys.Vec3.ZERO,0);
            assertEquals(.3,v.length(),.001,key+" at yaw "+yaw);
        }
        net.minecraft.world.phys.Vec3 diagonal=net.minecraft.world.phys.Vec3.ZERO;
        Input diag=new Input(true,false,true,false,true,false,false);
        for(int tick=0;tick<60;tick++) diagonal=DreamTrials.waterSwimVelocity(diagonal,diag,0,0,net.minecraft.world.phys.Vec3.ZERO,0);
        assertEquals(.3,diagonal.length(),.001);
        net.minecraft.world.phys.Vec3 w=DreamTrials.waterSwimVelocity(net.minecraft.world.phys.Vec3.ZERO,keys[0],0,0,net.minecraft.world.phys.Vec3.ZERO,0);
        assertTrue(w.z>0 && Math.abs(w.x)<1e-9,"yaw 0 swims toward +z");
        net.minecraft.world.phys.Vec3 dive=DreamTrials.waterSwimVelocity(net.minecraft.world.phys.Vec3.ZERO,keys[0],0,90,net.minecraft.world.phys.Vec3.ZERO,0);
        assertTrue(dive.y<-.04,"forward while looking down dives");
        net.minecraft.world.phys.Vec3 rise=net.minecraft.world.phys.Vec3.ZERO;
        for(int tick=0;tick<60;tick++) rise=DreamTrials.waterSwimVelocity(rise,keys[4],0,0,net.minecraft.world.phys.Vec3.ZERO,-DreamTrials.WATER_DESCENT_PULL);
        assertTrue(rise.y>.1,"jumping beats the descent pull");
        assertTrue(DreamTrials.waterVerticalHold(-25)>0);
        assertEquals(0,DreamTrials.waterVerticalHold(DreamArena.WATER_PORTAL_Y),.000001);
        assertTrue(DreamTrials.waterVerticalHold(-10)<0);
    }

    private static int totalWeight(com.google.gson.JsonArray spawners) {
        int total=0;
        for(var entry:spawners) total+=entry.getAsJsonObject().get("weight").getAsInt();
        return total;
    }

    @Test void currentResourcePoliciesEnableSleepAndLowerHollowedRates() throws Exception {
        Path resources=Path.of(System.getProperty("agartha.resources","src/main/resources"));
        // 1.21.1: beds work and, as 26.1's can_sleep "when_dark", let you sleep only at night.
        var dimension=JsonParser.parseString(Files.readString(resources.resolve("data/agartha/dimension_type/agartha.json")))
                .getAsJsonObject();
        assertTrue(dimension.get("bed_works").getAsBoolean());

        var surface=JsonParser.parseString(Files.readString(resources.resolve("data/agartha/neoforge/biome_modifier/hollowed_spawns.json")))
                .getAsJsonObject().getAsJsonArray("spawners");
        var understory=JsonParser.parseString(Files.readString(resources.resolve("data/agartha/neoforge/biome_modifier/hollowed_understory_spawns.json")))
                .getAsJsonObject().getAsJsonArray("spawners");
        // All Hollowed kinds together: the split between them must not change how many there are.
        assertEquals(45,totalWeight(surface));
        assertEquals(12,totalWeight(understory));
    }

    @Test void fireIntroFrontApproachesWhileTheCameraStillFacesIt() {
        assertEquals(-32,DreamTrials.fireIntroFrontZ(0));
        assertEquals(-22,DreamTrials.fireIntroFrontZ(20));
        assertEquals(-12,DreamTrials.fireIntroFrontZ(40));
        assertEquals(-12,DreamTrials.fireIntroFrontZ(60));
        assertEquals(DreamArena.FIRE_SUMMIT_Z,DreamTrials.fireIntroIgnitionNear(159));
        assertEquals(DreamArena.FIRE_SUMMIT_Z,DreamTrials.fireIntroIgnitionFar(159));
        assertEquals(DreamArena.FIRE_SUMMIT_Z,DreamTrials.fireIntroIgnitionFar(240));
        assertEquals(0,DreamTrials.fireIntroIgnitionNear(240));
        assertTrue(DreamTrials.fireIntroLookingAtPath(null,120));
    }

    @Test void airWindImpulseIsLateralAndBounded() {
        boolean pushedLeft=false,pushedRight=false;
        Input forwardOnly=new Input(true,false,false,false,false,false,false);
        Input strafeRight=new Input(false,false,false,true,false,false,false);
        for(int tick=0;tick<1800;tick++) {
            var noStrafe=DreamTrials.airWindImpulse(tick,forwardOnly,0,false);
            assertEquals(Vec3.ZERO,noStrafe,"W alone must not receive lateral wind");
            var impulse=DreamTrials.airWindImpulse(tick,strafeRight,0,false);
            assertTrue(impulse.horizontalDistance()<=.0120001);
            assertEquals(0,impulse.z,1e-10,"at yaw zero, strafe remains on world X");
            pushedLeft|=impulse.x<0;
            pushedRight|=impulse.x>0;
        }
        assertTrue(pushedLeft && pushedRight);
        var turned=DreamTrials.airWindImpulse(80,strafeRight,90,false);
        assertTrue(Math.abs(turned.x)<1e-10);
        assertNotEquals(0,turned.z);
        assertEquals(Vec3.ZERO,DreamTrials.airWindImpulse(80,Input.EMPTY,0,false));
    }

    @Test void calderaHasADeepContainedThroatAndRequiresDescentNearLava() {
        for(int x=-8;x<=8;x++) for(int z=DreamArena.FIRE_CENTER_Z-8;z<=DreamArena.FIRE_CENTER_Z+8;z++) {
            double d=Math.hypot(x,z-DreamArena.FIRE_CENTER_Z);
            if(d<=8) assertEquals(-8,DreamArena.calderaHeight(x,z));
        }
        for(int x=-10;x<=10;x++) for(int z=DreamArena.FIRE_CENTER_Z-10;z<=DreamArena.FIRE_CENTER_Z+10;z++) {
            double d=Math.hypot(x,z-DreamArena.FIRE_CENTER_Z);
            if(d>8 && d<10) assertTrue(DreamArena.calderaHeight(x,z)>DreamArena.FIRE_LAVA_Y+1);
        }
        assertTrue(DreamTrials.insideFireThroat(0,DreamArena.FIRE_CENTER_Z));
        assertFalse(DreamTrials.insideFireThroat(10,DreamArena.FIRE_CENTER_Z));
        assertFalse(DreamTrials.fireDescentGoal(8,-.5),"high above lava is not success");
        assertFalse(DreamTrials.fireDescentGoal(-5.4,-.5));
        assertTrue(DreamTrials.fireDescentGoal(-5.5,-.5));
        assertFalse(DreamTrials.fireDescentGoal(-5.5,.1));
    }

    @Test void waterOuterWallContactIsToleratedButTheAbyssAndEscapeFail() {
        for(double x:new double[]{-119.2,0,119.2})
            for(double z:new double[]{-11.2,0,DreamArena.WATER_END_Z-.8}) assertFalse(DreamTrials.waterOutside(x,-43.4,z));
        assertFalse(DreamTrials.waterOutside(0,0,DreamArena.WATER_PORTAL_Z));
        assertTrue(DreamTrials.waterOutside(120,0,0));
        assertFalse(DreamTrials.waterOutside(0,-43.6,0),"below the water is the sink check, not the walls");
        assertFalse(DreamTrials.waterSunk(DreamArena.WATER_BOTTOM_Y+1));
        assertFalse(DreamTrials.waterSunk(DreamArena.WATER_BOTTOM_Y-2));
        assertTrue(DreamTrials.waterSunk(DreamArena.WATER_BOTTOM_Y-3.5));
        assertTrue(DreamTrials.waterOutside(0,0,DreamArena.WATER_END_Z+.6));
    }

    @Test void waterFailsAtSurfaceOnlyAfterDiving() {
        assertFalse(DreamTrials.waterSurfaceFailure(.5,false));
        assertFalse(DreamTrials.waterSurfaceFailure(-.1,true));
        assertTrue(DreamTrials.waterSurfaceFailure(0,true));
        assertEquals(-43.5,DreamArena.WATER_BOTTOM_Y+.5);
    }

    @Test void waterPassesOnlyThroughTheSubmergedPortalAfterRelease() {
        assertEquals(206,DreamTrials.WATER_RELEASE_Z);
        assertEquals(234,DreamTrials.WATER_GOAL_Z);
        assertFalse(DreamTrials.waterPortalGoal(2,0,DreamArena.WATER_PORTAL_Y,DreamTrials.WATER_GOAL_Z));
        assertFalse(DreamTrials.waterPortalGoal(3,2,DreamArena.WATER_PORTAL_Y,DreamTrials.WATER_GOAL_Z));
        assertFalse(DreamTrials.waterPortalGoal(3,0,DreamArena.WATER_PORTAL_Y+4,DreamTrials.WATER_GOAL_Z));
        assertFalse(DreamTrials.waterPortalGoal(3,0,DreamArena.WATER_PORTAL_Y,DreamTrials.WATER_GOAL_Z+2));
        assertTrue(DreamTrials.waterPortalGoal(3,0,DreamArena.WATER_PORTAL_Y,DreamTrials.WATER_GOAL_Z));
    }

    @Test void strayingWarnsBeforeItFails() {
        assertEquals(0,DreamTrials.waterStrayWarning(0),1e-9);
        assertEquals(0,DreamTrials.waterStrayWarning(DreamTrials.WATER_PATH_WARNING),1e-9);
        assertTrue(DreamTrials.waterStrayWarning(15.5)>0 && DreamTrials.waterStrayWarning(15.5)<1);
        assertEquals(1,DreamTrials.waterStrayWarning(DreamTrials.WATER_PATH_REACH),1e-9);
        // The tube wall sits about 4 blocks out, so the warning only starts once you are past it.
        assertTrue(DreamTrials.WATER_PATH_WARNING>4 && DreamTrials.WATER_PATH_WARNING<DreamTrials.WATER_PATH_REACH);
        int[] a=DreamArena.WATER_CLEARANCE[0][3],b=DreamArena.WATER_CLEARANCE[0][4];
        double[] back=DreamArena.waterNearestPathPoint((a[0]+b[0])/2.0,(a[1]+b[1])/2.0+5,(a[2]+b[2])/2.0);
        assertTrue(DreamArena.waterPathDistance(back[0],back[1],back[2])<1e-6,"the trail points at a path");
    }

    @Test void everyWayOffThePathPassesTheWarningFirst() {
        java.util.List<double[]> starts=new java.util.ArrayList<>();
        for(int[][] route:DreamArena.WATER_CLEARANCE) for(int i=1;i<route.length;i++)
            for(int step=0;step<4;step++) {
                double t=step/4.0;
                int[] a=route[i-1],b=route[i];
                starts.add(new double[]{a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t-.9,a[2]+(b[2]-a[2])*t});
            }
        // Leaving the free start area and the portal chamber too.
        starts.add(new double[]{0,-10,10}); starts.add(new double[]{0,DreamArena.WATER_PORTAL_Y,DreamArena.WATER_PORTAL_Z-4});
        int escapes=0;
        for(double[] start:starts) for(int k=0;k<14;k++) {
            double a=k*Math.PI/7,b=(k%3-1)*.6;
            double dx=Math.cos(a)*Math.cos(b),dy=Math.sin(b),dz=Math.sin(a)*Math.cos(b);
            boolean warned=false;
            for(double d=0;d<70;d+=.2) {
                double x=start[0]+dx*d,y=start[1]+dy*d,z=start[2]+dz*d;
                if(DreamTrials.waterOutside(x,y,z) || DreamTrials.waterSunk(y) || y>=0
                        || DreamTrials.touchingWaterPocket(x,y,z)) break;
                double off=DreamTrials.waterOffPath(x,y,z);
                if(off>DreamTrials.WATER_PATH_REACH) {
                    escapes++;
                    if(!warned) fail("strayed without warning from "+java.util.Arrays.toString(start)+" towards "+dx+","+dy+","+dz);
                    break;
                }
                if(DreamTrials.waterStrayWarning(off)>0) warned=true;
            }
        }
        assertTrue(escapes>0,"some swims away from the paths do stray");
    }

    @Test void waterPathsCannotBeBypassed() {
        // Swimming the lantern paths, the opening dives and around the spawn and portal is allowed.
        for(int[][] route:DreamArena.WATER_CLEARANCE) for(int i=1;i<route.length;i++) {
            int[] a=route[i-1],b=route[i];
            for(int step=0;step<=10;step++) {
                double t=step/10.0;
                double x=a[0]+(b[0]-a[0])*t,y=a[1]+(b[1]-a[1])*t-.9,z=a[2]+(b[2]-a[2])*t;
                assertFalse(DreamTrials.waterStrayed(x,y,z),"on path at "+x+","+y+","+z);
                assertFalse(DreamTrials.waterStrayed(x+3,y,z),"inside the tube at "+x+","+y+","+z);
            }
        }
        for(int y=1;y>=-22;y--) assertFalse(DreamTrials.waterStrayed(0,y,0),"spawn dive at y="+y);
        // The whole width before the paths is free to swim in.
        for(int x=-110;x<=110;x+=10) assertFalse(DreamTrials.waterStrayed(x,-12,10),"start area at x="+x);
        assertFalse(DreamTrials.waterStrayed(0,DreamArena.WATER_PORTAL_Y,DreamArena.WATER_PORTAL_Z-12));
        // The open ocean far from every path ends the attempt, but not within the reach of one.
        assertTrue(DreamTrials.waterStrayed(-110,-20,120));
        assertTrue(DreamTrials.waterStrayed(110,-20,120));
        int strayed=0,near=0,samples=0;
        for(int[][] route:java.util.Arrays.copyOf(DreamArena.WATER_CLEARANCE,DreamArena.WATER_ROUTE_COUNT))
            for(int i=2;i<route.length-1;i++) {
                samples++;
                if(DreamTrials.waterStrayed(route[i][0]+22,route[i][1],route[i][2])
                        || DreamTrials.waterStrayed(route[i][0]-22,route[i][1],route[i][2])) strayed++;
                if(!DreamTrials.waterStrayed(route[i][0]+12,route[i][1],route[i][2])) near++;
            }
        assertTrue(strayed>samples*.8,"22 blocks beside a path is off the path: "+strayed+"/"+samples);
        assertEquals(samples,near,"12 blocks beside a path is still within its reach");
    }

    @Test void pocketContactCountsTheStepCornersYouCanSee() {
        // Contact follows the air blocks you see, including the outermost diagonal steps.
        for(int[] pocket:DreamArena.WATER_POCKETS) {
            int r=pocket[3],corner=-1;
            for(int a=0;a<r;a++) if(DreamArena.waterPocketInterior(a,0,a,r)) corner=a;
            double x=pocket[0]+corner+.5+.3, z=pocket[2]+corner+.5+.3;
            assertTrue(DreamTrials.touchingWaterPocket(x,pocket[1],z),"corner of "+java.util.Arrays.toString(pocket));
        }
        // Contact never starts a full block early.
        assertTrue(DreamTrials.WATER_POCKET_CONTACT_LEAD>0 && DreamTrials.WATER_POCKET_CONTACT_LEAD<.5);
    }

    @Test void waterPocketContactIncludesShellBeforeCollisionAndCenterLaneStaysOpen() {
        for(int[] pocket:DreamArena.WATER_POCKETS) {
            assertTrue(DreamTrials.touchingWaterPocket(pocket[0],pocket[1],pocket[2]));
            int r=pocket[3];
            if(!DreamTrials.touchingWaterPocket(pocket[0]+r-1.6,pocket[1],pocket[2])) fail("pocket shell missing east of "+java.util.Arrays.toString(pocket));
            assertTrue(DreamTrials.touchingWaterPocket(pocket[0],pocket[1]+r-1.6,pocket[2]));
            // Contact starts where the visible air begins: beside it, at the top voxel, or head below.
            assertTrue(DreamTrials.touchingWaterPocket(pocket[0]+r-.3,pocket[1],pocket[2]),"side contact");
            boolean alone=true;
            for(int[] other:DreamArena.WATER_POCKETS) if(other!=pocket
                    && Math.hypot(Math.hypot(other[0]-pocket[0]-r,other[1]-pocket[1]),other[2]-pocket[2])<other[3]+2.5) alone=false;
            if(alone) assertFalse(DreamTrials.touchingWaterPocket(pocket[0]+r+.2,pocket[1],pocket[2]),"no contact a block early");
            assertTrue(DreamTrials.touchingWaterPocket(pocket[0],pocket[1]+r-.1,pocket[2]),"entering the top");
            assertTrue(DreamTrials.touchingWaterPocket(pocket[0],pocket[1]-r-.7,pocket[2]),"head touching below");
        }
        int[][][] routes=DreamArena.waterRoutes(12345);
        int bounded=0,samples=0;
        for(int[][] route:routes) for(int i=1;i<route.length;i++) {
            int[] a=route[i-1],b=route[i];
            for(int step=0;step<=8;step++) {
                double t=step/8.0;
                double x=a[0]+(b[0]-a[0])*t,y=a[1]+(b[1]-a[1])*t,z=a[2]+(b[2]-a[2])*t;
                if(DreamTrials.touchingWaterPocket(x,y,z)) fail("a route is blocked at "+x+","+y+","+z);
                // Look outward in 8 directions around the route: a pocket wall, the surface or the floor closes each.
                double dx=b[0]-a[0],dy=b[1]-a[1],dz=b[2]-a[2],h=Math.hypot(dx,dz),len=Math.sqrt(dx*dx+dy*dy+dz*dz);
                double nx=-dz/h,nz=dx/h,bx=dy*nz/len,by=(dz*nx-dx*nz)/len,bz=-dy*nx/len,bl=Math.sqrt(bx*bx+by*by+bz*bz);
                for(int k=0;k<8;k++) {
                    double c=Math.cos(k*Math.PI/4),sn=Math.sin(k*Math.PI/4);
                    boolean closed=false;
                    for(double r=4;r<=16 && !closed;r+=1) {
                        double px=x+r*(c*nx+sn*bx/bl),py=y+r*sn*by/bl,pz=z+r*(c*nz+sn*bz/bl);
                        closed=py>=0 || py<=DreamArena.WATER_BOTTOM_Y+1 || DreamTrials.touchingWaterPocket(px,py,pz);
                    }
                    samples++;
                    if(closed) bounded++;
                }
            }
        }
        assertTrue(bounded>samples*.75,"paths should be encased by pockets: "+bounded+"/"+samples);
    }

    @Test void waterRoutesHaveDistinctStartsAroundMidDepthAndEveryDiveIsClear() {
        int[][][] routes=DreamArena.waterRoutes(12345);
        var starts=new java.util.HashSet<java.util.List<Integer>>();
        for(int i=0;i<routes.length;i++) {
            int[] s=routes[i][0];
            assertArrayEquals(DreamArena.WATER_ROUTE_STARTS[i],s);
            assertTrue(starts.add(java.util.List.of(s[0],s[1],s[2])),"two routes share a start");
            assertTrue(s[1]<=-10 && s[1]>=-22,"around half depth");
            assertTrue(s[2]>8,"ahead of the spawn");
            for(int[] other:DreamArena.WATER_ROUTE_STARTS) if(other!=DreamArena.WATER_ROUTE_STARTS[i])
                assertTrue(Math.hypot(s[0]-other[0],s[2]-other[2])>=12,"starts are clearly apart");
            for(int step=0;step<=40;step++) {
                double t=step/40.0;
                assertFalse(DreamTrials.touchingWaterPocket(s[0]*t,-1+(s[1]+1)*t,s[2]*t),"dive to route "+i+" blocked at t="+t);
            }
        }
    }

    @Test void waterRoutesCrossEachOtherOnlyOnceOrTwiceAndAtDifferentDepths() {
        var depths=new java.util.ArrayList<Double>();
        int[] crossings=DreamArena.waterRouteCrossings(DreamArena.waterRoutes(12345),depths);
        for(int count:crossings) assertTrue(count<=DreamArena.WATER_ROUTE_MAX_CROSSINGS,"crossings "+java.util.Arrays.toString(crossings));
        for(double depth:depths) assertTrue(depth>=DreamArena.WATER_ROUTE_CROSSING_DEPTH,"crossing too shallow: "+depth);
    }

    @Test void waterHasFourWindingVisiblePathsAndMostReachThePortal() {
        int[][][] routes=DreamArena.waterRoutes(12345);
        assertEquals(4,routes.length);
        int portalRoutes=0;
        for(int[][] route:routes) {
            assertTrue(route.length>=10);
            boolean horizontalTurn=false,verticalTurn=false;
            for(int i=1;i<route.length;i++) {
                assertTrue(route[i][2]>route[i-1][2]);
                horizontalTurn|=route[i][0]!=route[i-1][0];
                verticalTurn|=route[i][1]!=route[i-1][1];
                assertTrue(DreamArena.waterRouteSegmentClear(route[i-1][0],route[i-1][1],route[i-1][2],route[i]));
            }
            assertTrue(horizontalTurn && verticalTurn);
            if(route[route.length-1][2]==DreamArena.WATER_PORTAL_Z) {
                portalRoutes++;
                assertEquals(0,route[route.length-1][0]);
                assertEquals(DreamArena.WATER_PORTAL_Y,route[route.length-1][1]);
            }
        }
        assertEquals(3,portalRoutes);
        assertFalse(java.util.Arrays.deepEquals(routes,DreamArena.waterRoutes(54321)));
        for(long seed=0;seed<64;seed++) {
            int[][][] generated=DreamArena.waterRoutes(seed);
            assertEquals(4,generated.length);
            assertEquals(DreamArena.WATER_PORTAL_Z,generated[0][generated[0].length-1][2]);
            assertEquals(DreamArena.WATER_PORTAL_Z,generated[1][generated[1].length-1][2]);
            assertEquals(DreamArena.WATER_PORTAL_Z,generated[2][generated[2].length-1][2]);
            assertTrue(generated[3][generated[3].length-1][2]<DreamArena.WATER_PORTAL_Z);
        }
    }

    @Test void waterCurrentRunsOnTwoAxesAtDifferentSpeedsAndStaysCounterable() {
        double[] min=new double[3],max=new double[3];
        java.util.Set<Integer> pairs=new java.util.HashSet<>();
        for(int seed=0;seed<4;seed++) for(int step=0;step<400;step++) {
            net.minecraft.world.phys.Vec3 t=DreamTrials.waterCurrentTarget(step,seed);
            double[] c={t.x,t.y,t.z};
            int active=0,mask=0;
            for(int axis=0;axis<3;axis++) if(c[axis]!=0) { active++; mask|=1<<axis; }
            assertEquals(2,active,"two axes at once");
            pairs.add(mask);
            double fast=0,slow=Double.MAX_VALUE;
            for(int axis=0;axis<3;axis++) if(c[axis]!=0) {
                fast=Math.max(fast,Math.abs(c[axis])); slow=Math.min(slow,Math.abs(c[axis]));
                assertTrue(Math.abs(c[axis])<=DreamTrials.WATER_CURRENT_AXIS[axis]*DreamTrials.WATER_CURRENT_MAX+1e-9);
            }
            assertTrue(fast>=slow*1.4,"different speeds: "+fast+" vs "+slow);
        }
        assertEquals(3,pairs.size(),"every pair of axes takes its turn");
        for(int tick=0;tick<3600;tick++) {
            net.minecraft.world.phys.Vec3 c=DreamTrials.waterCurrent(tick);
            double[] v={c.x,c.y,c.z};
            for(int axis=0;axis<3;axis++) { min[axis]=Math.min(min[axis],v[axis]); max[axis]=Math.max(max[axis],v[axis]); }
        }
        // Every axis flows both ways over time.
        for(int axis=0;axis<3;axis++) assertTrue(min[axis]<0 && max[axis]>0,"axis "+axis+" reverses");
        assertNotEquals(DreamTrials.waterCurrent(37,1),DreamTrials.waterCurrent(37,2));
        // It grows toward the portal: unchanged at the start, slightly faster than swimming sideways at the release.
        assertEquals(1,DreamTrials.waterCurrentScale(0),1e-9);
        assertEquals(1,DreamTrials.waterCurrentScale(-10),1e-9);
        assertTrue(DreamTrials.waterCurrentScale(100)<DreamTrials.waterCurrentScale(180));
        double reach=DreamTrials.WATER_CURRENT_MAX*DreamTrials.waterCurrentScale(DreamTrials.WATER_RELEASE_Z)
                /(1-DreamTrials.WATER_SWIM_DRAG);
        double swim=DreamTrials.WATER_SWIM_ACCEL/(1-DreamTrials.WATER_SWIM_DRAG);
        assertTrue(reach>swim && reach<swim*1.25,"end drift "+reach+" vs swim "+swim);
        // Along the course and up or down, the strongest drift stays well below swimming speed.
        assertTrue(reach*DreamTrials.WATER_CURRENT_AXIS[2]<swim*.75,"forward/back stays swimmable");
        assertTrue(reach*DreamTrials.WATER_CURRENT_AXIS[1]<swim*.5,"up/down stays swimmable");
    }

    @Test void briefDownwardGlancesRecoverButSustainedGazeReachesFailureThreshold() {
        int exposure=0;
        for(int tick=0;tick<20;tick++) exposure=DreamTrials.nextExposure(exposure,60);
        assertTrue(exposure<DreamTrials.WATER_EXPOSURE_LIMIT);
        for(int tick=0;tick<10;tick++) exposure=DreamTrials.nextExposure(exposure,0);
        assertEquals(0,exposure);
        for(int tick=0;tick<150;tick++) exposure=DreamTrials.nextExposure(exposure,60);
        assertEquals(DreamTrials.WATER_EXPOSURE_LIMIT,exposure);
        assertEquals(0,DreamTrials.nextExposure(0,DreamTrials.WATER_DOWN_PITCH));
    }

    @Test void stageBoundsStayInsideTheirOwnCellAndContainLongCourses() {
        assertEquals(248,DreamArena.BOUNDS);
        for(String stage:new String[]{"air","mirror","fire","water","guardian"}) {
            int[] b=DreamArena.bounds(stage);
            assertEquals(6,b.length);
            assertTrue(b[0]>-128 && b[3]<128);
            assertTrue(b[2]>=-DreamArena.BOUNDS);
            assertTrue(b[5]<= (stage.equals("water") ? DreamArena.WATER_END_Z : DreamArena.BOUNDS));
            assertTrue(b[0]<=b[3] && b[1]<=b[4] && b[2]<=b[5]);
            int prior=b[0];b[0]=10000;
            assertEquals(prior,DreamArena.bounds(stage)[0],"bounds arrays must not mutate shared state");
        }
        assertEquals(232,DreamArena.bounds("fire")[5]);
        assertEquals(230,DreamArena.bounds("mirror")[5]);
        assertEquals(DreamArena.WATER_BOTTOM_Y-1,DreamArena.bounds("water")[1]);
        assertEquals(DreamArena.WATER_END_Z,DreamArena.bounds("water")[5]);
        assertThrows(IllegalArgumentException.class,()->DreamArena.bounds("unknown"));
    }

    @Test void airPlatformsWarnAfterContactAndNeverReappearOnTheirOwn() {
        for(int platform=1;platform<9;platform++) {
            if(DreamTrials.airSafe(platform,123)) continue;
            assertEquals(0,DreamTrials.airPlatformPhase(platform,0,123));
            int lifetime=DreamTrials.airPlatformLifetime(platform,123);
            assertTrue(lifetime>=26 && lifetime<=34);
            assertEquals(0,DreamTrials.airPlatformPhase(platform,lifetime-DreamTrials.airWarningTicks()-1,123));
            int warning=0;
            for(int contact=lifetime-DreamTrials.airWarningTicks();contact<lifetime;contact++) {
                int phase=DreamTrials.airPlatformPhase(platform,contact,123);
                if(phase==1) warning++;
            }
            assertEquals(DreamTrials.airWarningTicks(),warning);
            for(int contact=100;contact<1000;contact++)
                assertEquals(2,DreamTrials.airPlatformPhase(platform,contact,123));
        }
        assertEquals(0,DreamTrials.windStrength(0));
        assertEquals(.5F,DreamTrials.windStrength(900));
        assertEquals(1,DreamTrials.windStrength(1800));
        assertEquals(1,DreamTrials.windStrength(3600));
    }

    @Test void airVisualPhasingKeepsCollisionUntilContactCollapseAndRestSpacingVaries() {
        var gaps=new java.util.HashSet<Integer>();
        int previous=0;
        for(int i=1;i<DreamArena.AIR.length;i++) if(DreamTrials.airSafe(i,123)) {
            gaps.add(i-previous);previous=i;
        }
        assertTrue(gaps.size()>1);
        boolean hidden=false,visible=false;
        for(int tick=0;tick<300;tick++) {
            int phase=DreamTrials.airVisualPhase(1,0,123,tick);
            var block=DreamTrials.airMaterialForPhase(1,phase,123);
            assertFalse(block.defaultBlockState().getCollisionShape(
                    net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO).isEmpty());
            hidden|=block==net.minecraft.world.level.block.Blocks.BARRIER;
            visible|=block==net.minecraft.world.level.block.Blocks.LIGHT_BLUE_STAINED_GLASS;
        }
        assertTrue(hidden && visible);
        assertEquals(2,DreamTrials.airVisualPhase(1,200,123,300));
        for(int i=1;i<DreamArena.AIR.length;i++) {
            if(DreamTrials.airSafe(i,123)) continue;
            int shown=0;
            for(int tick=0;tick<1200;tick++) if(DreamTrials.airVisualPhase(i,0,123,tick)==0) shown++;
            assertTrue(shown>0 && shown<1200/3,"platform "+i+" is glimpsed only briefly: "+shown);
        }
        for(int seed:new int[]{0,1,2,123,999}) {
            int last=0;
            for(int i=1;i<DreamArena.AIR.length-1;i++) if(DreamTrials.airSafe(i,seed)) {
                assertTrue(i-last>=4,"rests are at least 4 platforms apart");last=i;
            }
        }
    }

    @Test void mirrorRoomsRequireThreeOrderedCrossingsWithNormalChoiceAndAbsentShadow() {
        assertEquals("",DreamTrials.mirrorCrossing(0,0,22.8,1,false));
        assertEquals("advance",DreamTrials.mirrorCrossing(0,0,23.2,1,false));
        assertNotEquals("advance",DreamTrials.mirrorCrossing(0,0,63.2,1,false));
        for(int normal:new int[]{-1,1}) {
            assertEquals("advance",DreamTrials.mirrorCrossing(1,normal*2.3,63.2,normal,false));
            assertNotEquals("advance",DreamTrials.mirrorCrossing(1,-normal*2.3,63.2,normal,false));
            assertNotEquals("advance",DreamTrials.mirrorCrossing(1,0,63.2,normal,false));
        }
        for(int normal:new int[]{-1,1}) {
            int hollow=DreamTrials.mirrorSide(normal,dev.agartha.vril.VrilPath.HOLLOW);
            assertEquals(-normal,hollow);
            assertEquals(normal,DreamTrials.mirrorSide(normal,dev.agartha.vril.VrilPath.KEEPER));
            assertEquals(normal,DreamTrials.mirrorSide(normal,dev.agartha.vril.VrilPath.NONE));
            assertEquals("advance",DreamTrials.mirrorCrossing(1,-normal*2.3,63.2,hollow,false));
            assertNotEquals("advance",DreamTrials.mirrorCrossing(1,normal*2.3,63.2,hollow,false));
        }
        assertEquals("",DreamTrials.mirrorCrossing(2,0,110,1,true));
        assertNotEquals("success",DreamTrials.mirrorCrossing(2,0,111.2,1,false));
        assertEquals("success",DreamTrials.mirrorCrossing(2,0,111.2,1,true));
        assertNotEquals("success",DreamTrials.mirrorCrossing(2,4,111.2,1,true));
        dev.agartha.vril.VrilPath hollowPath=dev.agartha.vril.VrilPath.HOLLOW, keeper=dev.agartha.vril.VrilPath.KEEPER;
        assertTrue(DreamTrials.mirrorCrossingOpen(true,keeper));
        assertFalse(DreamTrials.mirrorCrossingOpen(false,keeper));
        assertTrue(DreamTrials.mirrorCrossingOpen(false,hollowPath));
        assertFalse(DreamTrials.mirrorCrossingOpen(true,hollowPath));
        assertEquals("success",DreamTrials.mirrorCrossing(2,0,111.2,1,DreamTrials.mirrorCrossingOpen(false,hollowPath)));
        assertNotEquals("success",DreamTrials.mirrorCrossing(2,0,111.2,1,DreamTrials.mirrorCrossingOpen(true,hollowPath)));
        assertFalse(DreamTrials.mirrorShadowAbsent(139,0));
        assertTrue(DreamTrials.mirrorShadowAbsent(140,0));
        assertFalse(DreamTrials.mirrorShadowAbsent(200,0));
    }

    @Test void mirrorMetadataKeepsSharedPrefixesAndDualBodiesStayWithinPanes() {
        assertEquals("agartha_reflection:",DreamTrials.MIRROR_REFLECTION_PREFIX);
        assertEquals("agartha_shadow:",DreamTrials.MIRROR_SHADOW_PREFIX);
        assertEquals("64.5:-2.3:1",DreamTrials.mirrorMetadata(64.5,-2.3,true));
        assertEquals("112.5:0.0:0",DreamTrials.mirrorMetadata(112.5,0,false));
        assertEquals(2.8,DreamTrials.mirrorDisplayX(.5,.5,2.3),.000001);
        for(double offset:new double[]{-2.3,2.3}) for(double player:new double[]{-6,-2.3,0,2.3,6})
            assertTrue(Math.abs(DreamTrials.mirrorDisplayX(.5,player+.5,offset)-(.5+offset))<=.800001);
        assertEquals(4,DreamTrials.mirrorDisplayX(.5,4,0));
    }

    @Test void fireWallWaitsBrieflyThenChasesNearlyAtWalkingSpeed() {
        // Grace: the wall holds 10 blocks behind the start.
        assertEquals(-10,DreamTrials.fireFront(0),1e-9);
        assertEquals(-10,DreamTrials.fireFront(DreamTrials.FIRE_FRONT_GRACE),1e-9);
        // Continuous and always speeding up to its final pace (3.2 blocks/s), never past a walk (4.3).
        double last=DreamTrials.fireFront(DreamTrials.FIRE_FRONT_GRACE),lastSpeed=0;
        for(int t=DreamTrials.FIRE_FRONT_GRACE+1;t<1500;t++) {
            double now=DreamTrials.fireFront(t),speed=now-last;
            assertTrue(speed>=lastSpeed-1e-9 && speed<=DreamTrials.FIRE_FRONT_MAX_SPEED+1e-9,"t="+t);
            last=now; lastSpeed=speed;
        }
        assertTrue(DreamTrials.FIRE_FRONT_MAX_SPEED*20<4.3);
        // A walker who loses a few seconds to pits and the climb is in danger by the summit.
        int summitTicks=0;
        while(DreamTrials.fireFront(summitTicks)<DreamArena.FIRE_SUMMIT_Z) summitTicks++;
        assertTrue(summitTicks<70*20,"the wall reaches the summit within about a minute: "+summitTicks);
        assertTrue(summitTicks>DreamArena.FIRE_SUMMIT_Z/4.3*20+400,"a walker who loses time in pits still makes it");
    }

    @Test void fireCourseTapersToThreeBlocksAndParticlesThinWithTimeAndLostMovement() {
        assertEquals(175,DreamArena.FIRE_SUMMIT_Z);
        assertEquals(184,DreamArena.FIRE_CENTER_Z);
        for(int z=0;z<=DreamArena.FIRE_SUMMIT_Z;z++) {
            int center=DreamArena.fireCenterX(z);
            int half=DreamArena.firePathHalfWidth(z);
            assertTrue(DreamTrials.onFireRoute(center-half-.3,z));
            assertTrue(DreamTrials.onFireRoute(center+half+.3,z));
            assertFalse(DreamTrials.onFireRoute(center-half-.4,z));
            assertFalse(DreamTrials.onFireRoute(center+half+.4,z));
        }
        assertEquals(6,DreamArena.firePathHalfWidth(0));
        assertEquals(1,DreamArena.firePathHalfWidth(40));
        assertTrue(DreamTrials.fireParticleCount(0,0)>DreamTrials.fireParticleCount(1800,.14));
        assertTrue(DreamTrials.fireParticleCount(900,.14)>DreamTrials.fireParticleCount(900,0));
        assertTrue(DreamTrials.fireParticleCount(10000,0)>=3);
    }

    @Test void volcanoStrayingHasItsOwnMessageZone() {
        // The path turns to obsidian exactly where the climb begins, which is all on the volcano.
        assertFalse(DreamArena.fireOnVolcanoSlope(DreamArena.FIRE_SUMMIT_Z-40));
        assertTrue(DreamArena.fireOnVolcanoSlope(DreamArena.FIRE_SUMMIT_Z-39));
        assertEquals(0,DreamArena.fireHeight(DreamArena.FIRE_SUMMIT_Z-40));
        for(int z=DreamArena.FIRE_SUMMIT_Z-39;z<=DreamArena.FIRE_SUMMIT_Z;z++)
            assertTrue(DreamTrials.onVolcano(DreamArena.fireCenterX(z),z));
        assertTrue(DreamTrials.onVolcano(4,DreamArena.FIRE_SUMMIT_Z));
        assertTrue(DreamTrials.onVolcano(-3,150));
        assertFalse(DreamTrials.onVolcano(3,60),"the meadow keeps its ocean and forest messages");
    }

    @Test void forestHillsRiseFromTheRouteAndVaryIrregularly() {
        var heights=new java.util.HashSet<Integer>();
        for(int z=-20;z<=130;z+=3) {
            assertEquals(0,DreamArena.forestHeight(3,z),"the route's edge stays level");
            for(int x=20;x<=90;x+=7) {
                int h=DreamArena.forestHeight(x,z);
                assertTrue(h>=0 && h<=24,"hill height "+h);
                heights.add(h);
            }
        }
        assertTrue(heights.size()>=8,"hills should vary: "+heights);
        assertTrue(DreamArena.forestHeight(8,8)>0,"the validated tree at (8,8) stands on a hill");
    }

    @Test void lavaPitsAreShallowRecoverableObstaclesNotFailureVolumes() {
        assertTrue(DreamArena.FIRE_PITS.length>=4);
        for(int[] pit:DreamArena.FIRE_PITS) {
            assertEquals(3,pit[2],"each lava pool spans three path blocks");
            assertFalse(DreamArena.firePitCell(DreamArena.fireCenterX(pit[1]-1)+pit[0],pit[1]-1));
            assertFalse(DreamArena.firePitCell(DreamArena.fireCenterX(pit[1]+3)+pit[0],pit[1]+3));
            for(int z=pit[1];z<pit[1]+pit[2];z++) {
                int center=DreamArena.fireCenterX(z), floor=DreamArena.fireHeight(z);
                assertTrue(DreamArena.firePitCell(center+pit[0],z));
                assertTrue(DreamArena.firePitCell(center,z),"pools are two lanes wide");
                assertFalse(DreamArena.firePitCell(center-pit[0],z),"the opposite lane stays dry");
                assertTrue(DreamTrials.onFireRoute(center+pit[0],z));
                assertTrue(DreamTrials.onFireRoute(center-pit[0],z));
                assertFalse(DreamTrials.belowFirePass(floor,z),"standing in shallow lava cannot fail the trial");
                assertFalse(DreamTrials.belowFirePass(floor+.5,z),"half-step exit cannot fail the trial");
            }
        }
    }

    @Test void attackFailureIsLatchedAndCleanupIsRepeatable() {
        DreamTrials trial=new DreamTrials("mirror",BlockPos.ZERO);
        trial.attacked();
        String failure=trial.tick(null,0); // A terminal result never accesses a player again.
        assertFalse(failure.isEmpty());
        assertNotEquals("success",failure);
        trial.cleanup(null);
        trial.attacked();
        assertEquals(failure,trial.tick(null,1));
        trial.close();
        assertTrue(DreamTrials.attackFails("mirror"));
        assertFalse(DreamTrials.attackFails("water"));
    }

    @Test void astralResourcesDecodeWithCurrentMinecraftCodecs() throws Exception {
        Path data=Path.of(System.getProperty("agartha.resources","src/main/resources")).resolve("data/agartha");
        var ops=RegistryOps.create(JsonOps.INSTANCE,VanillaRegistries.createLookup());
        var typeJson=JsonParser.parseString(Files.readString(data.resolve("dimension_type/agartha_astral_real.json")));
        var type=DimensionType.DIRECT_CODEC.parse(ops,typeJson).getOrThrow();
        assertTrue(type.hasFixedTime());
        // 1.21.1 format (tools/port_to_1_21_1.py): the astral sky is the dimension's effects.
        assertEquals(dev.agartha.client.sky.AstralSkyRenderer.ID,type.effectsLocation());
        assertFalse(type.bedWorks());
        var dimension=JsonParser.parseString(Files.readString(data.resolve("dimension/agartha_astral_real.json"))).getAsJsonObject();
        assertEquals("agartha:agartha_astral_real",dimension.get("type").getAsString());
        var generator=dimension.getAsJsonObject("generator");
        assertEquals("minecraft:flat",generator.get("type").getAsString());
        var flat=FlatLevelGeneratorSettings.CODEC.parse(ops,generator.get("settings")).getOrThrow();
        assertTrue(flat.getLayers().isEmpty());
        assertTrue(flat.structureOverrides().orElseThrow().size()==0);
    }

    @Test void trialFailuresDoNotNameTheirRule() {
        for(String stage:new String[]{"air","mirror","fire","water"}) {
            String text=DreamTrials.failureText(stage);
            assertFalse(text.isBlank());
            for(String hint:new String[]{"shadow","reflection","looked","retreat","path","portal","jump","forest","platform","skipped"})
                assertFalse(text.toLowerCase(java.util.Locale.ROOT).contains(hint),stage+": "+text);
        }
    }
}
