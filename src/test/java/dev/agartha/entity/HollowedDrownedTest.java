package dev.agartha.entity;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HollowedDrownedTest {
    /** The Hollowed's speed, the swimming half of it, and what is left of a push after a tick's drag. */
    private static double push(double pace) { return 0.24 * pace * 0.5 * HollowedDrowned.SWIM_PUSH * 0.24 * pace * 0.9; }

    @Test void itsPushIsNeverRoundedAway() {
        assertTrue(push(0.8) > 0.003, "strolling");
        double attack = push(1) / 0.1;
        assertTrue(attack > 0.05 && attack < 0.1, "swims after a target at " + attack * 20 + " blocks a second");
    }
}
