package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import dev.agartha.vril.Faction;
import dev.agartha.vril.VrilData;
import dev.agartha.vril.VrilBalance;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class AdventureProgressTest {
    @Test void quietDaysPersistResetAndAwardOnlyOnceAtOneHundredDays() {
        var progress = new AdventureProgress();
        for (int tick = 0; tick < 99 * 24_000; tick++) assertFalse(progress.quietTick());
        progress = copy(progress);
        for (int tick = 0; tick < 23_999; tick++) assertFalse(progress.quietTick());
        assertTrue(progress.quietTick());
        assertFalse(progress.quietTick());
        progress.resetQuietDays();
        for (int tick = 0; tick < 100 * 24_000 - 1; tick++) assertFalse(progress.quietTick());
        assertTrue(progress.quietTick());
    }

    @Test void allFourFactionsMustAgreeAtOnce() {
        var data = new VrilData();
        assertEquals("", AdventureEvents.standingMilestone(data));
        for (Faction faction : Faction.values()) data.setStanding(faction, VrilBalance.TRUSTED);
        assertEquals("world_peace", AdventureEvents.standingMilestone(data));
        data.setStanding(Faction.KEEPERS, VrilBalance.TRUSTED - 1);
        assertEquals("", AdventureEvents.standingMilestone(data));
        for (Faction faction : Faction.values()) data.setStanding(faction, VrilBalance.HOSTILE);
        assertEquals("a_spectre_is_haunting_agartha", AdventureEvents.standingMilestone(data));
        data.setStanding(Faction.SEEKERS, VrilBalance.HOSTILE + 1);
        assertEquals("", AdventureEvents.standingMilestone(data));
    }

    private static void awake(AdventureProgress p, long from, long to) {
        for (long tick = from; tick <= to; tick++) {
            p.sample("agartha", Vec3.ZERO, tick, tick, false, true, false, false);
        }
    }

    private static AdventureProgress copy(AdventureProgress p) {
        var out = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        p.serialize(out);
        var copy = new AdventureProgress();
        copy.deserialize(TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.EMPTY, out.buildResult()));
        return copy;
    }

    @Test void travelCountsExactlyTwentyThousandBlocksAndExcludesLargeJumpsAndDimensionChanges() {
        var p = new AdventureProgress();
        p.sample("agartha", Vec3.ZERO, 0, 0, true, true, false, false);
        for (int i = 1; i <= 20_000; i++) p.sample("agartha", new Vec3(i, 0, 0), i, i, true, true, false, false);
        assertEquals(20_000, p.distance());
        assertEquals(20_000, copy(p).distance());

        p = new AdventureProgress();
        p.sample("overworld", Vec3.ZERO, 0, 0, false, true, false, false);
        p.sample("overworld", new Vec3(10, 0, 0), 1, 1, false, true, false, false);
        p.sample("agartha", new Vec3(20, 0, 0), 2, 2, true, true, false, false);
        p.sample("agartha", new Vec3(30, 0, 0), 3, 3, true, true, false, false);
        p.sample("agartha", new Vec3(30_000, 0, 0), 4, 4, true, true, false, false);
        assertEquals(10, p.distance());
        p.interruptMovement();
        p.sample("agartha", new Vec3(30_005, 0, 0), 5, 5, true, true, false, false);
        assertEquals(10, p.distance(), "A reported teleport must not count even a short jump");
        var restored = copy(p);
        restored.sample("agartha", new Vec3(40_000, 0, 0), 6, 6, true, true, false, false);
        assertEquals(10, restored.distance(), "Reloading must not add movement from a saved position");
    }

    @Test void fourteenFullConsecutiveNightsAreRequired() {
        var p = new AdventureProgress();
        awake(p, 12_999, 13 * 24_000L + 22_999);
        assertEquals(13, p.nights());
        awake(p, 13 * 24_000L + 23_000, 13 * 24_000L + 23_000);
        assertEquals(14, p.nights());
    }

    @Test void joiningMidnightDoesNotCountAPartialNight() {
        var p = new AdventureProgress();
        awake(p, 18_000, 23_000);
        assertEquals(0, p.nights());
        awake(p, 23_001, 47_000);
        assertEquals(1, p.nights());
    }

    @Test void skippedNightResetsAnAwakePlayersStreak() {
        var p = new AdventureProgress();
        awake(p, 12_999, 38_000);
        assertEquals(1, p.nights());
        // Another player sleeping, or a time command, jumps from night to morning.
        awake(p, 48_000, 48_000);
        assertEquals(0, p.nights());
        awake(p, 48_001, 71_000);
        assertEquals(1, p.nights());
    }

    @Test void sleepAndHollowPathResetTheStreak() {
        for (boolean hollow : new boolean[]{false, true}) {
            var p = new AdventureProgress();
            awake(p, 12_999, 38_000);
            assertEquals(1, p.nights());
            p.sample("agartha", Vec3.ZERO, 38_001, 38_001, false, true, !hollow, hollow);
            assertEquals(0, p.nights());
            awake(p, 38_002, 47_000);
            assertEquals(0, p.nights(), "The remainder of an interrupted night is not a full night");
        }
    }

    @Test void restartPreservesProgressButNightsMissedWhileOfflineResetIt() {
        var p = new AdventureProgress();
        awake(p, 12_999, 38_000);
        p = copy(p);
        awake(p, 38_001, 47_000);
        assertEquals(2, p.nights());
        p = copy(p);
        awake(p, 72_000, 72_000);
        assertEquals(0, p.nights());
    }

    @Test void travellingBetweenDimensionsWithTheSameNightClockDoesNotCountAsSleep() {
        var p = new AdventureProgress();
        awake(p, 12_999, 38_000);
        for (long tick = 38_001; tick <= 47_000; tick++) {
            p.sample("overworld", Vec3.ZERO, tick, tick, false, true, false, false);
        }
        assertEquals(2, p.nights());
    }

    @Test void timelessDimensionsCannotSupplyAnAwakeNight() {
        var p = new AdventureProgress();
        awake(p, 12_999, 38_000);
        p.sample("nether", Vec3.ZERO, 38_001, 38_001, false, false, false, false);
        assertEquals(0, p.nights());
        for (long tick = 38_002; tick <= 47_000; tick++) {
            p.sample("nether", Vec3.ZERO, tick, tick, false, false, false, false);
        }
        assertEquals(0, p.nights());
    }
}
