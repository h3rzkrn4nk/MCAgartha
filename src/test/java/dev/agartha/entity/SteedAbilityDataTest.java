package dev.agartha.entity;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.vril.RitualResults;
import dev.agartha.vril.VrilBalance;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SteedAbilityDataTest {
    private static final Path ASSETS = Path.of(System.getProperty("agartha.resources", "src/main/resources"))
            .resolve("assets/agartha");

    /** Every form the Binding gives has a move on the Agartha Action key: a cost, a cooldown and an icon. */
    @Test void everyFormHasItsMove() throws Exception {
        int forms = RitualResults.SERPENT + 1;
        assertEquals(forms, VrilBalance.STEED_ABILITY_COST.length);
        assertEquals(forms, VrilBalance.STEED_ABILITY_COOLDOWN.length);
        for (String icon : new String[] {"charge", "roar", "dive"})
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/gui/sprites/steed_ability/" + icon + ".png")), icon);
        for (int form = 0; form < forms; form++) {
            assertTrue(VrilBalance.STEED_ABILITY_COST[form] > 0, "form " + form);
            assertTrue(VrilBalance.STEED_ABILITY_COOLDOWN[form] > 0, "form " + form);
        }
        String lang = Files.readString(ASSETS.resolve("lang/en_us.json"));
        assertTrue(lang.contains("\"message.agartha.steed.no_vril\""));
        assertTrue(lang.contains("\"steed.agartha.form.1\": \"tiger\""));
    }

    /** The charge outruns any ridden gait, and a serpent's breach clears more than its plain jump. */
    @Test void movesOutdoTheirPlainGaits() {
        assertTrue(VrilBalance.STAG_CHARGE_SPEED > VrilBalance.STEED_SPEED);
        assertTrue(VrilBalance.SERPENT_BREACH_JUMP > 1F);
        assertTrue(VrilBalance.SERPENT_LAND_SPEED < 1.0);
        assertTrue(VrilBalance.TIGER_POUNCE_FORWARD > 0.4, "a pounce carries further than the plain forward push");
    }
}
