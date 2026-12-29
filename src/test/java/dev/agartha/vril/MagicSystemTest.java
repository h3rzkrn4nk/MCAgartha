package dev.agartha.vril;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** The two-Path limit, Insight and Mastery, the bigger first offering and the meditation dream bonus. */
class MagicSystemTest {
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("agartha", path);
    }

    private static Glyph effect(VrilPath path, int tier) {
        return new Glyph(Glyph.Kind.EFFECT, path, tier, 5F, 1F, 1F, 1F, 0F, 20, List.of(), 0F, Glyph.Source.SHRINE,
                id("glyph/effect_light"));
    }

    private static Glyph modifier() {
        return new Glyph(Glyph.Kind.MODIFIER, VrilPath.NONE, 0, 0F, 1.5F, 0F, 1.5F, 0F, 0, List.of(), 0F,
                Glyph.Source.SHRINE, id("glyph/modifier_power"));
    }

    @Test void atMostTwoPathsAreActiveAndAQuietedPathKeepsEverything() {
        VrilData d = new VrilData();
        assertTrue(d.roomForPath());
        d.awaken(VrilPath.KEEPER);
        assertEquals(VrilPath.KEEPER, d.primary(), "the first Path becomes primary");
        d.awaken(VrilPath.HOLLOW);
        assertEquals(VrilBalance.MAX_ACTIVE_PATHS, d.activePaths().size());
        assertFalse(d.roomForPath());

        d.setTier(VrilPath.HOLLOW, 2);
        d.learn(id("shadow"));
        d.setMastery(id("shadow"), 2);
        d.quiet(VrilPath.HOLLOW);
        assertFalse(d.active(VrilPath.HOLLOW));
        assertTrue(d.quieted(VrilPath.HOLLOW));
        assertTrue(d.awakened(VrilPath.HOLLOW), "a quieted Path is still awakened");
        assertEquals(2, d.tier(VrilPath.HOLLOW), "tiers are kept");
        assertTrue(d.glyphs().contains(id("shadow")), "glyphs are kept");
        assertEquals(2, d.mastery(id("shadow")), "ranks are kept");
        assertTrue(d.roomForPath());
        assertFalse(d.setPrimary(VrilPath.HOLLOW), "a quieted Path can't be primary");

        d.awaken(VrilPath.WAYFARER);
        assertFalse(d.roomForPath());
        d.quiet(VrilPath.WAYFARER);
        d.reopen(VrilPath.HOLLOW);
        assertTrue(d.active(VrilPath.HOLLOW));
        assertEquals(2, d.tier(VrilPath.HOLLOW));
        assertTrue(d.setPrimary(VrilPath.HOLLOW));
        assertEquals(VrilPath.HOLLOW, d.primary());
        assertTrue(d.active(VrilPath.NONE), "Pathless glyphs work while any Path is active");
    }

    @Test void quietedPathsSealTheirGlyphsAndTiersLockTheRest() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.KEEPER);
        d.awaken(VrilPath.HOLLOW);
        Glyph keeperOne = effect(VrilPath.KEEPER, 1), keeperTwo = effect(VrilPath.KEEPER, 2);
        Glyph hollow = effect(VrilPath.HOLLOW, 1), wayfarer = effect(VrilPath.WAYFARER, 1);
        assertTrue(Spells.usable(d, keeperOne));
        assertFalse(Spells.usable(d, keeperTwo), "tier 2 glyphs wait for tier 2");
        assertTrue(Spells.usable(d, hollow));
        assertFalse(Spells.usable(d, wayfarer), "a Path never awakened");
        d.quiet(VrilPath.HOLLOW);
        assertFalse(Spells.usable(d, hollow), "a quieted Path's glyphs are sealed");
        assertEquals("message.agartha.spell.sealed", Spells.refusal(d, List.of(effect(VrilPath.NONE, 0), hollow)));
        assertNull(Spells.refusal(d, List.of(effect(VrilPath.NONE, 0), keeperOne)));
    }

    @Test void highTiersNeedTheGuardianAndAFactionAndQuietedPathsCantDeepen() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.KEEPER);
        dev.agartha.boss.DreamProgress dream = new dev.agartha.boss.DreamProgress();
        assertNull(Spells.tierGate(d, dream, VrilPath.KEEPER, 2));
        assertNull(Spells.tierGate(d, dream, VrilPath.KEEPER, 3), "tier 3 has no gate");
        assertEquals("message.agartha.path.tier.needs_guardian", Spells.tierGate(d, dream, VrilPath.KEEPER, 4));
        dream.victory = true;
        assertNull(Spells.tierGate(d, dream, VrilPath.KEEPER, 4));
        assertEquals("message.agartha.path.tier.needs_faction", Spells.tierGate(d, dream, VrilPath.KEEPER, 5));
        d.awaken(VrilPath.HOLLOW);
        d.quiet(VrilPath.KEEPER);
        assertEquals("message.agartha.path.tier.quieted", Spells.tierGate(d, dream, VrilPath.KEEPER, 2));
        assertEquals(5, VrilBalance.MAX_TIER);
        assertEquals(45, VrilBalance.tierUpAttunement(3));
        assertEquals(15, VrilBalance.tierUpLevels(3));
        assertEquals(60, VrilBalance.tierUpAttunement(4));
        assertEquals(20, VrilBalance.tierUpLevels(4));
        assertEquals(100, VrilBalance.tierUpAttunement(5));
        assertEquals(30, VrilBalance.tierUpLevels(5));
    }


    @Test void masteryCostsInsightAndNeedsTheGlyphAndItsTier() {
        assertEquals(1, VrilBalance.masteryInsight(1));
        assertEquals(2, VrilBalance.masteryInsight(2));
        assertEquals(3, VrilBalance.masteryInsight(3));
        assertEquals(6, VrilBalance.masteryInsight(1) + VrilBalance.masteryInsight(2) + VrilBalance.masteryInsight(3),
                "a glyph to rank III costs 6 Insight");

        VrilData d = new VrilData();
        d.awaken(VrilPath.KEEPER);
        Identifier light = id("light");
        Glyph glyph = effect(VrilPath.KEEPER, 1);
        assertEquals("message.agartha.mastery.no_ranks", Spells.masteryGate(d, id("power"), modifier()));
        assertEquals("message.agartha.mastery.unknown", Spells.masteryGate(d, light, glyph));
        d.learn(light);
        assertNull(Spells.masteryGate(d, light, glyph));
        d.setMastery(light, 1);
        assertEquals("message.agartha.mastery.needs_tier", Spells.masteryGate(d, light, glyph), "rank II needs tier 2");
        d.setTier(VrilPath.KEEPER, 2);
        assertNull(Spells.masteryGate(d, light, glyph));
        d.setMastery(light, 3);
        assertEquals("message.agartha.mastery.max", Spells.masteryGate(d, light, glyph));

        d.addInsight(5);
        assertTrue(d.spendInsight(3));
        assertFalse(d.spendInsight(3));
        assertEquals(2, d.availableInsight());
        assertEquals(5, d.insight());
        d.unlearnMastery();
        assertEquals(5, d.availableInsight(), "Unlearning returns every spent Insight");
        assertEquals(0, d.mastery(light));
    }

    @Test void insightFromEachPurchasedTierAfterAwakening() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.KEEPER);
        d.setTier(VrilPath.KEEPER, 2);
        assertEquals(1, Insight.tierInsight(d));
        d.setTier(VrilPath.KEEPER, 3);
        assertEquals(2, Insight.tierInsight(d));
        d.setTier(VrilPath.KEEPER, 4);
        assertEquals(3, Insight.tierInsight(d));
        d.setTier(VrilPath.KEEPER, 5);
        assertEquals(4, Insight.tierInsight(d));
        assertEquals(VrilBalance.CHAPTER_INSIGHT + VrilBalance.BOSS_INSIGHT,
                Insight.ADVANCEMENTS.get(id("keepers/guardian_victory")));
        assertEquals(2, Insight.ADVANCEMENTS.get(id("keepers/a_land_down_under")));
        assertEquals(2, Insight.ADVANCEMENTS.get(id("keepers/empedocles")));
    }

    @Test void spellLevelSpecialsLowerCostsAndChangeGlide() {
        VrilData d = new VrilData();
        assertEquals(8F, SpellLevels.cost(d, "self", "satchel", 8F));
        d.setSpellLevel(id("self"), 9);
        assertEquals(8F, SpellLevels.cost(d, "self", "satchel", 8F), "Self's cost cut is its level 10 special");
        d.setSpellLevel(id("self"), 10);
        assertEquals(7F, SpellLevels.cost(d, "self", "satchel", 8F));
        d.setSpellLevel(id("satchel"), 10);
        assertEquals(0F, SpellLevels.cost(d, "self", "satchel", 8F), "Satchel 10 opens for free");

        assertEquals(VrilBalance.GLIDE_FALL_SPEED, SpellLevels.glideFallSpeed(0, true));
        assertEquals(SpellLevels.GLIDE_FALL_SPEED, SpellLevels.glideFallSpeed(2, true));
        assertEquals(SpellLevels.GLIDE_FALL_SPEED * SpellLevels.GLIDE_DIVE, SpellLevels.glideFallSpeed(3, true));
        assertEquals(SpellLevels.GLIDE_FALL_SPEED, SpellLevels.glideFallSpeed(3, false));
        assertEquals(VrilBalance.GLIDE_MAX_DRIFT, SpellLevels.glideMaxDrift(0));
        assertEquals(SpellLevels.GLIDE_MAX_DRIFT, SpellLevels.glideMaxDrift(2));
    }

    @Test void dashTenKeepsASpareChargeAndSelfTenForgivesStrainOnceAMinute() {
        VrilData d = new VrilData();
        Identifier dash = id("dash");
        assertFalse(SpellLevels.spareCharge(d, dash, 100, 30));
        d.setSpellLevel(dash, 10);
        assertTrue(SpellLevels.spareCharge(d, dash, 100, 30));
        assertFalse(SpellLevels.spareCharge(d, dash, 110, 30), "one spare charge, recovering over the cooldown");
        assertTrue(SpellLevels.spareCharge(d, dash, 130, 30));
        assertFalse(SpellLevels.spareCharge(d, id("glide"), 500, 30), "only Dash has charges");

        assertFalse(SpellLevels.forgiveStrain(d, "self", 0));
        d.setSpellLevel(id("self"), 10);
        assertTrue(SpellLevels.forgiveStrain(d, "self", 1000));
        assertFalse(SpellLevels.forgiveStrain(d, "self", 1000 + SpellLevels.SELF_STRAIN_COOLDOWN - 1));
        assertTrue(SpellLevels.forgiveStrain(d, "self", 1000 + SpellLevels.SELF_STRAIN_COOLDOWN));
        assertFalse(SpellLevels.forgiveStrain(d, "projectile", 1_000_000));
    }

    @Test void spellLevelsCostExperienceAndStrengthenModestly() {
        assertEquals(2, SpellLevels.xpCost(2));
        assertEquals(10, SpellLevels.xpCost(10));
        int total = 0;
        for (int l = 2; l <= SpellLevels.MAX_LEVEL; l++) total += SpellLevels.xpCost(l);
        assertEquals(54, total, "a glyph from level 1 to 10");
        assertEquals(1F, SpellLevels.strength(1), 1e-6);
        assertEquals(1.27F, SpellLevels.strength(10), 1e-5);
        assertEquals(SpellLevels.strength(10), SpellLevels.strength(99), 1e-6, "capped at level 10");

        VrilData d = new VrilData();
        Identifier light = id("light");
        Glyph glyph = effect(VrilPath.KEEPER, 1);
        assertEquals(1, d.spellLevel(light), "every glyph starts at level 1");
        assertEquals("message.agartha.spell_level.no_levels", SpellLevels.gate(d, id("power"), modifier()));
        assertEquals("message.agartha.spell_level.unknown", SpellLevels.gate(d, light, glyph));
        d.learn(light);
        assertNull(SpellLevels.gate(d, light, glyph));
        assertFalse(SpellLevels.has(d, "light", SpellLevels.FIRST_SPECIAL));
        d.setSpellLevel(light, 5);
        assertTrue(SpellLevels.has(d, "light", SpellLevels.FIRST_SPECIAL));
        assertFalse(SpellLevels.has(d, "light", SpellLevels.SECOND_SPECIAL));
        d.setSpellLevel(light, 12);
        assertEquals(SpellLevels.MAX_LEVEL, d.spellLevel(light));
        assertEquals("message.agartha.spell_level.max", SpellLevels.gate(d, light, glyph));
        d.awaken(VrilPath.KEEPER);
        d.awaken(VrilPath.HOLLOW);
        d.quiet(VrilPath.KEEPER);
        d.setSpellLevel(light, 3);
        assertEquals("message.agartha.spell.sealed", SpellLevels.gate(d, light, glyph), "a quieted Path's glyphs wait");
    }

    @Test void spellLevelsSyncAndSave() {
        VrilData d = new VrilData();
        d.setSpellLevel(id("heal"), 7);
        d.setSpellLevel(id("touch"), 10);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData copy = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(7, copy.spellLevel(id("heal")));
        assertEquals(10, copy.spellLevel(id("touch")));

        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        d.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(7, saved.spellLevel(id("heal")));
        assertEquals(10, saved.spellLevel(id("touch")));
        d.reset();
        assertEquals(1, d.spellLevel(id("heal")));
    }

    @Test void legacySpecialRanksAreRefundedAndOthersKept() {
        VrilData d = new VrilData();
        d.addInsight(10);
        // A legacy save: dash ranks stored without choices read as Specials; restore's as Strength.
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(1)));
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(2)));
        d.addMasteryChoice(id("dash"), Mastery.Choice.SPECIAL);
        d.addMasteryChoice(id("dash"), Mastery.Choice.SPECIAL);
        assertTrue(d.spendInsight(VrilBalance.masteryInsight(1)));
        d.addMasteryChoice(id("restore"), Mastery.Choice.STRENGTH);
        assertEquals(6, d.availableInsight());
        assertEquals(3, d.refundLegacySpecials());
        assertEquals(0, d.mastery(id("dash")));
        assertEquals(1, d.mastery(id("restore")));
        assertEquals(9, d.availableInsight());
        assertEquals(0, d.refundLegacySpecials(), "nothing left to refund");
    }

    @Test void masteryNeverOffersTheRetiredSpecial() {
        VrilData d = new VrilData();
        Glyph glyph = effect(VrilPath.KEEPER, 1);
        for (String g : List.of("light", "dash", "restore")) {
            d.learn(id(g));
            assertFalse(Mastery.eligibleChoices(d, id(g), glyph).contains(Mastery.Choice.SPECIAL));
        }
        d.setMastery(id("dash"), 3);
        assertEquals(0, d.masteryCount(id("dash"), Mastery.Choice.SPECIAL), "debug ranks get stored choices");
        assertEquals(1.2F, Mastery.GENERIC_STRENGTH, 1e-6);
        assertEquals(0.7F, Mastery.GENERIC_COOLDOWN, 1e-6);
        assertEquals(0.75F, Mastery.GENERIC_COST, 1e-6);
        assertEquals(1.2F, Mastery.growth(d, id("self"), id("dash"), 1F, false), 1e-5,
                "three debug ranks are Strength, Cooldown and Cost: one Strength rank");
        assertEquals(0.7F, Mastery.cooldown(d, id("self"), id("dash")), 1e-5);
        assertEquals(0.75F, Mastery.cost(d, id("self"), id("dash")), 1e-5);
    }

    @Test void passiveVrilFollowsThePrimaryPath() {
        assertEquals(VrilBalance.LIGHT_VRIL_PER_SECOND, VrilBalance.lightVril(VrilPath.HOLLOW, 0));
        assertEquals(VrilBalance.LIGHT_VRIL_PER_SECOND, VrilBalance.lightVril(VrilPath.HOLLOW, VrilBalance.HOLLOW_DARK_LIGHT));
        assertEquals(0F, VrilBalance.lightVril(VrilPath.HOLLOW, VrilBalance.HOLLOW_DARK_LIGHT + 1));
        assertEquals(VrilBalance.LIGHT_VRIL_PER_SECOND, VrilBalance.lightVril(VrilPath.KEEPER, 15));
        assertEquals(0F, VrilBalance.lightVril(VrilPath.KEEPER, VrilBalance.KEEPER_BRIGHT_LIGHT - 1));
        assertEquals(0F, VrilBalance.lightVril(VrilPath.WAYFARER, 0));
        assertEquals(0F, VrilBalance.lightVril(VrilPath.SEEKER, 15));
        assertEquals(0F, VrilBalance.travelVril(0, 1F));
        assertEquals(VrilBalance.WAYFARER_VRIL_PER_BLOCK * 4, VrilBalance.travelVril(4, 1F), 1e-6);
        assertEquals(VrilBalance.WAYFARER_MAX_PER_SECOND, VrilBalance.travelVril(1000, 1F), 1e-6, "capped: no teleports");

        VrilData d = new VrilData();
        assertTrue(d.exploreChunk(42L));
        assertFalse(d.exploreChunk(42L), "a chunk pays once");
        assertTrue(d.exploreBiome("agartha:glowing_grove"));
        assertFalse(d.exploreBiome("agartha:glowing_grove"));
        assertTrue(d.exploreStructure(7L));
        assertFalse(d.exploreStructure(7L));
        for (long k = 0; k < VrilBalance.SEEKER_CHUNKS_KEPT + 10; k++) d.exploreChunk(1000 + k);
        assertEquals(VrilBalance.SEEKER_CHUNKS_KEPT, d.exploredChunkCount(), "only the newest chunks are kept");
    }

    @Test void satchelSlotsGrowWithTierAndLevel() {
        VrilData d = new VrilData();
        assertEquals(0, SpellLevels.satchelSlots(d), "no Wayfarer, no Satchel");
        d.awaken(VrilPath.WAYFARER);
        d.setTier(VrilPath.WAYFARER, 1);
        assertEquals(9, SpellLevels.satchelSlots(d));
        d.setSpellLevel(id("satchel"), 5);
        assertEquals(18, SpellLevels.satchelSlots(d));
        d.setSpellLevel(id("satchel"), 10);
        assertEquals(27, SpellLevels.satchelSlots(d));
        d.setTier(VrilPath.WAYFARER, VrilBalance.MAX_TIER);
        assertEquals(VrilBalance.SATCHEL_MAX_SLOTS, SpellLevels.satchelSlots(d), "never past six rows");
    }

    @Test void agarthaOresAreCommonOres() throws Exception {
        String tag;
        try (var in = MagicSystemTest.class.getResourceAsStream("/data/c/tags/block/ores.json")) {
            tag = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        for (String host : List.of("vael_stone", "agartha_stone_grey", "agartha_stone_blue_grey",
                "agartha_cobble_grey", "agartha_cobble_blue_grey")) {
            assertTrue(tag.contains("\"agartha:" + host + "_vael_ore\""), "Truesight finds Vael ore in " + host);
            assertTrue(tag.contains("\"agartha:" + host + "_diamond_ore\""));
        }
    }

    @Test void moreOfferingsGiveMoreRollsAtAShrinesLifetime() {
        AtomicInteger calls = new AtomicInteger();
        int[] draws = {1, 4, 2, 5, 3, 5};
        int best = VrilBalance.bestLimit(3, () -> draws[calls.getAndIncrement()]);
        assertEquals(4, best, "the best of three draws");
        assertEquals(3, calls.get());
        calls.set(0);
        VrilBalance.bestLimit(99, () -> draws[calls.getAndIncrement() % draws.length]);
        assertEquals(VrilBalance.MAX_OFFERING, calls.get(), "at most five offerings count");
        calls.set(0);
        VrilBalance.bestLimit(0, () -> { calls.incrementAndGet(); return 2; });
        assertEquals(1, calls.get(), "an empty bowl still rolls once");
    }

    @Test void meditatingOnRecentDaysRaisesTheDreamChance() {
        VrilData d = new VrilData();
        assertEquals(0, VrilData.meditationDay(23_999));
        assertEquals(1, VrilData.meditationDay(24_000));
        assertEquals(0, d.meditationDaysWithin(10, VrilBalance.DREAM_MEDITATION_WINDOW));
        d.recordMeditationDay(8);
        d.recordMeditationDay(9);
        d.recordMeditationDay(9);
        d.recordMeditationDay(5);
        assertEquals(2, d.meditationDaysWithin(10, VrilBalance.DREAM_MEDITATION_WINDOW), "days 8 and 9, once each");
        assertEquals(0.5, VrilBalance.dreamChance(0.3, 2), 1e-9);
        assertEquals(0.6, VrilBalance.dreamChance(0.3, 7), 1e-9, "only the window's days count");
        assertEquals(1.0, VrilBalance.dreamChance(0.95, 3), 1e-9);
        for (long day = 0; day < 40; day++) d.recordMeditationDay(day);
        assertEquals(3, d.meditationDaysWithin(39, VrilBalance.DREAM_MEDITATION_WINDOW));
    }

    @Test void oldMeditationDaysMigrateOnceAndSurviveSaving() {
        VrilData original = new VrilData();
        original.recordMeditationDay(8);
        original.recordMeditationDay(9);
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        original.serialize(output);
        var tag = output.buildResult();
        tag.remove("meditation_days_overworld_clock");

        VrilData loaded = new VrilData();
        loaded.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, tag));
        loaded.useOverworldMeditationClock(20L * 24000, 10L * 24000);
        assertEquals(2, loaded.meditationDaysWithin(20, 3));
        loaded.useOverworldMeditationClock(21L * 24000, 10L * 24000);
        assertEquals(1, loaded.meditationDaysWithin(21, 3));

        var saved = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        loaded.serialize(saved);
        VrilData reloaded = new VrilData();
        reloaded.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, saved.buildResult()));
        reloaded.useOverworldMeditationClock(21L * 24000, 10L * 24000);
        assertEquals(1, reloaded.meditationDaysWithin(21, 3));
    }

    @Test void pathsInsightMasteryAndMeditationSurviveTheClientSync() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.KEEPER);
        d.awaken(VrilPath.HOLLOW);
        d.quiet(VrilPath.KEEPER);
        d.setPrimary(VrilPath.HOLLOW);
        d.addInsight(7);
        d.spendInsight(3);
        d.setMastery(id("shadow"), 2);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData copy = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertTrue(copy.quieted(VrilPath.KEEPER));
        assertTrue(copy.active(VrilPath.HOLLOW));
        assertEquals(VrilPath.HOLLOW, copy.primary());
        assertEquals(7, copy.insight());
        assertEquals(4, copy.availableInsight());
        assertEquals(2, copy.mastery(id("shadow")));
    }

    @Test void touchAndRingAreCastableFormsWithTheirOwnMastery() {
        assertTrue(Spells.implemented(id("touch"), id("heal")));
        assertTrue(Spells.implemented(id("ring"), id("shadow")));
        assertTrue(Spells.beneficial("heal"));
        assertFalse(Spells.beneficial("shadow"));
        assertTrue(SpellLevels.RING_STRENGTH < 1F && SpellLevels.RING_STRENGTH_MASTERED > SpellLevels.RING_STRENGTH);
        assertTrue(SpellLevels.TOUCH_REACH_MASTERED > SpellLevels.TOUCH_REACH);
    }

    // ---- Phase 6: the whole Glyph Compendium ----

    @Test void hindsightReachesBackASecondPerLevelUpToNine() {
        assertEquals(1, Hindsight.seconds(1));
        assertEquals(5, Hindsight.seconds(5));
        assertEquals(9, Hindsight.seconds(9));
        assertEquals(9, Hindsight.seconds(10), "level 10 adds its special, not a tenth second");
        assertTrue(Hindsight.MARK_SECONDS > Hindsight.MAX_SECONDS, "a marked moment reaches further than the plain rewind");
        assertTrue(GlyphEffects.SELF_ONLY.contains("hindsight"));
        assertTrue(GlyphEffects.MOVEMENT.contains("hindsight"), "Delay never holds Hindsight back");
        assertTrue(Mastery.NO_STRENGTH.contains("hindsight"));
        assertTrue(GlyphOrder.SEEKER.contains("hindsight"));
    }

    @Test void everyCompendiumFormAndEffectIsImplemented() {
        for (String form : List.of("self", "projectile", "touch", "ring", "cone", "beam", "rune")) {
            assertTrue(Spells.FORMS.contains(form), form);
        }
        assertEquals(49, Spells.EFFECTS.size(), "9 shipped Effects, 33 from phase 6, then Radiance, Windcut, Truestrike, Shadowstep, Homeward, Shadowsight and Hindsight");
        assertTrue(Spells.EFFECTS.containsAll(GlyphEffects.INVERTIBLE));
        assertTrue(Spells.EFFECTS.containsAll(GlyphEffects.SELF_ONLY));
        assertTrue(Spells.EFFECTS.containsAll(GlyphEffects.BLOCK_EFFECTS));
        assertTrue(Spells.EFFECTS.containsAll(GlyphEffects.SHIPPED));
    }

    @Test void modifiersBecomeBitsAndScaleTheCast() {
        int mods = SpellCast.modsOf(List.of(id("duration"), id("focus")));
        SpellCast cast = new SpellCast(null, null, new java.util.UUID(0, 0), "ring", "heal", 4F, mods);
        assertTrue(cast.has(SpellCast.MOD_DURATION) && cast.has(SpellCast.MOD_FOCUS));
        assertFalse(cast.has(SpellCast.MOD_RADIUS) || cast.inverted());
        assertEquals(2F, cast.durationFactor(), 1.0E-6);
        assertEquals(0.5, cast.radiusFactor(), 1.0E-6, "Focus halves the area");
        assertEquals(1.0, cast.withMagnitude(1F).without(SpellCast.MOD_FOCUS).radiusFactor(), 1.0E-6);
        assertEquals(0, SpellCast.modsOf(List.of(id("unknown"))));
        int all = SpellCast.modsOf(List.of(id("power"), id("focus"), id("duration"), id("radius"), id("range"),
                id("linger"), id("split"), id("invert"), id("leyline"), id("echo"), id("delay"), id("quicken")));
        assertEquals(12, Integer.bitCount(all), "each of the 12 Modifiers has its own bit");
    }

    @Test void invertingTurnsWhatASpellDoesToWhomItReaches() {
        assertEquals(GlyphEffects.Nature.BENEFICIAL, GlyphEffects.nature("heal", false));
        assertEquals(GlyphEffects.Nature.HARMFUL, GlyphEffects.nature("heal", true), "Wither");
        assertEquals(GlyphEffects.Nature.HARMFUL, GlyphEffects.nature("drain", false));
        assertEquals(GlyphEffects.Nature.BENEFICIAL, GlyphEffects.nature("drain", true), "Transfuse");
        assertEquals(GlyphEffects.Nature.HARMFUL, GlyphEffects.nature("grow", true), "Blight");
        assertEquals(GlyphEffects.Nature.UTILITY, GlyphEffects.nature("mark", false));
        assertFalse(GlyphEffects.INVERTIBLE.contains("void_collapse"));
    }

    @Test void pathlessTieredGlyphsWaitForAnActivePathAtThatTier() {
        Glyph edge = new Glyph(Glyph.Kind.EFFECT, VrilPath.NONE, 2, 0F, 1F, 1F, 1F, 0F, 0, List.of(), 0F,
                Glyph.Source.SHRINE, id("icon"));
        VrilData d = new VrilData();
        assertFalse(Spells.usable(d, edge));
        d.awaken(VrilPath.KEEPER);
        assertFalse(Spells.usable(d, edge), "Keeper tier 1");
        d.setTier(VrilPath.KEEPER, 2);
        assertTrue(Spells.usable(d, edge));
    }

    @Test void seekerStateSurvivesTheClientSync() {
        VrilData d = new VrilData();
        d.awaken(VrilPath.SEEKER);
        d.setTier(VrilPath.SEEKER, 3);
        d.setVoidScarUntil(1000L);
        assertTrue(d.updateScar(10L));
        assertFalse(d.updateScar(20L), "no change while the scar holds");
        float scarredMax = d.maxVril();
        assertTrue(d.updateScar(1000L), "the scar fades");
        assertEquals(Math.max(VrilBalance.VOID_SCAR_FLOOR, d.maxVril() - VrilBalance.VOID_SCAR), scarredMax, 1.0E-4);
        d.setVoidScarUntil(5000L);
        d.updateScar(10L);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        VrilData.STREAM_CODEC.encode(buf, d);
        VrilData copy = VrilData.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        assertEquals(3, copy.tier(VrilPath.SEEKER));
        assertEquals(d.maxVril(), copy.maxVril(), 1.0E-4, "the scar reaches the HUD");
    }

    @Test void waypointsKeepTheNewestThreeAndFade() {
        VrilData d = new VrilData();
        for (long i = 1; i <= 4; i++) d.addWaypoint(i, 100L * i, 3);
        assertEquals(3, d.waypoints().size());
        assertEquals(2L, d.waypoints().get(0)[0], "the oldest made way");
        d.addWaypoint(3L, 900L, 3);
        assertEquals(3, d.waypoints().size(), "re-marking a spot moves it, not duplicates it");
        d.pruneWaypoints(250L);
        assertEquals(List.of(4L, 3L), d.waypoints().stream().map(w -> w[0]).toList());
        assertTrue(d.remember(7L));
        assertFalse(d.remember(7L), "Remembrance's attunement is once per structure");
    }

    @Test void theSeekerWakesOnlyAfterThreeNodes() {
        VrilData d = new VrilData();
        assertEquals(3, VrilBalance.SEEKER_NODES);
        assertTrue(VrilPath.AWAKENABLE.contains(VrilPath.SEEKER));
        d.visitNode(0, 0);
        d.visitNode(1, 0);
        assertEquals(2, d.visitedNodeCount());
        d.visitNode(1, 0);
        assertEquals(2, d.visitedNodeCount(), "a node counts once");
        d.visitNode(2, 0);
        assertTrue(d.visitedNodeCount() >= VrilBalance.SEEKER_NODES);
    }

    /** A fully raised Projectile and Shadow with Power dealt 69 a bolt, and 105 with its Echo. */
    @Test void aFullyRaisedAttackAddsItsBonusesUp() {
        VrilData d = new VrilData();
        for (String g : List.of("projectile", "shadow", "light")) {
            for (int rank = 0; rank < VrilBalance.MAX_MASTERY; rank++) d.addMasteryChoice(id(g), Mastery.Choice.STRENGTH);
            d.setSpellLevel(id(g), SpellLevels.MAX_LEVEL);
        }
        // Six ranks of a fifth and two glyphs at +27%.
        assertEquals(1 + 6 * 0.2F + 2 * 0.27F, Mastery.growth(d, id("projectile"), id("shadow"), 1F, true), 1e-4);
        float bolt = 8 * 1.75F * Mastery.growth(d, id("projectile"), id("shadow"), 1F, true) + SpellLevels.SHADOW_DAMAGE;
        assertEquals(40.4F, bolt, 0.05F);
        // The deepest corruption with The Embrace adds its own share, 0.7 of the base.
        assertEquals(3.44F, Mastery.growth(d, id("projectile"), id("shadow"), VrilBalance.embraceStrength(3), true), 1e-4);
        // One bonus alone is worth what it always was.
        VrilData fresh = new VrilData();
        assertEquals(1F, Mastery.growth(fresh, id("projectile"), id("shadow"), 1F, true), 1e-6);
        assertEquals(1.35F, Mastery.growth(fresh, id("projectile"), id("shadow"), 1.35F, true), 1e-5);
        fresh.addMasteryChoice(id("shadow"), Mastery.Choice.STRENGTH);
        assertEquals(1.2F, Mastery.growth(fresh, id("projectile"), id("shadow"), 1F, true), 1e-5);
        // Healing, wards and lights still multiply them.
        assertEquals(Math.pow(1.2, 6) * 1.27 * 1.27, Mastery.growth(d, id("projectile"), id("light"), 1F, false), 1e-3);
    }

    @Test void everySpellThatHurtsAddsItsBonusesUp() {
        for (String effect : GlyphEffects.DAMAGE) assertTrue(GlyphEffects.damages(effect, false), effect);
        for (String effect : List.of("dawn", "edge")) assertTrue(GlyphEffects.damages(effect, false), effect);
        for (String effect : List.of("heal", "restore", "ward", "light", "cleanse", "shadowsight", "barrier")) {
            assertFalse(GlyphEffects.damages(effect, false), effect);
        }
        // Inverted, Heal and Restore wound, and Drain gives.
        for (String effect : List.of("heal", "restore", "shadow")) assertTrue(GlyphEffects.damages(effect, true), effect);
        assertFalse(GlyphEffects.damages("drain", true));
    }

    @Test void genericMasteryStrengthensSpeedsThenCheapens() {
        assertTrue(Mastery.GENERIC_STRENGTH > 1F);
        assertTrue(Mastery.GENERIC_COOLDOWN < 1F);
        assertTrue(Mastery.GENERIC_COST < 1F);
        assertFalse(Spells.MASTERED_FORMS.contains("cone"));
        assertTrue(Spells.MASTERED_FORMS.containsAll(List.of("self", "projectile", "touch", "ring")));
    }

    @Test void windcutSharpensWithSpeedUpToItsCap() {
        assertEquals(0F, GlyphEffects.windcutBonus(0.0), 1.0E-6);
        assertEquals(GlyphEffects.WINDCUT_PER_SPEED, GlyphEffects.windcutBonus(1.0), 1.0E-6);
        assertEquals(GlyphEffects.WINDCUT_MAX_BONUS, GlyphEffects.windcutBonus(10.0), 1.0E-6);
        assertEquals(GlyphEffects.WINDCUT_MAX_BONUS_LEVELLED,
                GlyphEffects.windcutBonus(10.0, GlyphEffects.WINDCUT_MAX_BONUS_LEVELLED), 1.0E-6, "Windcut 5 raises the cap");
    }

    @Test void shadowstepLevelsLengthenIt() {
        assertEquals(20, SpellLevels.shadowstepTicks(0, 1F), "1 s");
        assertEquals(40, SpellLevels.shadowstepTicks(2, 1F), "2 s at level 5");
        assertEquals(50, SpellLevels.shadowstepTicks(3, 1F), "2.5 s at level 10");
        assertEquals(0, SpellLevels.shadowstepRank(null));
        assertTrue(GlyphEffects.SELF_ONLY.contains("shadowstep"));
    }

    @Test void shadowsightIsALastingHollowGift() {
        assertTrue(Spells.EFFECTS.contains("shadowsight"));
        assertTrue(GlyphOrder.HOLLOW.contains("shadowsight"));
        assertTrue(GlyphEffects.LASTING.contains("shadowsight"), "Duration lengthens it");
        assertFalse(GlyphEffects.SELF_ONLY.contains("shadowsight"), "it can be shared by Touch or Ring");
        assertEquals(GlyphEffects.Nature.BENEFICIAL, GlyphEffects.nature("shadowsight", false));
        assertEquals(0.06F, SpellLevels.shadowsightIntensity(1), 1e-6, "only a little at level 1");
        assertEquals(0.35F, SpellLevels.shadowsightIntensity(10), 1e-6, "35 percent at level 10");
        assertEquals(0.06F + 0.29F * 16F / 81F, SpellLevels.shadowsightIntensity(5), 1e-6);
        assertTrue(SpellLevels.shadowsightIntensity(9) < 0.06F + 0.29F * 8F / 9F);
        for (int l = 2; l <= 10; l++) {
            assertTrue(SpellLevels.shadowsightIntensity(l) > SpellLevels.shadowsightIntensity(l - 1), "every level sees further");
        }
    }

    @Test void homewardIsAnInstantWayfarerSelfSpell() {
        assertTrue(Spells.EFFECTS.contains("homeward"));
        assertTrue(GlyphOrder.WAYFARER.contains("homeward"));
        assertTrue(GlyphEffects.SELF_ONLY.contains("homeward"));
        assertTrue(GlyphEffects.MOVEMENT.contains("homeward"), "Delay never applies to it");
        assertTrue(Mastery.NO_STRENGTH.contains("homeward"), "no Strength upgrade for a teleport");
        VrilData d = new VrilData();
        assertEquals(1F, SpellLevels.cooldownFactor(d, "homeward"));
        d.setSpellLevel(id("homeward"), 5);
        assertEquals(0.5F, SpellLevels.cooldownFactor(d, "homeward"), "Homeward 5 halves the cooldown");
        assertEquals(1F, SpellLevels.cooldownFactor(d, "recall"));
    }

    @Test void ilsasShrineMarkIsSavedAndCleared() {
        VrilData d = new VrilData();
        assertEquals(VrilData.NO_SHRINE_MARK, d.shrineMark());
        long pos = net.minecraft.core.BlockPos.asLong(120, 98, -340);
        d.setShrineMark(pos, true);
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(
                net.minecraft.util.ProblemReporter.DISCARDING);
        d.serialize(output);
        VrilData saved = new VrilData();
        saved.deserialize(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, RegistryAccess.EMPTY, output.buildResult()));
        assertEquals(pos, saved.shrineMark());
        assertTrue(saved.shrineMarkFound());
        saved.setShrineMark(VrilData.NO_SHRINE_MARK, true);
        assertFalse(saved.shrineMarkFound(), "no mark is never found");
        d.reset();
        assertEquals(VrilData.NO_SHRINE_MARK, d.shrineMark());
    }
}
