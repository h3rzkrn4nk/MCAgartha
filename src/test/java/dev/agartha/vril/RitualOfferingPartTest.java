package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** The bowl glows for part of a ritual's offering, and goes out at the first item that doesn't belong. */
class RitualOfferingPartTest {
    private static final List<Predicate<String>> PARTS = List.of("candle"::equals, "crystal"::equals);

    @Test
    void partOfAnOfferingBelongs() {
        assertTrue(Ritual.allBelong(List.of("candle"), PARTS));
        assertTrue(Ritual.allBelong(List.of("crystal", "candle"), PARTS));
    }

    @Test
    void oneWrongItemPutsItOut() {
        assertFalse(Ritual.allBelong(List.of("candle", "dirt"), PARTS));
        assertFalse(Ritual.allBelong(List.of("dirt"), PARTS));
    }

    @Test
    void emptyBowlOrNoOfferingNeverGlows() {
        assertFalse(Ritual.allBelong(List.<String>of(), PARTS));
        assertFalse(Ritual.allBelong(List.of("candle"), List.<Predicate<String>>of()));
    }
}
