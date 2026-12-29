package dev.agartha.boss;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Minecraft caps max health at 1024, so pools above the cap are kept by scaling hits down instead. */
class ArenaBossHealthTest {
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
