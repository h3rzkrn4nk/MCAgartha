package dev.agartha.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.agartha.item.VaelWingAnvil.NameChange;
import org.junit.jupiter.api.Test;

class VaelWingAnvilTest {
    @Test
    void untouchedNameFieldKeepsTheName() {
        assertEquals(NameChange.KEEP, VaelWingAnvil.nameChange(null, "Vael Chestplate", false));
        assertEquals(NameChange.KEEP, VaelWingAnvil.nameChange("Vael Chestplate", "Vael Chestplate", false));
        assertEquals(NameChange.KEEP, VaelWingAnvil.nameChange("Skyward", "Skyward", true));
    }

    @Test
    void newNameIsSetAndBlankClearsACustomName() {
        assertEquals(NameChange.SET, VaelWingAnvil.nameChange("Skyward", "Vael Chestplate", false));
        assertEquals(NameChange.CLEAR, VaelWingAnvil.nameChange("", "Skyward", true));
        assertEquals(NameChange.KEEP, VaelWingAnvil.nameChange("  ", "Vael Chestplate", false));
    }

    @Test
    void costsFiveLevelsPlusOneForARename() {
        assertEquals(5, VaelWingAnvil.xpCost(NameChange.KEEP));
        assertEquals(6, VaelWingAnvil.xpCost(NameChange.SET));
        assertEquals(6, VaelWingAnvil.xpCost(NameChange.CLEAR));
    }
}
