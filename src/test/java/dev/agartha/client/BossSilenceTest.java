package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BossSilenceTest {
    private final BossSilence silence = new BossSilence();

    @Test void theAreaMusicWaitsAfterAFight() {
        assertFalse(silence.tick(true, true), "the theme plays");
        for (int i = 0; i < BossSilence.TICKS; i++) assertTrue(silence.tick(true, false), "quiet at " + i);
        for (int i = 0; i < 100; i++) assertFalse(silence.tick(true, false), "then the area's music may start");
    }

    @Test void withoutAFightNothingIsSilenced() {
        for (int i = 0; i < 100; i++) assertFalse(silence.tick(true, false));
    }

    @Test void aNewFightEndsTheQuietAndStartsItAnew() {
        silence.tick(true, true);
        for (int i = 0; i < 500; i++) silence.tick(true, false);
        assertFalse(silence.tick(true, true));
        for (int i = 0; i < BossSilence.TICKS; i++) assertTrue(silence.tick(true, false));
        assertFalse(silence.tick(true, false));
    }

    @Test void turningBossMusicOffOrLeavingBringsTheMusicBackAtOnce() {
        silence.tick(true, true);
        assertFalse(silence.tick(false, false), "mid-fight");
        assertFalse(silence.tick(true, false));
        silence.tick(true, true);
        assertTrue(silence.tick(true, false));
        assertFalse(silence.tick(false, false), "during the quiet");
        assertFalse(silence.tick(true, false));
    }
}
