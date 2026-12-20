package dev.agartha.client;

import dev.agartha.network.CrossingStartedPayload;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrossingAnimationTest {
    @Test
    void mawFadeOutAndInAreOpposite() {
        assertEquals(0.0F, CrossingAnimation.mawFadeStrength(
                CrossingStartedPayload.PHASE_MAW_FADE_OUT, 0.0F), 0.0001F);
        assertEquals(1.0F, CrossingAnimation.mawFadeStrength(
                CrossingStartedPayload.PHASE_MAW_FADE_OUT, 1.0F), 0.0001F);
        assertEquals(1.0F, CrossingAnimation.mawFadeStrength(
                CrossingStartedPayload.PHASE_MAW_FADE_IN, 0.0F), 0.0001F);
        assertEquals(0.0F, CrossingAnimation.mawFadeStrength(
                CrossingStartedPayload.PHASE_MAW_FADE_IN, 1.0F), 0.0001F);
    }
}
