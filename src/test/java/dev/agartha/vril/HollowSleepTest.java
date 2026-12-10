package dev.agartha.vril;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HollowSleepTest {
    @Test void commandDayAndNoonAllowSleepOnEveryWorldDay() {
        for (long day : new long[]{0, 1, 1000}) {
            long start = day * 24000L;
            assertTrue(HollowSleep.daytime(start + 1000));
            assertTrue(HollowSleep.daytime(start + 6000));
            assertTrue(HollowSleep.daytime(start + 11999));
            assertFalse(HollowSleep.daytime(start + 12000));
            assertFalse(HollowSleep.daytime(start + 18000));
            assertTrue(HollowSleep.daytime(start + 24000));
        }
    }
    @Test void sleepAdvancesToNightOnTheCurrentDay() {
        for (long day : new long[]{0, 1, 10, 1000}) {
            long now = day * 24000L + 6000L;
            long target = HollowSleep.nextNightfall(now);
            assertEquals(day * 24000L + 14000L, target);
            assertTrue(target > now);
            assertTrue(dev.agartha.world.AgarthaTimeline.skyDarken(target, 0, 0) >= 4);
        }
    }

    @Test void duskEdgeNeverMovesTimeBackwards() {
        assertEquals(38000L, HollowSleep.nextNightfall(14000L));
        assertEquals(38000L, HollowSleep.nextNightfall(15000L));
    }
}
