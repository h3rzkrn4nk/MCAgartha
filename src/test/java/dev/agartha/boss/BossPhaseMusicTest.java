package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import org.junit.jupiter.api.Test;

class BossPhaseMusicTest {
    private static ServerBossEvent bar(Component name) {
        var bar = new ServerBossEvent(UUID.randomUUID(), name, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
        bar.setPlayBossMusic(true);
        return bar;
    }

    @Test void phaseChangesAndLateJoinsUseTheBarKeyRegardlessOfLanguage() {
        var bar = bar(Component.literal("Waiting"));
        var nearby = bar(Component.translatable("entity.agartha.crystal_colossus"));
        for (var phase : List.of("blade_of_noon", "mirror_court", "overcharge", "court", "drain", "collapse",
                "crosswinds", "sighting", "eye", "corona", "eclipse", "black_noon")) {
            bar.setName(BossPhaseMusic.title(phase, "Translated title"));
            assertEquals(phase, BossPhaseMusic.select(List.of(nearby, bar)));
            assertEquals(phase, BossPhaseMusic.select(List.of(bar)));
        }
        bar.setPlayBossMusic(false);
        assertEquals("", BossPhaseMusic.select(List.of(bar)));
        assertEquals("", BossPhaseMusic.select(List.of()));
    }

    @Test void roamingBossesChangeMusicAtTheirActualAttackThresholds() {
        var wreck = bar(Component.translatable("entity.agartha.drowned_warden"));
        var crystal = bar(Component.translatable("entity.agartha.crystal_colossus"));
        assertEquals("wreck", BossPhaseMusic.select(List.of(wreck)));
        wreck.setProgress(.5F);
        crystal.setProgress(.5F);
        assertEquals("undertow", BossPhaseMusic.select(List.of(wreck)));
        assertEquals("awakening", BossPhaseMusic.select(List.of(crystal)));
        crystal.setProgress(.49F);
        assertEquals("fracture", BossPhaseMusic.select(List.of(crystal)));
        wreck.setPlayBossMusic(false);
        assertEquals("fracture", BossPhaseMusic.select(List.of(wreck, crystal)));
    }

    @Test void noMusicForDreamGuardianAndNoLoopingBiomeMusic() {
        for (String phase : List.of("astral_trials", "guardian_forms", "collapsing_threshold")) {
            assertFalse(BossPhaseMusic.PHASES.contains(phase));
            assertEquals("", BossPhaseMusic.select(List.of(bar(BossPhaseMusic.title(phase, "Guardian")))));
        }
        assertTrue(BossPhaseMusic.isLoop(Identifier.parse("agartha:music.combat.eye")));
        assertFalse(BossPhaseMusic.isLoop(Identifier.parse("agartha:music.land")));
        assertFalse(BossPhaseMusic.isLoop(Identifier.parse("other:music.combat.eye")));
    }
}
