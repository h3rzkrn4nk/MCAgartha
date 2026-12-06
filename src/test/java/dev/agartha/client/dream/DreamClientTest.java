package dev.agartha.client.dream;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.Test;

class DreamClientTest {
        @Test void glyphWheelIsClosedDuringTrialsAndAvailableForTheGuardianFight() {
            assertTrue(DreamClient.glyphWheelAllowed(false,"air","running"));
            assertFalse(DreamClient.glyphWheelAllowed(true,"air","running"));
            assertFalse(DreamClient.glyphWheelAllowed(true,"guardian","intro"));
            assertTrue(DreamClient.glyphWheelAllowed(true,"guardian","running"));
        }

    @Test void mirrorFogDensifiesAfterEachReflection() {
        assertEquals(48,DreamClient.mirrorFogRange(0));
        assertEquals(17,DreamClient.mirrorFogRange(1));
        assertEquals(10,DreamClient.mirrorFogRange(2));
        assertEquals(10,DreamClient.mirrorFogRange(8));
    }

    @Test void onlyDreamMusicIsSuppressed() {
        assertTrue(DreamClient.shouldMuteDreamMusic(true,true,SoundSource.MUSIC));
        assertFalse(DreamClient.shouldMuteDreamMusic(true,true,SoundSource.AMBIENT));
        assertFalse(DreamClient.shouldMuteDreamMusic(true,false,SoundSource.MUSIC));
        assertFalse(DreamClient.shouldMuteDreamMusic(false,true,SoundSource.MUSIC));
    }

    @Test void vanillaIronGolemSoundsAreFilteredForTheGuardian() {
        assertTrue(DreamClient.isGuardianHurtSound(
                net.minecraft.resources.Identifier.withDefaultNamespace("entity.iron_golem.hurt")));
        assertTrue(DreamClient.isGuardianHurtSound(
                net.minecraft.resources.Identifier.withDefaultNamespace("entity.iron_golem.step")));
        assertFalse(DreamClient.isGuardianHurtSound(
                net.minecraft.resources.Identifier.withDefaultNamespace("entity.player.hurt")));
    }
}
