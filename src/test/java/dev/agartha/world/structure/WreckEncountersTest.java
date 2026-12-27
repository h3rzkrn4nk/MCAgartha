package dev.agartha.world.structure;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.List;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

class WreckEncountersTest {
    @Test void firstVisitIsSharedAndSurvivesSaving() {
        var world = new WreckEncounters(List.of());
        long wreck = -8032311901L;
        assertTrue(world.attempt(wreck, false, () -> true));
        assertTrue(world.isDirty());
        assertFalse(world.attempt(wreck, false, () -> fail("second visitor spawned another Warden")));
        var saved = WreckEncounters.CODEC.encodeStart(NbtOps.INSTANCE, world).getOrThrow();
        var loaded = WreckEncounters.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertFalse(loaded.attempt(wreck, false, () -> fail("reloading reset the wreck")));
        assertTrue(loaded.attempt(wreck + 1, false, () -> true));
        assertTrue(loaded.attempt(wreck, true, () -> true));
        assertFalse(loaded.attempt(wreck, false, () -> fail("rematch reset first visit")));
    }

    @Test void blockedSpawnsCanRetryAndAnEarlyShellCountsAsFirstVisit() {
        var world = new WreckEncounters(List.of());
        assertFalse(world.attempt(0, false, () -> false));
        assertFalse(world.isDirty());
        assertTrue(world.attempt(0, false, () -> true));
        assertTrue(world.attempt(1, true, () -> true));
        assertFalse(world.attempt(1, false, () -> fail("double spawn after shell")));
    }
}
