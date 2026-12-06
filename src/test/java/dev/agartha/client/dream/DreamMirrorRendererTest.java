package dev.agartha.client.dream;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class DreamMirrorRendererTest {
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
}
