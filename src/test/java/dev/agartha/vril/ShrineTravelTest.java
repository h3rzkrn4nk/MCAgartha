package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShrineTravelTest {
    @Test void fartherCostsMoreUpToACeiling() {
        assertEquals(5, ShrineTravel.cost(0));
        assertEquals(15, ShrineTravel.cost(1500), 1e-3);
        assertEquals(ShrineTravel.MOST_COST, ShrineTravel.cost(1_000_000));
    }

    /** The dialog sends the name quoted, with quotes, apostrophes and backslashes escaped. */
    @Test void namesComeOutAsTyped() {
        assertEquals("Miner's Rest", ShrineTravel.cleanName("\"Miner\\'s Rest\""));
        assertEquals("The \"Old\" \\ Well", ShrineTravel.cleanName("\"The \\\"Old\\\" \\\\ Well\""));
        assertEquals("typed by hand", ShrineTravel.cleanName("  typed by hand "));
        assertEquals("", ShrineTravel.cleanName("\"  \""));
        assertEquals(ShrineTravel.NAME_LENGTH, ShrineTravel.cleanName("x".repeat(90)).length());
    }

    @Test void onlyKindledShrinesTakeNames() {
        var here = net.minecraft.resources.Identifier.fromNamespaceAndPath("agartha", "agartha");
        var data = new VrilData();
        assertFalse(data.nameShrine(here, 7, "Home"));
        data.recordKindledShrine(here, 7);
        assertTrue(data.nameShrine(here, 7, "Home"));
        assertEquals("Home", data.shrineName(here, 7));
        assertEquals("", data.shrineName(here, 8));
        assertTrue(data.nameShrine(here, 7, ""));
        assertEquals("", data.shrineName(here, 7));
    }
}
