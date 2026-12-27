package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SunStagesTest {
    @Test void threeWardensMakeBlackNoon() {
        assertEquals(3, SunStages.WARDENS.size());
        assertEquals(SunStages.WANING, SunStages.stage(0));
        assertEquals(SunStages.DIMMING, SunStages.stage(1));
        assertEquals(SunStages.ECLIPSE, SunStages.stage(2));
        assertEquals(SunStages.BLACK_NOON, SunStages.stage(3));
        assertEquals(SunStages.BLACK_NOON, SunStages.stage(9));
        assertEquals(4, SunStages.NAMES.length);
    }
}
