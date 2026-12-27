package dev.agartha.npc;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** On 1.21.1 the Overworld traders' offers are Java, not data. */
class OverworldTradersTest {
    @Test void aTraderChoosesFromMoreThanHeCarries() {
        assertEquals(4, OverworldTraders.WARES.size());
        for (var wares : OverworldTraders.WARES) {
            assertTrue(wares.count() > 0);
            assertTrue(wares.offers().length > wares.count());
        }
    }
}
