package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Minecraft caps max health at 1024, so pools above the cap are kept by scaling hits down instead. */
class ArenaBossHealthTest {
    /** Dying loses the fight, but not for those still standing, even if they are off the arena for a moment. */
    @Test
    void theFightIsLostOnceEveryoneWhoFoughtHasDied() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2);
        assertEquals(false, ArenaBossFight.defeated(Set.of(), Set.of(), id -> true));
        assertEquals(false, ArenaBossFight.defeated(Set.of(a), Set.of(), id -> true), "stepped out");
        assertEquals(true, ArenaBossFight.defeated(Set.of(a), Set.of(a), id -> true));
        assertEquals(false, ArenaBossFight.defeated(Set.of(a, b), Set.of(a), id -> true), "one still stands");
        assertEquals(true, ArenaBossFight.defeated(Set.of(a, b), Set.of(a), a::equals), "the other one logged out");
        assertEquals(true, ArenaBossFight.defeated(Set.of(a, b), Set.of(a, b), id -> true));
    }

    @Test
    void poolsUnderTheCapAreNotScaled() {
        assertEquals(1F, ArenaBossFight.damageScale(600F));
        assertEquals(1F, ArenaBossFight.damageScale(ArenaBossFight.HEALTH_CAP));
    }

    @Test
    void poolsOverTheCapScaleHitsDown() {
        assertEquals(1.4F, ArenaBossFight.damageScale(AvatarFight.maxHealth(1)), 1e-4);
        assertEquals(3.5F, ArenaBossFight.damageScale(AvatarFight.maxHealth(4)), 1e-4);
    }

    @Test
    void everyBossFitsUnderMinecraftsCapOrScales() {
        assertEquals(1F, ArenaBossFight.damageScale(SunwardenFight.MAX_HEALTH));
        assertEquals(1F, ArenaBossFight.damageScale(HollowKingFight.MAX_HEALTH));
        assertEquals(1F, ArenaBossFight.damageScale(GaleFight.MAX_HEALTH));
        assertEquals(true, GuardianFight.MAX_HEALTH <= 1024F);
    }
}
