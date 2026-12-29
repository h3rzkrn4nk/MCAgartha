package dev.agartha.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class SoundEffectSwitchTest {
    @Test void coversOurEffectsAndAmbienceButNeitherMusicNorVanilla() {
        for (String effect : new String[] {"agartha:spell.blast", "agartha:ambient.shore.additions", "agartha:entity.sky_whale.call"}) {
            assertTrue(SoundEffectSwitch.isEffect(Identifier.parse(effect)), effect);
        }
        for (String other : new String[] {"agartha:music.land", "agartha:music.combat", "minecraft:block.stone.break"}) {
            assertFalse(SoundEffectSwitch.isEffect(Identifier.parse(other)), other);
        }
    }
}
