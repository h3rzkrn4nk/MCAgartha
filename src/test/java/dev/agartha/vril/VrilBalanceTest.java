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

    @Test void aLeapSparesOnlyTheFallBackToWhereItBegan() {
        assertEquals(0, GlyphEvents.leapFall(6, 64, 64), "back on the same ground");
        assertEquals(0, GlyphEvents.leapFall(3, 64, 67), "up on a ledge");
        assertEquals(40, GlyphEvents.leapFall(46, 64, 24), "off a cliff");
        assertEquals(5, GlyphEvents.leapFall(5, 64, 24), "a fall broken on the way down counts from there");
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

    @Test void corruptionRunsToOneHundredPercent() {
        float c = 0F;
        for (int i = 0; i < 1000; i++) c = VrilBalance.addCorruption(c, 0.05F);
        assertEquals(1F, c, 1e-6);
        assertEquals(4, VrilBalance.stage(c), "100% is Hollowed");
        assertEquals(0F, VrilBalance.addCorruption(0.1F, -1F));
    }

    @Test void theBurnOutHoldsVrilAtZeroAndDropsCorruptionToNinety() {
        VrilData d = new VrilData();
        d.setCorruption(1F);
        d.burnOut(12000L);
        assertTrue(d.burntOut());
        assertEquals(0F, d.vril());
        assertEquals(VrilBalance.BURNOUT_CORRUPTION, d.corruption(), 1e-6);
        d.setVril(40F);
        assertEquals(0F, d.vril(), "no Vril comes back while it lasts");
        d.endBurnout();
        d.setVril(40F);
        assertEquals(40F, d.vril(), 1e-6);
    }

    @Test void aHollowPaysMoreInsteadOfBurningOut() {
        assertEquals(1F, VrilBalance.hollowStrain(0.5F), 1e-6);
        assertEquals(1F, VrilBalance.hollowStrain(0.75F), 1e-6, "nothing extra up to Hollowing");
        assertEquals(1.25F, VrilBalance.hollowStrain(0.875F), 1e-6);
        assertEquals(1.5F, VrilBalance.hollowStrain(1F), 1e-6, "half again at 100%");
    }

    @Test void hollowKillsGiveVrilBySize() {
        assertEquals(1F, VrilBalance.hollowKillVril(4F), 1e-6, "a chicken");
        assertEquals(2.5F, VrilBalance.hollowKillVril(10F), 1e-6, "a cow");
        assertEquals(5F, VrilBalance.hollowKillVril(20F), 1e-6, "a zombie");
        assertEquals(10F, VrilBalance.hollowKillVril(300F), 1e-6, "capped");
    }

    @Test void hollowCastsGrowCheaperAndStrongerKeeperCastsDearer() {
        assertEquals(1F, VrilBalance.corruptionCost(VrilPath.HOLLOW, 0));
        assertEquals(0.9F, VrilBalance.corruptionCost(VrilPath.HOLLOW, 1));
        assertEquals(0.8F, VrilBalance.corruptionCost(VrilPath.HOLLOW, 2));
        assertEquals(0.65F, VrilBalance.corruptionCost(VrilPath.HOLLOW, 3));
        assertEquals(1.2F, VrilBalance.corruptionStrength(VrilPath.HOLLOW, 2));
        assertEquals(1.35F, VrilBalance.corruptionStrength(VrilPath.HOLLOW, 3));
        assertEquals(1.1F, VrilBalance.corruptionCost(VrilPath.KEEPER, 2));
        assertEquals(1.25F, VrilBalance.corruptionCost(VrilPath.KEEPER, 3));
        assertEquals(1F, VrilBalance.corruptionStrength(VrilPath.KEEPER, 3));
        assertEquals(1F, VrilBalance.corruptionCost(VrilPath.WAYFARER, 3));
        assertEquals(0.5F, VrilBalance.selfHealFactor(3));
        assertEquals(1F, VrilBalance.selfHealFactor(2));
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
        // A Hollow's body bears it better: half the damage, the same corruption.
        VrilBalance.Overdraw hollow = VrilBalance.overdraw(25F, VrilBalance.CORRUPTION_CAP, true);
        assertEquals(2.5F, hollow.damage(), 1e-4);
        assertEquals(0.1F, VrilBalance.overdraw(25F, 0F, true).corruption(), 1e-5);
        assertEquals(1.5F, VrilBalance.HOLLOW_CORRUPTION_FACTOR, 1e-6);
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

    @Test void meditationCleansesAStageThenOnlySoothesFromMarked() {
        assertEquals(0.24F, VrilBalance.afterMeditation(0.49F), 1e-6);
        assertEquals(0F, VrilBalance.afterMeditation(0.1F));
        assertEquals(0.55F, VrilBalance.afterMeditation(0.6F), 1e-6);
        assertEquals(0.5F, VrilBalance.afterMeditation(0.52F), 1e-6, "never below Marked");
        assertEquals(0.85F, VrilBalance.afterMeditation(0.9F), 1e-6);
    }

    @Test void deathTakesAStageOfCorruption() {
        assertEquals(0.75F, VrilBalance.afterDeath(1F), 1e-6);
        assertEquals(0.35F, VrilBalance.afterDeath(0.6F), 1e-6, "also from Marked on, where meditation stops");
        assertEquals(0F, VrilBalance.afterDeath(0.1F));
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
        d.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 2, List.of(self, light));
        d.setAvailableInsight(8);
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(1)));
        assertTrue(d.addMasteryChoice(light, Mastery.Choice.COOLDOWN));
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(2)));
        assertTrue(d.addMasteryChoice(light, Mastery.Choice.STRENGTH));

        d.recordKindling();
        d.recordKindling();
        d.visitNode(3, -4);
        d.visitNode(5, 7);
        d.visitNode(-1, 2);
        d.setShrineMark(net.minecraft.core.BlockPos.asLong(120, 64, -300), true);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData copy = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(net.minecraft.core.BlockPos.asLong(120, 64, -300), copy.shrineMark(), "the client draws Ilsa's mark");
        assertTrue(copy.shrineMarkFound());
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
        assertEquals(List.of(self, light), copy.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 2));
        assertEquals(8, copy.insight());
        assertEquals(5, copy.availableInsight());
        assertEquals(2, copy.mastery(light));
        assertEquals(Mastery.Choice.COOLDOWN, copy.masteryChoice(light, 1));
        assertEquals(Mastery.Choice.STRENGTH, copy.masteryChoice(light, 2));
        assertEquals(1, copy.masteryCount(light, Mastery.Choice.COOLDOWN));
        for (int i : new int[] {0, 1, 3, 4}) assertEquals(List.of(), copy.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, i));
    }

    @Test void masteryChoicesAreEligibleAndNeverSpecial() {
        VrilData data = new VrilData();
        Identifier lightId = Identifier.fromNamespaceAndPath("agartha", "light");
        Identifier restoreId = Identifier.fromNamespaceAndPath("agartha", "restore");
        Glyph light = new Glyph(Glyph.Kind.EFFECT, VrilPath.KEEPER, 1, 8, 1, 120, 1, 0, 20, List.of(), 0,
                Glyph.Source.SHRINE, Identifier.fromNamespaceAndPath("agartha", "glyph/effect_light"));
        Glyph restore = new Glyph(Glyph.Kind.EFFECT, VrilPath.KEEPER, 1, 24, 1, 4, 1, 0, 10, List.of(), 0,
                Glyph.Source.SHRINE, Identifier.fromNamespaceAndPath("agartha", "glyph/effect_restore"));
        data.learn(lightId);
        data.learn(restoreId);

        assertTrue(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.STRENGTH));
        assertTrue(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.COOLDOWN));
        assertTrue(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.COST));
        assertFalse(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.SPECIAL));
        assertFalse(Mastery.eligibleChoices(data, restoreId, restore).contains(Mastery.Choice.COOLDOWN));
        assertFalse(Mastery.eligibleChoices(data, restoreId, restore).contains(Mastery.Choice.SPECIAL));

        // Light's 1 s cooldown: ×0.7 gives 14 ticks, then 10, the floor.
        assertTrue(data.addMasteryChoice(lightId, Mastery.Choice.COOLDOWN));
        assertTrue(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.COOLDOWN));
        assertTrue(data.addMasteryChoice(lightId, Mastery.Choice.COOLDOWN));
        assertFalse(Mastery.eligibleChoices(data, lightId, light).contains(Mastery.Choice.COOLDOWN));

        data.setMastery(restoreId, 3);
        assertEquals(Mastery.Choice.STRENGTH, data.masteryChoice(restoreId, 1));
        assertEquals(Mastery.Choice.COOLDOWN, data.masteryChoice(restoreId, 2));
        assertEquals(Mastery.Choice.COST, data.masteryChoice(restoreId, 3));
    }

    @Test void quickCastSlotsFollowActivePathConfigurationAndPersist() {
        VrilData data = new VrilData();
        Identifier self = Identifier.fromNamespaceAndPath("agartha", "self");
        Identifier light = Identifier.fromNamespaceAndPath("agartha", "light");
        Identifier projectile = Identifier.fromNamespaceAndPath("agartha", "projectile");
        Identifier shadow = Identifier.fromNamespaceAndPath("agartha", "shadow");
        List<Identifier> keeperSpell = List.of(self, light);
        List<Identifier> dualPathSpell = List.of(projectile, shadow);

        data.awaken(VrilPath.KEEPER);
        data.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0, keeperSpell);
        data.awaken(VrilPath.WAYFARER);
        assertEquals(List.of(), data.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0), "a new Path pair starts from the legacy/default slots");
        data.setSlot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0, dualPathSpell);

        data.quiet(VrilPath.WAYFARER);
        assertEquals(keeperSpell, data.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));
        data.reopen(VrilPath.WAYFARER);
        assertEquals(dualPathSpell, data.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, data);
        VrilData synced = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(dualPathSpell, synced.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));
        synced.quiet(VrilPath.WAYFARER);
        assertEquals(keeperSpell, synced.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));

        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        data.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(dualPathSpell, saved.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));
        saved.quiet(VrilPath.WAYFARER);
        assertEquals(keeperSpell, saved.slot(dev.agartha.item.VrilFocusItem.Kind.STAFF, 0));
    }

    @Test void eachFocusKindKeepsItsOwnSavedSpells() {
        var STAFF = dev.agartha.item.VrilFocusItem.Kind.STAFF;
        var ROD = dev.agartha.item.VrilFocusItem.Kind.ROD;
        var BONE = dev.agartha.item.VrilFocusItem.Kind.BONE;
        VrilData data = new VrilData();
        Identifier self = Identifier.fromNamespaceAndPath("agartha", "self");
        List<Identifier> staffSpell = List.of(self, Identifier.fromNamespaceAndPath("agartha", "heal"));
        List<Identifier> rodSpell = List.of(self, Identifier.fromNamespaceAndPath("agartha", "dash"));
        data.awaken(VrilPath.KEEPER);
        data.setSlot(STAFF, 0, staffSpell);
        assertEquals(List.of(), data.slot(ROD, 0), "another kind starts empty, not with the staff's spells");
        data.setSlot(ROD, 0, rodSpell);
        assertEquals(staffSpell, data.slot(STAFF, 0));
        assertEquals(rodSpell, data.slot(ROD, 0));
        assertEquals(List.of(), data.slot(BONE, 0));
        data.awaken(VrilPath.WAYFARER);
        assertEquals(List.of(), data.slot(ROD, 0), "within a kind, each Path set still has its own loadout");
        data.quiet(VrilPath.WAYFARER);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, data);
        VrilData synced = VrilData.STREAM_CODEC.decode(buf);
        synced.quiet(VrilPath.WAYFARER);
        assertEquals(rodSpell, synced.slot(ROD, 0));
        assertEquals(staffSpell, synced.slot(STAFF, 0));

        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        data.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(rodSpell, saved.slot(ROD, 0));
        assertEquals(staffSpell, saved.slot(STAFF, 0));
    }

    @Test void eachFocusKindKeepsItsOwnPreparedSpell() {
        var STAFF = dev.agartha.item.VrilFocusItem.Kind.STAFF;
        var ROD = dev.agartha.item.VrilFocusItem.Kind.ROD;
        var BONE = dev.agartha.item.VrilFocusItem.Kind.BONE;
        VrilData data = new VrilData();
        Identifier self = Identifier.fromNamespaceAndPath("agartha", "self");
        Identifier heal = Identifier.fromNamespaceAndPath("agartha", "heal");
        Identifier dash = Identifier.fromNamespaceAndPath("agartha", "dash");
        data.learn(self); data.learn(heal); data.learn(dash);
        List<Identifier> staffSpell = List.of(self, heal);
        List<Identifier> rodSpell = List.of(self, dash);
        data.prepare(STAFF, staffSpell);
        assertEquals(staffSpell, data.prepared(), "the staff's prepared spell is the no-focus one");
        assertEquals(List.of(), data.prepared(ROD), "another kind starts empty, not with the staff's spell");
        data.prepare(ROD, rodSpell);
        assertEquals(staffSpell, data.prepared(STAFF));
        assertEquals(rodSpell, data.prepared(ROD));
        assertEquals(List.of(), data.prepared(BONE));
        data.awaken(VrilPath.WAYFARER);
        assertEquals(List.of(), data.prepared(ROD), "within a kind, each Path set still has its own spell");
        assertEquals(List.of(), data.prepared(STAFF), "preparing with no active Paths leaves other staff profiles empty");
        data.quiet(VrilPath.WAYFARER);
        assertEquals(rodSpell, data.prepared(ROD));
        data.forget(heal);
        assertEquals(List.of(), data.prepared(STAFF), "forgetting a glyph clears the prepared spells that used it");
        assertEquals(rodSpell, data.prepared(ROD), "spells without the forgotten glyph keep");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, data);
        VrilData synced = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(List.of(), synced.prepared(STAFF));
        assertEquals(rodSpell, synced.prepared(ROD));

        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        data.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(List.of(), saved.prepared(STAFF));
        assertEquals(rodSpell, saved.prepared(ROD));
    }

    @Test void legacyPreparedSpellRemainsAStaffFallback() {
        var staff = dev.agartha.item.VrilFocusItem.Kind.STAFF;
        var rod = dev.agartha.item.VrilFocusItem.Kind.ROD;
        var legacy = List.of(Identifier.fromNamespaceAndPath("agartha", "self"),
                Identifier.fromNamespaceAndPath("agartha", "light"));
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        var legacyList = output.list("prepared", Identifier.CODEC);
        legacy.forEach(legacyList::add);
        var data = new VrilData();
        data.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));

        data.awaken(VrilPath.KEEPER);
        assertEquals(legacy, data.prepared(staff));
        assertEquals(List.of(), data.prepared(rod));
        data.prepare(staff, List.of());
        data.quiet(VrilPath.KEEPER);
        assertEquals(legacy, data.prepared(staff));
        data.reopen(VrilPath.KEEPER);
        assertEquals(List.of(), data.prepared(staff));
    }

    @Test void eachPurchasedPathTierAwardsInsight() {
        VrilData data = new VrilData();
        data.setTier(VrilPath.KEEPER, 4);
        data.setTier(VrilPath.WAYFARER, 2);
        assertEquals(4, Insight.tierInsight(data));
    }

    @Test void satchelGrowsNineSlotsATier() {
        assertEquals(0, VrilBalance.satchelSlots(0));
        assertEquals(9, VrilBalance.satchelSlots(1));
        assertEquals(18, VrilBalance.satchelSlots(2));
        assertEquals(27, VrilBalance.satchelSlots(3));
        assertEquals(VrilBalance.satchelSlots(VrilBalance.MAX_TIER), VrilBalance.satchelSlots(9), "tiers stop at the last");
        assertEquals(0, VrilBalance.satchelSlots(-1));
        assertTrue(VrilBalance.satchelSlots(VrilBalance.MAX_TIER) <= VrilBalance.SATCHEL_MAX_SLOTS);
    }

    @Test void wayfarerTierSyncsAndSaves() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.WAYFARER);
        d.setTier(VrilPath.WAYFARER, 2);
        Identifier mastered = Identifier.fromNamespaceAndPath("agartha", "dash");
        d.addInsight(4);
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(1)));
        assertTrue(d.addMasteryChoice(mastered, Mastery.Choice.SPECIAL));
        d.setSpellLevel(mastered, 6);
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
        assertEquals(4, saved.insight());
        assertEquals(4, saved.availableInsight(), "the retired Special rank is refunded at load");
        assertEquals(0, saved.mastery(mastered));
        assertEquals(1, saved.takeRefundedInsight());
        assertEquals(0, saved.takeRefundedInsight(), "reported once");
        assertEquals(6, saved.spellLevel(mastered));

        d.reset();
        assertEquals(0, d.tier(VrilPath.WAYFARER));
        assertEquals(0, d.kindledShrineCount());
    }

    @Test void seekerBiomesRaiseMaxVrilForGood() {
        VrilData d = new VrilData();
        float before = d.maxVril();
        d.addDiscoveryVril(VrilBalance.SEEKER_BIOME_MAX_VRIL);
        d.addDiscoveryVril(VrilBalance.SEEKER_BIOME_MAX_VRIL);
        assertEquals(before + 2 * VrilBalance.SEEKER_BIOME_MAX_VRIL, d.maxVril(), 1e-5);
        assertEquals(2 * VrilBalance.SEEKER_BIOME_MAX_VRIL, d.discoveryVril(), 1e-5);
    }

    @Test void aBoundThrallIsMendedToAtLeast65Percent() {
        assertEquals(13F, dev.agartha.vril.Thralls.boundHealth(4F, 20F), 1e-5);
        assertEquals(18F, dev.agartha.vril.Thralls.boundHealth(18F, 20F), 1e-5);
    }
}
