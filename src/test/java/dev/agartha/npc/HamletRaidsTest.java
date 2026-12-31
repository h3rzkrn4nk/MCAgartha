package dev.agartha.npc;

import static org.junit.jupiter.api.Assertions.*;

import dev.agartha.npc.HamletRaids.Phase;
import dev.agartha.npc.HamletRaids.Raid;
import dev.agartha.world.structure.VaelSettlement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

class HamletRaidsTest {
    private static Raid reload(Raid raid) {
        var saved = Raid.CODEC.encodeStart(NbtOps.INSTANCE, raid).getOrThrow();
        return Raid.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test void savingMidWavePreservesTheClockAndRemainingAttackers() {
        var attackers = List.of(UUID.randomUUID(), UUID.randomUUID());
        var center = new BlockPos(-65, 103, 47);
        var raid = reload(new Raid(center, Rotation.CLOCKWISE_90, Phase.ATTACK, 3, 19, attackers, 0, Optional.empty()));
        assertTrue(raid.active());
        assertEquals(VaelSettlement.HAMLET, raid.site);
        assertEquals(1, raid.tier);
        assertEquals(center, raid.center);
        assertEquals(Rotation.CLOCKWISE_90, raid.rotation);
        assertEquals(3, raid.wave);
        assertEquals(19, raid.seconds);
        assertEquals(attackers, raid.raiders);
        raid.raiders.removeFirst();
        assertEquals(List.of(attackers.getLast()), reload(raid).raiders);
    }

    @Test void largestWaveSurvivesReloadAtEverySettlement() {
        var attackers = java.util.stream.Stream.generate(UUID::randomUUID).limit(6).toList();
        for (var site : VaelSettlement.values()) {
            var raid = reload(new Raid(BlockPos.ZERO, Rotation.NONE, Phase.ATTACK, 5, 90, attackers,
                    0, Optional.empty(), site, 3));
            assertEquals(site, raid.site);
            assertEquals(3, raid.tier);
            assertEquals(raid.waves(), raid.wave);
            assertEquals(attackers, raid.raiders);
        }
    }

    @Test void waveBarGolemAndTheFallenSurviveReload() {
        var raid = new Raid(BlockPos.ZERO, Rotation.NONE, Phase.ATTACK, 2, 40, List.of(UUID.randomUUID()), 0, Optional.empty());
        raid.waveHealth = 96;
        raid.golem = Optional.of(UUID.randomUUID());
        raid.fallen.add(new BlockPos(4, 70, -9));
        var again = reload(raid);
        assertEquals(96, again.waveHealth);
        assertEquals(raid.golem, again.golem);
        assertEquals(raid.fallen, again.fallen);
        again.fallen.clear(); // Must stay changeable after a reload.
    }

    @Test void raidsFromBeforeTheGolemStillLoad() {
        var saved = (CompoundTag) Raid.CODEC.encodeStart(NbtOps.INSTANCE,
                new Raid(BlockPos.ZERO, Rotation.NONE, Phase.ATTACK, 1, 40, List.of(UUID.randomUUID()), 0, Optional.empty())).getOrThrow();
        for (String key : List.of("wave_health", "golem", "fallen")) saved.remove(key);
        var raid = Raid.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertTrue(raid.active());
        assertTrue(raid.golem.isEmpty());
        assertTrue(raid.fallen.isEmpty());
    }

    @Test void raidersGlowForTheLatterHalfOfAWave() {
        assertEquals(HamletRaids.WAVE_SECONDS / 2, HamletRaids.GLOW_SECONDS);
    }

    @Test void onlyVictoryDiscountsTheFirstDayOfTheTwoDayTruce() {
        long start = 10_000;
        for (var phase : Phase.values()) {
            var raid = new Raid(BlockPos.ZERO, Rotation.NONE, phase, 0, 0, List.of(), start + 48_000, Optional.empty());
            assertEquals(phase == Phase.SAVED, raid.grateful(start + 23_999));
            assertFalse(raid.grateful(start + 24_000));
        }
    }

    @Test void lossAndWithdrawalStayInactiveAfterReload() {
        var villager = new CompoundTag();
        villager.putString("name", "Fara");
        var raid = reload(new Raid(BlockPos.ZERO, Rotation.NONE, Phase.LOST, 2, 0, List.of(), 0, Optional.of(villager)));
        assertEquals(Phase.LOST, raid.phase);
        assertEquals(villager, raid.evacuee.orElseThrow());
        assertFalse(raid.active());
        var cancelled = reload(new Raid(BlockPos.ZERO, Rotation.NONE, Phase.WITHDRAWN, 3, 12, List.of(), 0, Optional.empty()));
        assertFalse(cancelled.active());
        assertFalse(cancelled.grateful(0));
    }
}
