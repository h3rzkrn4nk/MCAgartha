package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;
import dev.agartha.Agartha;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class DreamEncounterBoundsTest {
        @Test void dreamSpellAccessIsStageSpecific() {
            assertTrue(DreamEncounterManager.spellAllowed("guardian","running","light"));
            assertTrue(DreamEncounterManager.spellAllowed("air","running","dash"));
            assertTrue(DreamEncounterManager.spellAllowed("water","running","dash"));
            assertFalse(DreamEncounterManager.spellAllowed("air","running","light"));
            assertFalse(DreamEncounterManager.spellAllowed("water","running","light"));
            assertFalse(DreamEncounterManager.spellAllowed("mirror","running","dash"));
            assertFalse(DreamEncounterManager.spellAllowed("guardian","intro","light"));
        }
        @Test void hungerIsFrozenInTrialsButRunsDuringGuardianCombat() {
            assertTrue(DreamEncounterManager.freezeHunger("air"));
            assertTrue(DreamEncounterManager.freezeHunger("water"));
            assertFalse(DreamEncounterManager.freezeHunger("guardian"));
        }

    @Test void dreamFailureCostsFivePercentAndGuardianUsesTheSameSettlement() {
        assertEquals(.05F,dev.agartha.boss.DreamBalance.FAILURE_VRIL_FRACTION,.00001);
    }

    @Test void rejectedAcceptsAlwaysGetAnExplicitBlackoutReleasingReply() {
        assertEquals("offer",DreamEncounterManager.acceptRejectionState("offer"));
        for(String state:new String[]{"sleeping","preparing","intro","running","result","closed"})
            assertEquals("closed",DreamEncounterManager.acceptRejectionState(state));
        assertEquals("closed",DreamEncounterManager.acceptRejectionState(null));
    }
    @Test void guardianDreamsCanSleepInOverworldOrAgartha() {
        assertTrue(DreamEncounterManager.dreamSleepDimension(Level.OVERWORLD));
        assertTrue(DreamEncounterManager.dreamSleepDimension(ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID,"agartha"))));
        assertFalse(DreamEncounterManager.dreamSleepDimension(DreamEncounterManager.ASTRAL));
    }
    @Test void eachNightGetsItsOwnDreamRollEvenAfterTimeSetNight() {
        // Lying down again later in the same night keeps the key: no re-roll.
        long first=DreamEncounterManager.nightKey(50_000,13_000);
        assertEquals(first,DreamEncounterManager.nightKey(50_400,13_400));
        // Completing the sleep jumps the clock to morning: a new day, so the next night differs.
        long morning=DreamEncounterManager.nightKey(50_401,24_000);
        assertNotEquals(first,morning);
        assertEquals(morning,DreamEncounterManager.nightKey(63_401,37_000));
        // `/time set night` on 1.21.1 puts the day time back to 13000 (day count 0) every time.
        long setNight=DreamEncounterManager.nightKey(51_000,13_000);
        assertNotEquals(first,setNight);
        assertNotEquals(setNight,DreamEncounterManager.nightKey(52_000,13_000));
    }
    @Test void fireFatigueGrowsGraduallyAndRemainsTraversable() {
        assertEquals(0,DreamEncounterManager.fireFatigue(-20));
        assertEquals(0,DreamEncounterManager.fireFatigue(0));
        assertEquals(.225,DreamEncounterManager.fireFatigue(900),.00001);
        assertEquals(.45,DreamEncounterManager.fireFatigue(1800),.00001);
        assertEquals(.45,DreamEncounterManager.fireFatigue(3600),.00001);
    }
    @Test void expandedSceneryAndRouteRemainResidentUntilCleanup() {
        for(int slot:new int[]{0,1,7}) {
            BlockPos origin=DreamArena.origin(slot);
            assertEnvelope(origin,"air",-12,-40,12,154);
            assertEnvelope(origin,"fire",-96,-24,96,232);
            assertEnvelope(origin,"mirror",-7,-8,7,230);
            assertEnvelope(origin,"water",-98,-12,98,DreamArena.WATER_END_Z);
            assertEnvelope(origin,"guardian",-34,-34,34,34);
        }
    }

    private static void assertEnvelope(BlockPos origin,String stage,int minX,int minZ,int maxX,int maxZ) {
        int[] chunks=DreamEncounterManager.arenaChunks(origin,stage);
        assertTrue(chunks[0]<=((origin.getX()+minX)>>4));
        assertTrue(chunks[1]<=((origin.getZ()+minZ)>>4));
        assertTrue(chunks[2]>=((origin.getX()+maxX)>>4));
        assertTrue(chunks[3]>=((origin.getZ()+maxZ)>>4));
        assertTrue((chunks[2]-chunks[0]+1)*16<512,"adjacent slots cannot share forced chunks");
    }
    @Test void returningPlayersLandOnGroundNeverInTheVoid() {
        // A bed: the spot beside the saved position wins.
        assertEquals(new BlockPos(10,64,10),DreamEncounterManager.landing(
                at -> at.equals(new BlockPos(10,64,10)) || at.getY()==20,new BlockPos(10,64,10),-64,320));
        // Started mid-air (creative flight at y 154): land on the first ground below, not at world spawn.
        assertEquals(new BlockPos(0,70,0),DreamEncounterManager.landing(
                at -> at.getY()==70 || at.getY()==40,new BlockPos(0,154,0),-64,320));
        // Ground only off to the side of the column.
        assertEquals(new BlockPos(2,30,-1),DreamEncounterManager.landing(
                at -> at.equals(new BlockPos(2,30,-1)),new BlockPos(0,154,0),-64,320));
        // Below everything (inside a cave under the floor): climb to the first ground above.
        assertEquals(new BlockPos(0,90,0),DreamEncounterManager.landing(
                at -> at.getY()==90,new BlockPos(0,-50,0),-64,320));
        // No ground anywhere: no landing, so the caller falls back to the respawn point.
        assertNull(DreamEncounterManager.landing(at -> false,new BlockPos(0,154,0),-64,320));
    }
}
