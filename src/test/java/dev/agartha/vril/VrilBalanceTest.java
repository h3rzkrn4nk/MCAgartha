package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.agartha.effect.VrilEffects;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class VrilBalanceTest {
    @Test void vrilDebugCommandStateMatchesTheRequestedMax() {
        assertArrayEquals(new int[]{0,0},VrilBalance.maxVrilDebugState(50));
        assertArrayEquals(new int[]{50,0},VrilBalance.maxVrilDebugState(55));
        assertArrayEquals(new int[]{0,1},VrilBalance.maxVrilDebugState(60));
        assertArrayEquals(new int[]{90,1},VrilBalance.maxVrilDebugState(69));
        assertArrayEquals(new int[]{0,5},VrilBalance.maxVrilDebugState(100));
    }

    @Test void tierUpGrants30VrilAndWideningStaysSeparate() {
        assertEquals(3,VrilBalance.LEVEL_UP_FREE_WIDENINGS);
        assertEquals(30,VrilBalance.VRIL_PER_WIDENING*VrilBalance.LEVEL_UP_FREE_WIDENINGS);
    }

    @Test void capacityGrowsWithAttunementWithoutACap() {
        assertEquals(50F, VrilBalance.maxVril(0));
        assertEquals(50.1F, VrilBalance.maxVril(1));
        assertEquals(51F, VrilBalance.maxVril(10));
        assertEquals(52.5F, VrilBalance.maxVril(25));
        assertEquals(60F, VrilBalance.maxVril(100));
        assertEquals(100F, VrilBalance.maxVril(500), "no cap: every point earned counts");
        assertEquals(50F, VrilBalance.maxVril(-3));
        assertEquals("50.1", VrilBalance.formatVril(VrilBalance.maxVril(1)));
        assertEquals("51", VrilBalance.formatVril(VrilBalance.maxVril(10)));
        assertTrue(VrilBalance.BASE_MAX_VRIL >= 30, "a new player can afford the first Kindling (30 Vril)");
    }

    @Test void tiersAreAwakenedThenBoughtWithAttunementThatKeepsMaxVril() {
        VrilData d = new VrilData();
        assertEquals(0, d.tier(VrilPath.KEEPER));
        d.awaken(VrilPath.KEEPER);
        assertEquals(1, d.tier(VrilPath.KEEPER));
        assertEquals(0, d.tier(VrilPath.HOLLOW));
        d.setAttunement(40);
        assertTrue(d.spendAttunement(VrilBalance.tierUpAttunement(2)));
        assertEquals(40 - VrilBalance.TIER_TWO_ATTUNEMENT, d.availableAttunement());
        assertEquals(VrilBalance.maxVril(40), d.maxVril());
        assertFalse(d.spendAttunement(d.availableAttunement() + 1));
        d.setTier(VrilPath.KEEPER, 9);
        assertEquals(VrilBalance.MAX_TIER, d.tier(VrilPath.KEEPER));
        assertEquals(0, VrilBalance.tierUpAttunement(VrilBalance.MAX_TIER + 1));
    }

    @Test void corruptionNeverReachesStageTwo() {
        float c = 0F;
        for (int i = 0; i < 1000; i++) c = VrilBalance.addCorruption(c, 0.05F);
        assertEquals(VrilBalance.CORRUPTION_CAP, c, 1e-6);
        assertEquals(1, VrilBalance.stage(c));
        assertTrue(c < 0.5F);
        assertEquals(0F, VrilBalance.addCorruption(0.1F, -1F));
    }

    @Test void stagesFollowTheDesignThresholds() {
        assertEquals(0, VrilBalance.stage(0.249F));
        assertEquals(1, VrilBalance.stage(0.25F));
        assertEquals(2, VrilBalance.stage(0.5F));
        assertEquals(3, VrilBalance.stage(0.75F));
        assertEquals(4, VrilBalance.stage(1F));
    }

    @Test void regenDependsOnDifficultyShrinesAndCrystals() {
        // Normal: slow everywhere, faster at a shrine or a crystal.
        assertEquals(0.5F, VrilBalance.regenPerTick(false, false, false) * 20F, 1e-5);
        assertEquals(1.4F, VrilBalance.regenPerTick(false, true, false) * 20F, 1e-5);
        assertEquals(2.0F, VrilBalance.regenPerTick(false, false, true) * 20F, 1e-5);
        // Hard: nothing away from a shrine or a crystal.
        assertEquals(0F, VrilBalance.regenPerTick(true, false, false), 1e-7);
        assertEquals(0.9F, VrilBalance.regenPerTick(true, true, false) * 20F, 1e-5);
        assertEquals(1.5F, VrilBalance.regenPerTick(true, false, true) * 20F, 1e-5);
    }

    @Test void wideningRaisesMaxVrilAtARisingPrice() {
        assertEquals(10, VrilBalance.wideningCost(0));
        assertEquals(15, VrilBalance.wideningCost(1));
        assertEquals(55, VrilBalance.wideningCost(9));
        assertEquals(105, VrilBalance.wideningCost(19), "the price keeps rising, without end");
        assertEquals(VrilBalance.maxVril(40), VrilBalance.maxVril(40, 0));
        assertEquals(VrilBalance.maxVril(40) + 30, VrilBalance.maxVril(40, 3));
        assertEquals(1090F, VrilBalance.maxVril(500, 99));

        VrilData d = new VrilData();
        d.setAttunement(50);
        assertTrue(d.spendAttunement(VrilBalance.wideningCost(d.widenings())));
        d.setWidenings(d.widenings() + 1);
        assertEquals(65F, d.maxVril(), "widening adds on top of earned attunement, which spending doesn't lower");
        assertEquals(40, d.availableAttunement());
    }

    @Test void overdrawGoesToCorruptionThenToHealth() {
        VrilBalance.Overdraw clean = VrilBalance.overdraw(25F, 0F);
        assertEquals(0.1F, clean.corruption(), 1e-5);
        assertEquals(0F, clean.damage(), 1e-6);
        VrilBalance.Overdraw capped = VrilBalance.overdraw(25F, VrilBalance.CORRUPTION_CAP);
        assertEquals(0F, capped.corruption(), 1e-6);
        assertEquals(5F, capped.damage(), 1e-4);
        // 10 Vril of room under the cap: those become corruption, the other 15 damage.
        VrilBalance.Overdraw split = VrilBalance.overdraw(25F, VrilBalance.CORRUPTION_CAP - 0.04F);
        assertEquals(0.04F, split.corruption(), 1e-5);
        assertEquals(3F, split.damage(), 1e-3);
    }

    @Test void shrinesHaveALimitedNumberOfKindlings() {
        assertEquals(3, VrilBalance.kindlingsLeft(0, 3));
        assertEquals(1, VrilBalance.kindlingsLeft(2, 3));
        assertEquals(0, VrilBalance.kindlingsLeft(3, 3));
        assertEquals(0, VrilBalance.kindlingsLeft(8, 5));
        assertEquals(VrilBalance.MAX_KINDLINGS_PER_SHRINE, VrilBalance.kindlingsLeft(0, 99));
        assertEquals(1, VrilBalance.MIN_KINDLINGS_PER_SHRINE);
    }

    @Test void strainBelowATenth() {
        assertTrue(VrilBalance.strained(9.9F, 100));
        assertFalse(VrilBalance.strained(10F, 100));
    }

    @Test void meditationCleansesExactlyOneStage() {
        VrilData d = new VrilData();
        d.setCorruption(VrilBalance.CORRUPTION_CAP);
        d.setCorruption(d.corruption() - VrilBalance.MEDITATION_CLEANSE);
        assertEquals(0, d.stage());
    }

    @Test void wardFactor() {
        assertEquals(0.75F, VrilEffects.wardFactor(0), 1e-6);
        assertEquals(0.6F, VrilEffects.wardFactor(1), 1e-6);
        assertEquals(0.5F, VrilEffects.wardFactor(9), 1e-6);
    }

    @Test void dataSpendsOnlyWhatItHas() {
        VrilData d = new VrilData();
        assertTrue(d.spend(20F));
        assertEquals(30F, d.vril(), 1e-5);
        assertFalse(d.spend(31F));
        assertEquals(30F, d.vril(), 1e-5);
        d.setAvailableAttunement(1);
        d.setVril(1000F);
        assertEquals(50.1F, d.vril());
        d.setAvailableAttunement(0);
        assertEquals(50F, d.vril());
    }

    @Test void syncRoundTripsWhatTheClientNeeds() {
        VrilData d = new VrilData();
        d.setAttunement(85);
        d.awaken(VrilPath.KEEPER);
        d.setTier(VrilPath.KEEPER, 2);
        d.spendAttunement(15);
        d.setWidenings(7);
        d.setVril(1000F);
        d.setCorruption(0.3F);
        Identifier self = Identifier.fromNamespaceAndPath("agartha", "self");
        Identifier light = Identifier.fromNamespaceAndPath("agartha", "light");
        d.learn(self);
        d.learn(light);
        d.prepare(List.of(self, light));
        d.setCooldownUntil(light, 4242L);
        d.setSlot(2, List.of(self, light));

        d.recordKindling();
        d.recordKindling();
        d.visitNode(3, -4);
        d.visitNode(5, 7);
        d.visitNode(-1, 2);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData copy = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(128.5F, copy.vril());
        assertEquals(128.5F, copy.maxVril());
        assertEquals(85, copy.attunement());
        assertEquals(70, copy.availableAttunement());
        assertEquals(2, copy.kindlings());
        assertEquals(3, copy.visitedNodeCount());
        assertEquals(2, copy.tier(VrilPath.KEEPER));
        assertEquals(0, copy.tier(VrilPath.HOLLOW));
        assertEquals(0.3F, copy.corruption(), 1e-6);
        assertEquals(d.glyphs(), copy.glyphs());
        assertEquals(List.of(self, light), copy.prepared());
        assertEquals(4242L, copy.cooldownUntil(light));
        assertEquals(0L, copy.cooldownUntil(self), "only Effects cool down");
        assertEquals(List.of(self, light), copy.slot(2));
        for (int i : new int[] {0, 1, 3, 4}) assertEquals(List.of(), copy.slot(i));
    }

    @Test void satchelGrowsNineSlotsATier() {
        assertEquals(0, VrilBalance.satchelSlots(0));
        assertEquals(9, VrilBalance.satchelSlots(1));
        assertEquals(18, VrilBalance.satchelSlots(2));
        assertEquals(27, VrilBalance.satchelSlots(3));
        assertEquals(VrilBalance.SATCHEL_MAX_SLOTS, VrilBalance.satchelSlots(9));
        assertEquals(0, VrilBalance.satchelSlots(-1));
        assertTrue(VrilBalance.satchelSlots(VrilBalance.MAX_TIER) <= VrilBalance.SATCHEL_MAX_SLOTS);
    }

    @Test void wayfarerTierSyncsAndSaves() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.WAYFARER);
        d.setTier(VrilPath.WAYFARER, 2);
        assertTrue(d.awakened(VrilPath.WAYFARER));
        assertTrue(d.awakened(VrilPath.NONE), "any awake Path opens the pathless glyphs");
        assertFalse(d.awakened(VrilPath.KEEPER));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData synced = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(2, synced.tier(VrilPath.WAYFARER));

        Identifier agartha = Identifier.fromNamespaceAndPath("agartha", "agartha");
        assertTrue(d.recordKindledShrine(agartha, 42L));
        assertFalse(d.recordKindledShrine(agartha, 42L), "the same shrine counts once");
        assertTrue(d.recordKindledShrine(agartha, 43L));
        assertTrue(d.recordKindledShrine(Identifier.withDefaultNamespace("overworld"), 42L));
        assertEquals(3, d.kindledShrineCount());

        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        d.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(2, saved.tier(VrilPath.WAYFARER));
        assertEquals(3, saved.kindledShrineCount());

        d.reset();
        assertEquals(0, d.tier(VrilPath.WAYFARER));
        assertEquals(0, d.kindledShrineCount());
    }
}
