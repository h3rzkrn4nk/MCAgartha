package dev.agartha.client.dream;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DreamMirrorRendererTest {
    @Test void shadowsStayVisibleUnderShaderPacks() {
        assertEquals(0xF000F0, DreamMirrorRenderer.figureLight(true, true, false, 0));
        assertEquals(0, DreamMirrorRenderer.figureLight(true, false, false, 0));
        assertEquals(0x20, DreamMirrorRenderer.figureLight(false, true, false, 0x20));
        // Before the first mirror the pack's light is dimmed, so the reflection is lit fully.
        assertEquals(0xF000F0, DreamMirrorRenderer.figureLight(false, true, true, 0x20));
        assertEquals(0x20, DreamMirrorRenderer.figureLight(false, false, true, 0x20));
        assertTrue((DreamMirrorRenderer.SHADER_SHADOW_TINT >>> 24) > (DreamMirrorRenderer.SHADOW_TINT >>> 24) * 2);
        assertTrue((DreamMirrorRenderer.SHADER_LAST_SHADOW_TINT >>> 24) > (DreamMirrorRenderer.LAST_SHADOW_TINT >>> 24));
        assertTrue((DreamMirrorRenderer.SHADER_LAST_SHADOW_TINT & 0xFF) > (DreamMirrorRenderer.LAST_SHADOW_TINT & 0xFF));
    }

    @Test void mainReflectionsMaintainEqualDistanceBehindEachMirrorPlane() {
        for(double plane:new double[]{24.5,64.5,112.5}) {
            for(double position:new double[]{.5,1,3,20,60,110}) {
                double reflected=DreamMirrorRenderer.reflectedCoordinate(plane,position);
                assertEquals(plane-position,reflected-plane,.000001);
                assertEquals(position,DreamMirrorRenderer.reflectedCoordinate(plane,reflected),.000001);
                assertEquals(reflected-1,DreamMirrorRenderer.reflectedCoordinate(plane,position+1),.000001);
            }
        }
    }

    @Test void wallAndCeilingCopiesStayAttachedToTheirVisibleSurface() {
        assertEquals(-2.99,DreamMirrorRenderer.attachedSurfaceCoordinate("x",-3,.5),.000001);
        assertEquals(3.99,DreamMirrorRenderer.attachedSurfaceCoordinate("x",4,.5),.000001);
        assertEquals(4.99,DreamMirrorRenderer.attachedSurfaceCoordinate("y",5,0),.000001);
    }

    @Test void mirrorFrameHidesReflectionsOutsideClearPaneAreas() {
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(24.5,.5,81,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(24.5,.5,82,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(24.5,-3.1,82,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(24.5,.5,80.8,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(24.5,.5,83.9,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(64.5,-2.3,82,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(64.5,1.5,82,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(64.5,.5,82,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(112.5,-.5,82,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(112.5,-1.7,82,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(112.5,-.5,81.5,.5,80));
        assertTrue(DreamMirrorRenderer.reflectionInsideFrame(112.5,-.5,81.0,.5,80));
        assertFalse(DreamMirrorRenderer.reflectionInsideFrame(112.5,-.5,80.6,.5,80));
    }

    @Test void secondMirrorShadowAlwaysStandsInsideTheCorruptedWindow() {
        for(int corrupted:new int[]{-1,1}) {
            double pane=dev.agartha.boss.DreamTrials.mirrorSplitPaneCenter(corrupted);
            for(double player=-6;player<=6;player+=.25) {
                double x=DreamMirrorRenderer.splitShadowX(.5,pane,player+.5);
                assertTrue(DreamMirrorRenderer.reflectionInsideFrame(64.5,x,81,.5,80),
                        "shadow hidden for corrupted side "+corrupted+" with the player at "+player);
                assertEquals(corrupted,(int)Math.signum(x-.5),"shadow stays in the corrupted half");
            }
        }
    }

    @Test void aboutFortyPercentOfRoomFiguresAreCorrupted() {
        int corrupted=0,total=0;
        for(int marker=0;marker<200;marker++) for(int figure=0;figure<DreamMirrorRenderer.ROOM_FIGURES;figure++) {
            int seed=figure==0 ? 1234+marker*137+1 : DreamMirrorRenderer.figureSeed(1234+marker*137+1,figure);
            if(DreamMirrorRenderer.roomFigureCorrupted(seed)) corrupted++;
            total++;
        }
        assertTrue(Math.abs(corrupted/(double)total-.4)<.06,"corrupted share "+corrupted/(double)total);
        assertTrue(dev.agartha.boss.DreamTrials.roomReflectionScale(265)>3.1);
        assertTrue(dev.agartha.boss.DreamTrials.roomReflectionScale(265)<=dev.agartha.boss.DreamTrials.ROOM_REFLECTION_MAX_SCALE);
        assertEquals(.55,dev.agartha.boss.DreamTrials.roomReflectionScale(0),1e-9);
    }

    @Test void onlySomeRoomFiguresMimicThePlayer() {
        int mimic=0,total=0;
        for(int marker=0;marker<300;marker++) for(int figure=0;figure<DreamMirrorRenderer.ROOM_FIGURES;figure++) {
            int seed=figure==0 ? 99+marker*137+1 : DreamMirrorRenderer.figureSeed(99+marker*137+1,figure);
            if(DreamMirrorRenderer.roomFigureMimics(seed)) mimic++;
            total++;
        }
        assertTrue(mimic/(double)total>.3 && mimic/(double)total<.5,"mimic share "+mimic/(double)total);
    }

    @Test void roomFiguresDriftSlowlyWithinBounds() {
        double moved=0;
        for(int t=0;t<2000;t+=5) {
            double[] d=DreamMirrorRenderer.roomDrift(77,t), next=DreamMirrorRenderer.roomDrift(77,t+1);
            assertTrue(Math.abs(d[0])<=.95 && Math.abs(d[1])<=2.8);
            assertTrue(Math.hypot(next[0]-d[0],next[1]-d[1])<.05,"slow per tick");
            moved=Math.max(moved,Math.abs(d[1]));
        }
        assertTrue(moved>1,"figures actually travel");
        assertNotEquals(DreamMirrorRenderer.roomDrift(77,100)[1],DreamMirrorRenderer.roomDrift(78,100)[1]);
    }

    @Test void roomFigureClustersUseDistinctStableSeeds() {
        assertEquals(DreamMirrorRenderer.figureSeed(41,1),DreamMirrorRenderer.figureSeed(41,1));
        assertNotEquals(DreamMirrorRenderer.figureSeed(41,1),DreamMirrorRenderer.figureSeed(41,2));
        assertNotEquals(DreamMirrorRenderer.figureSeed(41,1),DreamMirrorRenderer.figureSeed(42,1));
        assertTrue(DreamMirrorRenderer.ROOM_FIGURES>=3);
        assertTrue((DreamMirrorRenderer.SHADOW_TINT>>>24)<0x30,"the shadow stays faint");
    }
}
