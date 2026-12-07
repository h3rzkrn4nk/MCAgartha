package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.vril.VrilData;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;

class DreamProgressTest {
    private static DreamProgress read(CompoundTag tag) {
        DreamProgress result = new DreamProgress();
        result.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.EMPTY, tag));
        return result;
    }

    @Test void saveRoundTripPreservesProgressAndRecovery() {
        DreamProgress d = new DreamProgress();
        d.route = true; d.victory = true; d.coreClaimed = true; d.completed = 15; d.faction = "keeper";
        d.lastSleep = 42; d.session = "session"; d.originDimension = "minecraft:overworld"; d.outcome = "success";
        d.x = 12.5; d.y = 64; d.z = -4; d.yaw = 30; d.pitch = -15; d.health = 12;
        d.food = 14; d.saturation = 3; d.air = 250; d.flying = true; d.mayfly = true; d.noGravity = true; d.slot = 3;
        d.forcedChunks.add(net.minecraft.world.level.ChunkPos.pack(-4,9));
        var output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        d.serialize(output);
        DreamProgress saved = read(output.buildResult());
        assertTrue(saved.route && saved.victory && saved.coreClaimed && saved.active());
        assertEquals(15, saved.completed); assertEquals("keeper", saved.faction); assertEquals(42, saved.lastSleep);
        assertEquals("session", saved.session); assertEquals("minecraft:overworld", saved.originDimension);
        assertEquals("success", saved.outcome); assertEquals(12.5, saved.x); assertEquals(64, saved.y); assertEquals(-4, saved.z);
        assertEquals(30, saved.yaw); assertEquals(-15, saved.pitch); assertEquals(12, saved.health);
        assertEquals(14, saved.food); assertEquals(3, saved.saturation); assertEquals(250, saved.air);
        assertTrue(saved.flying && saved.mayfly && saved.noGravity); assertEquals(3, saved.slot);
        assertEquals(d.forcedChunks,saved.forcedChunks);
        assertTrue(saved.guardianTierUnlocked()); assertTrue(saved.factionTierUnlocked("keeper"));
        assertFalse(saved.factionTierUnlocked("hollow"));
    }

    @Test void oldSavesAndTrialOrderingHaveSafeDefaults() {
        DreamProgress d = read(new CompoundTag());
        assertFalse(d.route || d.victory || d.coreClaimed || d.active());
        assertEquals(Long.MIN_VALUE, d.lastSleep); assertEquals(-1, d.slot);
        assertTrue(d.forcedChunks.isEmpty());
        assertTrue(d.pendingDrops.isEmpty());
        assertEquals("air", d.next());
        d.completed = 1; assertEquals("mirror", d.next());
        d.completed = 3; assertEquals("fire", d.next());
        d.completed = 7; assertEquals("water", d.next());
        d.completed = 15; assertEquals("guardian", d.next());
        d.completed = 10; assertEquals("air", d.next());
        CompoundTag tag = new CompoundTag(); tag.putInt("completed", 31);
        assertEquals(15, read(tag).completed);
    }

    @Test void failureAttunementDebitPreservesEarnedTotalAndMaxVril() {
        VrilData vril = new VrilData();
        vril.setAttunement(50);
        float max = vril.maxVril();
        int earned = vril.attunement();
        int debit = Math.min(DreamBalance.FAILURE_ATTUNEMENT, vril.availableAttunement());
        assertTrue(vril.spendAttunement(debit));
        assertEquals(earned, vril.attunement());
        assertEquals(max, vril.maxVril());
        assertEquals(earned - debit, vril.availableAttunement());
        assertFalse(vril.spendAttunement(vril.availableAttunement() + 1));
        assertEquals(max, vril.maxVril());
    }

    @Test void emptyPendingDropQueueRoundTripsWithoutRegistryContext() {
        DreamProgress progress=new DreamProgress();
        var output=TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        progress.serialize(output);
        assertTrue(read(output.buildResult()).pendingDrops.isEmpty());
    }
}
