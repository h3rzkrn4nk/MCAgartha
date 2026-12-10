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
            assertTrue(DreamClient.glyphWheelAllowed(true,"lesson_keeper","running"));
            assertFalse(DreamClient.glyphWheelAllowed(true,"lesson_keeper","intro"));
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
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("entity.iron_golem.hurt")));
        assertTrue(DreamClient.isGuardianHurtSound(
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("entity.iron_golem.step")));
        assertFalse(DreamClient.isGuardianHurtSound(
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("entity.player.hurt")));
    }

    @Test void waterEntryLocksMovementFromTheTeleportUntilTheRun() {
        assertTrue(DreamClient.waterEntryLocked("water","preparing",true),"right after the teleport");
        assertTrue(DreamClient.waterEntryLocked("water","intro",true));
        assertFalse(DreamClient.waterEntryLocked("water","running",true));
        assertFalse(DreamClient.waterEntryLocked("water","result",true));
        assertFalse(DreamClient.waterEntryLocked("water","preparing",false),"not before the arena");
        assertFalse(DreamClient.waterEntryLocked("fire","intro",true));
    }
    @Test void guardianParticlesFadeQuicklyAfterTheirAttack() {
        assertEquals(24,DreamClient.guardianParticleLifetime(70),"end rods no longer linger");
        assertEquals(12,DreamClient.guardianParticleLifetime(12),"short particles are unchanged");
        // Falling water released 5-7 blocks up needs about 17 ticks to land.
        assertTrue(DreamClient.GUARDIAN_PARTICLE_LIFETIME>=20,"falling water still reaches the floor");
    }
}
