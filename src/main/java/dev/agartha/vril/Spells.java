package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.item.VrilFocusItem;

import dev.agartha.effect.VrilEffects;

import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.entity.SpellBolt;
import dev.agartha.entity.VrilLight;
import dev.agartha.registry.AgarthaMagic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Server-side Vril casting (design §6, §15.6). The client only sends glyph ids
 * ({@link dev.agartha.network.PrepareSpellPayload}); everything is validated here.
 *
 * <p>Forms and effects are implemented by glyph id path: forms {@code self},
 * {@code projectile}, {@code touch} and {@code ring}; effects {@code light}, {@code heal}, {@code ward}, {@code shadow} and
 * {@code drain}, and the Wayfarer's {@code dash}, {@code glide}, {@code satchel} and
 * {@code steed} (Self only). A glyph registered by data without an implementation is refused,
 * never cast.
 */
public final class Spells {
    public static final Set<String> FORMS = Set.of("self", "projectile", "touch", "ring", "cone", "beam", "rune");
    public static final Set<String> EFFECTS = Set.of("light", "heal", "ward", "shadow", "drain",
            "dash", "glide", "satchel", "steed",
            // Phase 6 (GlyphEffects)
            "restore", "grow", "barrier", "cleanse", "bless", "last_light", "dawn",
            "devour", "fear", "silence", "blast", "hollow_step", "thrall", "void_collapse", "shadowsight",
            "stride", "push", "waterstride", "hover", "recall", "homeward", "rift",
            "sense", "mark", "remembrance", "reveal", "far_eye", "gate", "dispel", "truesight", "hindsight",
            "edge", "frost", "ember", "tidebreath", "slumber",
            // Every Path's damage Effect, and the Hollow's Shadowstep
            "radiance", "windcut", "truestrike", "shadowstep");
    /** Forms with their own Mastery perks ({@link Mastery}); the rest use the generic ranks. */
    static final Set<String> MASTERED_FORMS = Set.of("self", "projectile", "touch", "ring");
    /** Ward reaches allies within this many blocks of a self-cast. */
    private static final double WARD_RING_RADIUS = 4.0;

    private Spells() {
    }

    public static VrilData data(Player player) {
        return player.getData(AgarthaAttachments.VRIL);
    }

    public static void sync(ServerPlayer player) {
        player.syncData(AgarthaAttachments.VRIL);
    }

    static Optional<Registry<Glyph>> glyphs(ServerLevel level) {
        return level.registryAccess().lookup(VrilRegistries.GLYPH);
    }

    private static List<SpellGrammar.Entry> resolve(Registry<Glyph> registry, List<Identifier> ids) {
        List<SpellGrammar.Entry> entries = new ArrayList<>(ids.size());
        for (Identifier id : ids) entries.add(new SpellGrammar.Entry(id, registry.getValue(id)));
        return entries;
    }

    /** Whether every Modifier in {@code ids} (Form, Effect, then Modifiers) changes something about the spell. */
    public static boolean modifiersApply(List<Identifier> ids) {
        if (ids.size() < 2) return true;
        for (int i = 2; i < ids.size(); i++) {
            if (!GlyphEffects.modifierApplies(ids.get(0).getPath(), ids.get(1).getPath(), ids.get(i).getPath())) {
                return false;
            }
        }
        return true;
    }

    /** Whether Java implements this form/effect pair. */
    static boolean implemented(Identifier form, Identifier effect) {
        return FORMS.contains(form.getPath()) && EFFECTS.contains(effect.getPath());
    }

    // ---- Preparing ----

    /** Stores a drawn spell as the prepared spell of the held focus (a Spiritwood Staff's when none
     *  is held), after validating it. */
    public static void prepare(ServerPlayer player, List<Identifier> ids) {
        if (!valid(player, ids)) return;
        data(player).prepare(VrilFocusItem.slotKind(player), ids);
        sync(player);
        player.sendOverlayMessage(Component.translatable("message.agartha.spell.prepared", spellName(ids)));
    }

    /** Saves a spell to one of the held focus's slots (0-based; a Spiritwood Staff's when none is
     *  held); an empty spell clears the slot. Only within {@link VrilBalance#SHRINE_SAVE_RADIUS} of a kindled Wayshrine. */
    public static void saveSlot(ServerPlayer player, int slot, List<Identifier> ids) {
        if (slot < 0 || slot >= VrilData.SPELL_SLOTS) return;
        // Spells are inscribed (or wiped) only at a kindled Wayshrine; binding a saved one works anywhere.
        if (!canInscribe(player)) return;
        if (!ids.isEmpty() && !valid(player, ids)) return;
        VrilFocusItem.Kind focus = VrilFocusItem.slotKind(player);
        data(player).setSlot(focus, slot, ids);
        sync(player);
        Component focusName = Component.translatable(focus.nameKey());
        player.sendOverlayMessage(ids.isEmpty()
                ? Component.translatable("message.agartha.spell.slot_cleared_focus", focusName, slot + 1)
                : Component.translatable("message.agartha.spell.saved_focus", focusName, slot + 1, spellName(ids)));
    }

    private static boolean canInscribe(ServerPlayer player) {
        if (VrilField.nearLitShrine(player.level(), player.blockPosition(), VrilBalance.SHRINE_SAVE_RADIUS)) return true;
        player.sendOverlayMessage(Component.translatable("message.agartha.spell.save_needs_shrine"));
        return false;
    }

    /** Read the saved spells on the server and validate the whole selection before changing any slot. */
    public static void copySavedSpells(ServerPlayer player, VrilFocusItem.Kind source, VrilFocusItem.Kind target) {
        if (source != VrilFocusItem.slotKind(player) || !canInscribe(player)) return;
        if (target == VrilFocusItem.Kind.GAUNTLET && !dev.agartha.item.VrilGauntletItem.owned(player)) return;
        VrilData data = data(player);
        List<Integer> slots = data.copyableSlots(source, target);
        if (slots.isEmpty()) return;
        for (int slot : slots) {
            if (!valid(player, data.slot(source, slot))) return;
        }
        data.copySavedSpells(source, target, slots);
        sync(player);
        player.sendOverlayMessage(Component.translatable("message.agartha.spell.copied",
                slots.size(), Component.translatable(target.nameKey())));
    }

    /** Whether {@code ids} is a spell the player can bind; if not, tells them why. */
    private static boolean valid(ServerPlayer player, List<Identifier> ids) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return false;
        List<SpellGrammar.Entry> entries = resolve(registry.get(), ids);
        SpellGrammar.Problem problem = SpellGrammar.check(entries, data(player).glyphs());
        if (problem == SpellGrammar.Problem.NONE && !implemented(ids.get(0), ids.get(1))) {
            problem = SpellGrammar.Problem.DOES_NOT_BIND;
        }
        if (problem == SpellGrammar.Problem.NONE && !modifiersApply(ids)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.invalid.modifier_does_not_apply"));
            return false;
        }
        if (problem == SpellGrammar.Problem.NONE) {
            String refusal = dev.agartha.boss.DreamLessons.isLesson(dev.agartha.boss.DreamEncounterManager.runningStage(player))
                    && dev.agartha.boss.DreamEncounterManager.canCastSpell(player, ids)
                    ? null : refusal(data(player), entries.stream().map(SpellGrammar.Entry::glyph).toList());
            if (refusal != null) {
                player.sendOverlayMessage(Component.translatable(refusal));
                return false;
            }
        }
        if (problem != SpellGrammar.Problem.NONE) {
            player.sendOverlayMessage(Component.translatable(
                    "message.agartha.spell.invalid." + problem.name().toLowerCase(java.util.Locale.ROOT)));
            return false;
        }
        return true;
    }

    /** Whether a learned glyph can be used now: its Path is active (quieted Paths are sealed) and
     *  at the glyph's tier. Forms, Modifiers and Pathless Effects need any active Path. */
    public static boolean usable(VrilData data, Glyph glyph) {
        if (glyph.path() == VrilPath.NONE) {
            // Pathless glyphs with a tier (Edge) need some active Path at that tier.
            return data.active(VrilPath.NONE) && (glyph.tier() == 0
                    || data.activePaths().stream().mapToInt(data::tier).max().orElse(0) >= glyph.tier());
        }
        return data.active(glyph.path()) && data.tier(glyph.path()) >= glyph.tier();
    }

    /** The message key refusing {@code spell}, or null if every glyph is usable now. */
    static @Nullable String refusal(VrilData data, List<Glyph> spell) {
        for (Glyph g : spell) {
            if (g.path() != VrilPath.NONE && data.quieted(g.path())) return "message.agartha.spell.sealed";
        }
        for (Glyph g : spell) {
            if (!usable(data, g)) return "message.agartha.spell.tier_locked";
        }
        return null;
    }

    /** "Self · Light · Power": the spell's glyph names. */
    public static Component spellName(List<Identifier> ids) {
        Component name = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) name = name.copy().append(" · ");
            name = name.copy().append(Component.translatable(glyphKey(ids.get(i))));
        }
        return name;
    }

    public static String glyphKey(Identifier id) {
        return "glyph." + id.getNamespace() + "." + id.getPath();
    }

    // ---- Casting ----

    /** Casts the prepared spell of a Spiritwood Staff (saves predating per-focus prepared spells).
     *  Returns whether a spell went off. */
    public static boolean cast(ServerPlayer player) {
        return cast(player, VrilFocusItem.Kind.STAFF, ItemStack.EMPTY);
    }

    /** Casts the prepared spell of {@code focus} (each focus kind and set of active Paths keeps its
     *  own), after validating it. {@code stack} is the focus itself, for its enchantments. */
    public static boolean cast(ServerPlayer player, VrilFocusItem.Kind focus, ItemStack stack) {
        VrilData data = data(player);
        List<Identifier> prepared = data.prepared(focus);
        if (prepared.isEmpty()) {
            player.sendOverlayMessage(Component.translatable(data.awakened(VrilPath.NONE)
                    ? "message.agartha.spell.none_prepared" : "message.agartha.spell.unawakened"));
            return false;
        }
        return cast(player, prepared, focus, stack);
    }

    /** The Vril Gauntlet: casts loadout spell {@code slot} (0-based) with the Gauntlet equipped in
     *  either hand or a Curios slot. Wears the Gauntlet like a cast wears a focus. */
    public static boolean castGauntlet(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= VrilBalance.GAUNTLET_LOADOUT) return false;
        dev.agartha.item.VrilGauntletItem.Worn gauntlet = dev.agartha.item.VrilGauntletItem.worn(player);
        if (gauntlet == null) {
            player.sendOverlayMessage(Component.translatable("message.agartha.gauntlet.not_worn"));
            return false;
        }
        List<Identifier> ids = data(player).gauntletSpell(slot);
        if (ids.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.gauntlet.empty", slot + 1));
            return false;
        }
        if (!cast(player, ids, VrilFocusItem.Kind.GAUNTLET, gauntlet.stack())) return false;
        player.swing(gauntlet.hand() != null ? gauntlet.hand() : net.minecraft.world.InteractionHand.OFF_HAND, true);
        if (!dev.agartha.boss.DreamEncounterManager.inDream(player))
            dev.agartha.item.VrilGauntletItem.wear(player, gauntlet, VrilBalance.STAFF_CAST_WEAR);
        return true;
    }

    /** The focus the cast now under way is made with (read by {@link BeamChannels#start}). */
    private static VrilFocusItem.Kind castingWith = VrilFocusItem.Kind.STAFF;

    static VrilFocusItem.Kind castingWith() {
        return castingWith;
    }

    /**
     * Quick cast: casts saved spell {@code slot} (0-based) with the focus in either hand, without
     * changing the bound spell. Wears the focus like a normal cast. Returns whether it went off.
     */
    public static boolean quickCast(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= VrilData.SPELL_SLOTS) return false;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE) && !dev.agartha.boss.DreamLessons.castsWithoutFocus(player)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.unawakened"));
            return false;
        }
        net.minecraft.world.InteractionHand hand = player.getMainHandItem().is(AgarthaMagic.VRIL_FOCUS)
                ? net.minecraft.world.InteractionHand.MAIN_HAND
                : player.getOffhandItem().is(AgarthaMagic.VRIL_FOCUS) ? net.minecraft.world.InteractionHand.OFF_HAND : null;
        // A lesson dream lends its spells to quick cast, focus or none.
        boolean lesson = hand == null && dev.agartha.boss.DreamLessons.castsWithoutFocus(player);
        // No focus in either hand but a Vril Gauntlet equipped (a hand or Curios): the first three
        // quick-cast keys (saved spells 2-4) cast its loadout.
        if (hand == null && !lesson && slot >= 1 && slot - 1 < VrilBalance.GAUNTLET_LOADOUT
                && dev.agartha.item.VrilGauntletItem.worn(player) != null) {
            return castGauntlet(player, slot - 1);
        }
        if (hand == null && !lesson) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.needs_focus"));
            return false;
        }
        // Each focus kind has its own saved spells; a lesson dream casts without one, from the staff's.
        VrilFocusItem.Kind focus = lesson ? VrilFocusItem.Kind.STAFF : VrilFocusItem.kindOf(player.getItemInHand(hand));
        if (focus == null || focus == VrilFocusItem.Kind.GAUNTLET) focus = VrilFocusItem.Kind.STAFF;
        List<Identifier> ids = data.slot(focus, slot);
        if (ids.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.slot_empty", slot + 1));
            return false;
        }
        if (lesson) return cast(player, ids, VrilFocusItem.Kind.STAFF, ItemStack.EMPTY);
        if (!cast(player, ids, focus, player.getItemInHand(hand))) return false;
        player.swing(hand, true);
        if (!dev.agartha.boss.DreamEncounterManager.inDream(player))
            player.getItemInHand(hand).hurtAndBreak(VrilBalance.STAFF_CAST_WEAR, player, hand);
        return true;
    }

    /** Casts {@code ids} (a spell the player knows) with a focus. Returns whether it went off. */
    private static boolean cast(ServerPlayer player, List<Identifier> ids, VrilFocusItem.Kind focus, ItemStack stack) {
        if (!dev.agartha.boss.DreamEncounterManager.canCastSpell(player, ids)) return false;
        ServerLevel level = player.level();
        VrilData data = data(player);
        long now = level.getGameTime();
        // Casting Steed while a steed is out only sends it away: no Vril, no cooldown.
        if (ids.size() >= 2 && ids.get(1).getPath().equals("steed") && ids.get(1).getNamespace().equals(dev.agartha.Agartha.MOD_ID)
                && dev.agartha.entity.VrilSteed.dismissAll(level, player) > 0) {
            return true;
        }
        // Casting Shadowstep while it lasts ends it early: no Vril, no cooldown.
        if (ids.size() >= 2 && ids.get(1).getPath().equals("shadowstep") && ids.get(1).getNamespace().equals(dev.agartha.Agartha.MOD_ID)
                && player.hasEffect(AgarthaMagic.SHADOWSTEP)) {
            player.removeEffect(AgarthaMagic.SHADOWSTEP);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, player.getX(), player.getY() + 1, player.getZ(),
                    16, 0.3, 0.5, 0.3, 0.02);
            return true;
        }
        // The Hollowed burn-out: no magic at all until it passes, not even by overdrawing.
        if (data.burntOut() && !player.getAbilities().instabuild) {
            long left = Math.max(0L, data.burnoutUntil() - now);
            player.sendOverlayMessage(Component.translatable("message.agartha.burnout.cast", (left + 1199) / 1200));
            return false;
        }
        Optional<Registry<Glyph>> registry = glyphs(level);
        if (registry.isEmpty()) return false;
        List<SpellGrammar.Entry> entries = resolve(registry.get(), ids);
        // Dash 10 keeps a second charge: a cast on cooldown may spend it instead.
        boolean spare = false;
        boolean cooling = ids.size() >= 2 && now < data.cooldownUntil(ids.get(1));
        // The focus's signature (FocusSignatures): Overcast and Reflex let a cooling spell through.
        FocusSignatures.Plan signature = FocusSignatures.plan(data.signature(), focus, ids.get(0).getPath(), cooling, now);
        if (cooling && !signature.overcast() && !signature.reflex()) {
            if (!SpellLevels.spareCharge(data, ids.get(1), now,
                    SpellGrammar.cooldown(entries.stream().map(SpellGrammar.Entry::glyph).toList()))) {
                return false;
            }
            spare = true;
        }
        SpellGrammar.Problem problem = SpellGrammar.check(entries, data.glyphs());
        if (problem != SpellGrammar.Problem.NONE || !implemented(ids.get(0), ids.get(1))) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.unbound"));
            return false;
        }
        if (!modifiersApply(ids)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.invalid.modifier_does_not_apply"));
            return false;
        }
        // Each focus holds so many Modifiers (Focuses and Items.md); the Gauntlet casts no Beams or Runes.
        int modifierCount = ids.size() - 2;
        if (modifierCount > focus.slots()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.spell.focus_slots", focus.slots()));
            return false;
        }
        if (!focus.supportsForm(ids.getFirst().getPath())) {
            player.sendOverlayMessage(Component.translatable("message.agartha.gauntlet.form"));
            return false;
        }
        List<Glyph> spell = entries.stream().map(SpellGrammar.Entry::glyph).toList();
        String refusal = dev.agartha.boss.DreamLessons.isLesson(dev.agartha.boss.DreamEncounterManager.runningStage(player))
                ? null : refusal(data, spell);
        if (refusal != null) {
            player.sendOverlayMessage(Component.translatable(refusal));
            return false;
        }
        // Glyphs that want a strong field (Power) still work outside one, at a higher cost.
        // Dream trials are free; the Guardian fight costs less than the waking world.
        float dreamFactor = dev.agartha.boss.DreamEncounterManager.spellCostFactor(player);
        boolean free = player.getAbilities().instabuild || dreamFactor == 0F;
        String form = ids.get(0).getPath();
        String effect = ids.get(1).getPath();
        int mods = SpellCast.modsOf(ids.subList(2, ids.size()));
        float field = VrilField.strength(level, player.blockPosition());
        // Touch and Rune need something within reach, Rift a line, and so on: refused before anything is spent.
        // Hindsight 10: casting while sneaking marks the moment to return to; free, and no cooldown.
        if (effect.equals(Hindsight.GLYPH) && Hindsight.marks(player)) {
            Hindsight.mark(player);
            return true;
        }
        String why = GlyphEffects.refusal(player, form, effect, mods, field);
        if (why != null) {
            player.sendOverlayMessage(Component.translatable(why));
            return false;
        }
        float cost = SpellLevels.cost(data, form, effect, SpellGrammar.cost(spell, field));
        cost *= Mastery.cost(data, ids.get(0), ids.get(1));
        // Corruption: Hollow casts get cheaper as it deepens, Keeper casts dearer (Corruption.md).
        VrilPath effectPath = spell.get(1).path();
        // The Embrace (Hollow 5): the corruption discount goes one stage deeper.
        boolean embrace = effectPath == VrilPath.HOLLOW && data.activeTier(VrilPath.HOLLOW) >= 5;
        cost *= embrace ? VrilBalance.embraceCost(data.stage()) : VrilBalance.corruptionCost(effectPath, data.stage());
        if (data.active(VrilPath.HOLLOW)) cost *= VrilBalance.hollowStrain(data.corruption());
        cost *= dreamFactor;
        // Faction standing: the Effect's Path's faction makes it cheaper or dearer.
        cost *= Standing.costFactor(data, effectPath);
        if (effectPath == VrilPath.HOLLOW && HollowItems.charmWorn(player)) cost *= VrilBalance.CHARM_HOLLOW_COST;
        if (dev.agartha.item.VaelSet.MOONGLASS.worn(player)) cost *= dev.agartha.item.VaelSet.SPELL_COST;
        // The focus's role: its best Forms are cheaper or stronger, the Gauntlet's casts dearer.
        cost *= focus.costFactor(form) * signature.cost();
        // Gatewright (Seeker 4).
        if (effect.equals("gate") && data.activeTier(VrilPath.SEEKER) >= 4) cost *= VrilBalance.GATEWRIGHT_COST;
        // Leyline: cheaper the stronger the line underfoot.
        if ((mods & SpellCast.MOD_LEYLINE) != 0) cost *= 1F - 0.6F * field;
        // A Beam pays for its first pulse here and the rest while it channels.
        if (form.equals("beam")) cost *= BeamChannels.PULSE_COST;
        // Short of Vril, the spell draws the rest from the caster's own self: each missing point
        // becomes corruption, and what corruption can no longer hold (at its cap) is paid in health.
        float overdraw = free ? 0F : Math.max(0F, cost - data.vril());
        if (!free) {
            data.setVril(data.vril() - (cost - overdraw));
            if (overdraw > 0F) {
                // Hollow tolerance (Hollow 4): each missing point corrupts a little less.
                VrilBalance.Overdraw paid = VrilBalance.overdraw(overdraw, data.corruption(), data.active(VrilPath.HOLLOW),
                        data.activeTier(VrilPath.HOLLOW) >= 4 ? VrilBalance.HOLLOW_TOLERANCE_OVERDRAW
                                : VrilBalance.OVERDRAW_CORRUPTION_PER_VRIL);
                data.addCorruption(paid.corruption());
                level.playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.blood"), SoundSource.PLAYERS,
                        1.0F, 1F);
                if (paid.damage() > 0F) {
                    player.hurtServer(level, level.damageSources().magic(), paid.damage());
                    player.sendOverlayMessage(Component.translatable("message.agartha.spell.overdraw_damage",
                            Math.round(overdraw)));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.agartha.spell.overdraw",
                            Math.round(overdraw)));
                }
            }
        }
        // The caster's lasting bonuses: Mastery, the levels of the Form and the Effect, and corruption on Hollow Effects.
        float corrupted = embrace ? VrilBalance.embraceStrength(data.stage()) : VrilBalance.corruptionStrength(effectPath, data.stage());
        float magnitude = SpellGrammar.magnitude(spell) * Mastery.growth(data, ids.get(0), ids.get(1), corrupted,
                GlyphEffects.damages(effect, (mods & SpellCast.MOD_INVERT) != 0));
        if ((mods & SpellCast.MOD_LEYLINE) != 0 && field >= 0.9F) magnitude *= 1.25F;
        magnitude *= focus.strengthFactor(form) * signature.strength();
        magnitude *= VrilBalance.resonance(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(AgarthaMagic.RESONANCE).map(e -> EnchantmentHelper.getItemEnchantmentLevel(e, stack)).orElse(0));
        magnitude = dev.agartha.boss.DreamLessons.magnitude(player, effect, magnitude);
        SpellCast sc = new SpellCast(level, player, player.getUUID(), form, effect, magnitude, mods);
        castBurst(level, player, effect);
        // A travel spell can move the caster to another level during delivery.
        float pitch = 0.95F + level.getRandom().nextFloat() * 0.1F;
        if (sc.inverted()) pitch *= GlyphEffects.nature(effect, true) == GlyphEffects.Nature.HARMFUL ? 0.8F : 1.2F;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), AgarthaSounds.cast(effect),
                SoundSource.PLAYERS, 0.7F, pitch);
        castingWith = focus;
        if (sc.has(SpellCast.MOD_DELAY) && !form.equals("projectile") && !form.equals("beam")
                && !GlyphEffects.SELF_ONLY.contains(effect)) {
            // Delay: the spell goes off three seconds later (a Projectile delays where it lands).
            level.sendParticles(particleFor(effect), player.getX(), player.getY() + 1, player.getZ(), 28, 0.3, 0.5, 0.3, 0);
            SpellScheduler.after(level, 60, () -> GlyphEffects.deliver(sc));
        } else {
            GlyphEffects.deliver(sc);
        }
        if (form.equals("beam")) BeamChannels.price(player, free ? 0F : cost);
        if (sc.has(SpellCast.MOD_ECHO) && !form.equals("beam") && !GlyphEffects.SELF_ONLY.contains(effect)) {
            // Echo: the spell repeats a second later at half strength, for free.
            SpellScheduler.after(level, sc.has(SpellCast.MOD_DELAY) ? 80 : 20,
                    () -> GlyphEffects.deliver(sc.withMagnitude(sc.magnitude() * 0.5F)));
        }
        if (!free) {
            float corruption = SpellGrammar.corruption(spell) * SpellLevels.corruptionFactor(data, effect);
            if (effectPath == VrilPath.HOLLOW) corruption *= VrilBalance.HOLLOW_CORRUPTION_FACTOR
                    * VrilBalance.hollowTierCorruption(data.activeTier(VrilPath.HOLLOW));
            // Hollow Calm (Communion at a fed altar): Hollow casts corrupt half as much for a while.
            if (effectPath == VrilPath.HOLLOW && data.hollowCalmUntil() > now) corruption *= VrilBalance.HOLLOW_CALM_FACTOR;
            // The Bone Focus's second Modifier slot is paid in corruption.
            if (focus == VrilFocusItem.Kind.BONE && modifierCount >= 2) corruption += VrilBalance.BONE_FOCUS_CORRUPTION;
            if (signature.overcast()) corruption += VrilBalance.OVERCAST_CORRUPTION;
            if (sc.inverted()) corruption += 0.01F;
            if (VrilBalance.strained(data.vril(), data.maxVril()) && !SpellLevels.forgiveStrain(data, form, now)) {
                corruption += VrilBalance.STRAIN_CORRUPTION;
            }
            data.addCorruption(corruption);
        }
        // Recall sets its own cooldown when it carries the caster home (GlyphEffects); the Steed
        // has none, so it can be called again as soon as it fades.
        if (!spare && !effect.equals("recall") && !effect.equals("steed")) {
            float cooldown = SpellGrammar.cooldown(spell);
            if (sc.has(SpellCast.MOD_FOCUS)) cooldown *= 0.75F;
            if (sc.has(SpellCast.MOD_QUICKEN)) cooldown *= 0.5F;
            cooldown *= Mastery.cooldown(data, ids.get(0), ids.get(1)) * SpellLevels.cooldownFactor(data, effect);
            cooldown = dev.agartha.boss.DreamLessons.cooldown(player, form, effect, cooldown);
            if (effect.equals("shadowsight")) {
                cooldown = Math.max(cooldown, GlyphEffects.shadowsightDuration(sc, player) + 100);
            }
            data.setCooldownUntil(ids.get(1), now + Math.max(VrilBalance.MIN_CAST_COOLDOWN, Math.round(cooldown)));
        }
        if (effectPath == VrilPath.HOLLOW && !free) Standing.onHollowCast(player);
        FocusSignatures.commit(data.signature(), focus, form, signature, now);
        if (signature.overcast()) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(),
                    10, 0.3, 0.5, 0.3, 0.02);
        }
        sync(player);
        return true;
    }

    static void applySelf(ServerLevel level, ServerPlayer player, String effect, float magnitude) {
        switch (effect) {
            case "light" -> {
                // One Lantern Glow per caster: a recast replaces the old light.
                level.getEntitiesOfClass(VrilLight.class, player.getBoundingBox().inflate(16.0),
                        light -> light.follows(player.getUUID())).forEach(Entity::discard);
                // The Keeper's lesson dream holds the light to exactly its ten seconds.
                int duration = dev.agartha.boss.DreamLessons.keeperLesson(player) ? seconds(magnitude)
                        : SpellLevels.selfDuration(player, seconds(magnitude));
                VrilLight light = VrilLight.following(level, player, duration);
                light.setBright(SpellLevels.has(player, "light", SpellLevels.FIRST_SPECIAL));
                level.addFreshEntity(light);
                // Replaced, not extended: a recast's glow lasts as long as its new light.
                player.removeEffect(AgarthaMagic.LANTERN_GLOW);
                player.addEffect(new MobEffectInstance(AgarthaMagic.LANTERN_GLOW, duration, 0, false, false, true));
            }
            case "heal" -> heal(player, player, magnitude);
            case "dash" -> dash(level, player, magnitude);
            case "glide" -> {
                int duration = SpellLevels.selfDuration(player, seconds(magnitude));
                player.removeEffect(AgarthaMagic.GLIDE);
                player.addEffect(new MobEffectInstance(AgarthaMagic.GLIDE, duration, SpellLevels.glideAmplifier(player),
                        // Ambient marks the one Glide that works in a dream: the Wayfarer lesson's.
                        dev.agartha.boss.DreamLessons.wayfarerLesson(player), false, true));
            }
            case "satchel" -> Satchel.open(player);
            case "steed" -> {
                dev.agartha.entity.VrilSteed.summon(level, player);
                // Riding the Tiger: the first time the Binding's tiger answers the call.
                if (data(player).steedForm() == RitualResults.CAT && player.getVehicle() instanceof dev.agartha.entity.VrilSteed)
                    dev.agartha.quest.QuestEvents.QUEST.get().trigger(player, RIDING_THE_TIGER, 1);
            }
            case "ward" -> {
                int duration = seconds(magnitude);
                for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class,
                        player.getBoundingBox().inflate(WARD_RING_RADIUS), e -> e == player || isAlly(player, e))) {
                    ward(player, ally, ally == player ? SpellLevels.selfDuration(player, duration) : duration);
                }
            }
            default -> { }
        }
        level.sendParticles(particleFor(effect), player.getX(), player.getY() + 1.0, player.getZ(),
                32, 0.4, 0.6, 0.4, 0.03);
        // A ring rising around the feet.
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2 / 16;
            level.sendParticles(particleFor(effect), player.getX() + Math.cos(a) * 0.7, player.getY() + 0.1,
                    player.getZ() + Math.sin(a) * 0.7, 0, 0, 0.12, 0, 1.0);
        }
    }

    /** Every cast that goes off: a spray of the effect's particles from the casting hand toward
     *  where the caster looks, and a few motes spiralling around the hand. */
    static void castBurst(ServerLevel level, ServerPlayer player, String effect) {
        Vec3 look = player.getLookAngle();
        Vec3 side = new Vec3(-look.z, 0, look.x);
        if (side.lengthSqr() > 1.0E-6) side = side.normalize();
        int arm = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1;
        Vec3 hand = player.getEyePosition().add(look.scale(0.7)).add(side.scale(0.35 * arm)).add(0, -0.35, 0);
        var particle = particleFor(effect);
        for (int i = 0; i < 14; i++) {
            // count 0: the offsets are a direction and the speed scales it.
            level.sendParticles(particle, hand.x, hand.y, hand.z, 0,
                    look.x + (level.getRandom().nextDouble() - 0.5) * 0.6, look.y + (level.getRandom().nextDouble() - 0.5) * 0.6,
                    look.z + (level.getRandom().nextDouble() - 0.5) * 0.6, 0.25);
        }
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10;
            level.sendParticles(particle, hand.x + Math.cos(a) * 0.25, hand.y + Math.sin(a) * 0.25, hand.z + Math.sin(a) * 0.25,
                    1, 0.02, 0.02, 0.02, 0.01);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, hand.x, hand.y, hand.z, 4, 0.1, 0.1, 0.1, 0.02);
    }

    /** A spell bolt's payload reaching {@code target} (null when it hit a block or expired). */
    public static void applyBolt(ServerLevel level, Entity bolt, @Nullable LivingEntity owner, String effect,
            float magnitude, @Nullable LivingEntity target, Vec3 at) {
        // A boss that can't be hurt right now isn't touched at all; the bolt lands as if it missed.
        if (target != null && target != owner && GlyphEffects.untouchable(target)) target = null;
        switch (effect) {
            case "light" -> {
                VrilLight light = VrilLight.fixed(level, at, seconds(magnitude));
                light.setBright(SpellLevels.has(owner, "light", SpellLevels.FIRST_SPECIAL));
                level.addFreshEntity(light);
                SpellLevels.lightBolt(level, bolt, owner, target);
            }
            case "heal" -> { if (target != null) heal(owner, target, magnitude); }
            case "ward" -> { if (target != null) ward(owner, target, seconds(magnitude)); }
            case "shadow" -> {
                if (target != null) {
                    SpellLevels.markShadowKill(owner, target);
                    target.hurtServer(level, level.damageSources().indirectMagic(bolt, owner),
                            SpellLevels.shadow(owner, target, magnitude));
                }
            }
            case "drain" -> {
                if (target != null) {
                    float before = target.getHealth();
                    target.hurtServer(level, level.damageSources().indirectMagic(bolt, owner), magnitude);
                    SpellLevels.drain(owner, target, Math.max(0F, before - target.getHealth()));
                }
            }
            default -> { }
        }
        level.sendParticles(particleFor(effect), at.x, at.y, at.z, 28, 0.3, 0.3, 0.3, 0.04);
    }

    /** Air-dash: launches the caster where they look, on the ground or in the air. The launch
     *  replaces most of their current motion and forgives the fall so far. */
    private static void dash(ServerLevel level, ServerPlayer player, float magnitude) {
        double speed = Math.min(magnitude, VrilBalance.DASH_MAX_SPEED);
        Vec3 look = player.getLookAngle();
        double maxRise = SpellLevels.dashRise(player);
        double rise = Math.clamp(look.y * speed, -VrilBalance.DASH_MAX_RISE * 0.5, maxRise);
        // A dash along the ground still lifts a little, so it clears a step instead of scraping.
        if (player.onGround()) rise = Math.max(rise, 0.3);
        Vec3 horizontal = new Vec3(look.x, 0, look.z);
        horizontal = horizontal.lengthSqr() < 1.0E-6 ? Vec3.ZERO : horizontal.normalize().scale(speed);
        player.setDeltaMovement(player.getDeltaMovement().scale(0.2).add(horizontal.x, rise, horizontal.z));
        player.hurtMarked = true; // sends the new motion to the client, which moves the player
        player.resetFallDistance();
        SpellLevels.dashShove(level, player, horizontal, speed * 4);
    }

    /** Heals {@code amount} health over time: Mending heals 1 per {@link VrilEffects.Mending#INTERVAL} ticks. */
    private static void heal(@Nullable LivingEntity caster, LivingEntity target, float amount) {
        if (caster == target && caster instanceof ServerPlayer p) amount *= VrilBalance.selfHealFactor(data(p).stage());
        int amplifier = SpellLevels.mendingAmplifier(caster);
        int interval = VrilEffects.Mending.INTERVAL >> amplifier;
        int ticks = Math.max(interval, Math.round(amount * interval));
        target.addEffect(new MobEffectInstance(AgarthaMagic.MENDING, ticks, amplifier));
        SpellLevels.afterHeal(caster, target);
    }

    private static void ward(@Nullable LivingEntity caster, LivingEntity target, int duration) {
        target.addEffect(new MobEffectInstance(AgarthaMagic.WARD, duration, SpellLevels.wardAmplifier(caster, target)));
    }

    /** Where a Touch lands: the living thing under the crosshair, or (for Light) the block face. */
    private record TouchHit(@Nullable LivingEntity target, Vec3 at) {}

    /** A plain Touch of a shipped Effect (GlyphEffects found what it reaches). */
    static void touchPlain(ServerLevel level, ServerPlayer player, String effect, float magnitude,
            @Nullable LivingEntity target, Vec3 at) {
        touch(level, player, effect, magnitude, new TouchHit(target, at));
    }

    /** Touch: the payload lands on what the caster reaches. Touch 10 shares half a beneficial
     *  Touch on an ally with the caster, and strengthens it. */
    private static void touch(ServerLevel level, ServerPlayer player, String effect, float magnitude, TouchHit hit) {
        float strength = magnitude * SpellLevels.touchStrength(player);
        applyBolt(level, player, player, effect, strength, hit.target(), hit.at());
        if (hit.target() != null && hit.target() != player && beneficial(effect) && !effect.equals("light")
                && isAlly(player, hit.target())
                && SpellLevels.has(player, "touch", SpellLevels.SECOND_SPECIAL)) {
            applyBolt(level, player, player, effect, strength * 0.5F, player, player.position());
        }
    }

    /**
     * Ring: a pulse around the caster. Beneficial Effects reach the caster and allies; harmful ones
     * every other living thing; Light leaves one light at the caster.
     */
    public static void ring(ServerLevel level, ServerPlayer player, String effect, float magnitude, double radius) {
        if (effect.equals("light")) {
            applyBolt(level, player, player, effect, magnitude, null, player.position().add(0, 1.2, 0));
        } else {
            boolean helps = beneficial(effect);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    player.getBoundingBox().inflate(radius),
                    e -> e.isAlive() && !e.isSpectator() && e.distanceTo(player) <= radius
                            && (helps ? e == player || isAlly(player, e) : e != player && !isAlly(player, e)))) {
                applyBolt(level, player, player, effect, magnitude, target, target.position().add(0, target.getBbHeight() / 2, 0));
            }
        }
        int points = Math.max(32, (int) Math.round(radius * 12));
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            level.sendParticles(particleFor(effect), player.getX() + Math.cos(a) * radius, player.getY() + 0.3,
                    player.getZ() + Math.sin(a) * radius, 2, 0.05, 0.15, 0.05, 0.01);
            // A second, inner ring sweeping outward.
            level.sendParticles(particleFor(effect), player.getX() + Math.cos(a) * 0.8, player.getY() + 0.5,
                    player.getZ() + Math.sin(a) * 0.8, 0, Math.cos(a), 0.05, Math.sin(a), 0.3);
        }
    }

    /** Effects that help what they reach (Ring includes the caster; Touch II shares them). */
    static boolean beneficial(String effect) {
        return effect.equals("heal") || effect.equals("ward") || effect.equals("light");
    }

    /** Effects that hurt what they hit: a mastered Projectile pierces with these. */
    static boolean harmful(String effect) {
        return effect.equals("shadow") || effect.equals("drain");
    }

    /** Other players count as allies unless teams set them apart; tamed animals if the caster owns them. */
    /** Quest event (and hidden advancement) for the first cast of Steed with the tiger form bound. */
    public static final String RIDING_THE_TIGER = "riding_the_tiger";

    public static boolean isAlly(ServerPlayer caster, LivingEntity entity) {
        if (Thralls.ownedBy(entity, caster)) return true;
        if (entity instanceof Player other) {
            return !other.isSpectator() && (caster.getTeam() == null || caster.isAlliedTo(other));
        }
        return entity instanceof OwnableEntity owned && caster.equals(owned.getOwner());
    }

    private static int seconds(float magnitude) {
        return Math.max(20, Math.round(magnitude * 20F));
    }

    public static net.minecraft.core.particles.SimpleParticleType particleFor(String effect) {
        return switch (effect) {
            case "light" -> AgarthaMagic.SPELL_LIGHT.get();
            case "heal" -> AgarthaMagic.SPELL_HEAL.get();
            case "ward", "dash", "glide", "steed", "barrier", "stride", "push", "waterstride", "hover", "recall",
                    "homeward", "rift", "gate", "dispel", "tidebreath", "sense", "far_eye", "hindsight" -> AgarthaMagic.SPELL_WARD.get();
            case "satchel", "dawn", "last_light", "bless", "cleanse", "reveal", "mark", "remembrance", "truesight",
                    "ember", "edge", "radiance", "truestrike" -> AgarthaMagic.SPELL_LIGHT.get();
            case "windcut" -> AgarthaMagic.SPELL_WARD.get();
            case "restore", "grow", "frost", "slumber" -> AgarthaMagic.SPELL_HEAL.get();
            default -> AgarthaMagic.SPELL_SHADOW.get();
        };
    }

    // ---- Learning ----

    /** Teaches every glyph the player now qualifies for and reports the new ones. */
    public static void grantUnlocked(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return;
        VrilData data = data(player);
        for (Holder.Reference<Glyph> holder : registry.get().listElements().toList()) {
            Glyph g = holder.value();
            boolean qualifies = switch (g.learnedFrom()) {
                case AWAKENING -> data.awakened(VrilPath.NONE);
                case SHRINE -> false; // taught one at a time at a kindled Wayshrine (learnAtShrine)
                // The Leyline modifier at the third node visited (the first, for a Seeker).
                case LEYLINE_NODE -> data.awakened(VrilPath.NONE) && (data.visitedNodeCount() >= VrilBalance.SEEKER_NODES
                        || (data.awakened(VrilPath.SEEKER) && data.visitedNodeCount() >= 1));
                case RELIC -> false; // read from a Relic Tablet (learnRelic)
                // The chosen faction's Path glyph (Dawn, Void Collapse, Rift or Hindsight), once chosen.
                case FACTION -> dev.agartha.boss.DreamEncounterManager.progress(player)
                        .factionTierUnlocked(g.path().getSerializedName());
                case DREAM -> false; // taught by a lesson dream (dev.agartha.boss.DreamLessons)
                case DEED -> Deeds.done(data, holder.key().identifier().getPath());
            };
            Identifier id = holder.key().identifier();
            if (qualifies && data.learn(id)) {
                player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                        Component.translatable(glyphKey(id))));
            }
        }
        sync(player);
    }

    /** Awakens a Path (first time only), with its message and glyphs. Ignores the two-Path limit
     *  (the debug command); the shrine dialog uses {@link #awaken(ServerPlayer, VrilPath, VrilPath)}. */
    public static void awaken(ServerPlayer player, VrilPath path) {
        VrilData data = data(player);
        if (data.awakened(path)) return;
        // Debug and story awakenings still keep the two-Path limit: the lowest other Path goes quiet.
        if (path != VrilPath.NONE && !data.roomForPath()) {
            VrilPath lowest = null;
            for (VrilPath p : data.activePaths()) if (lowest == null || data.tier(p) < data.tier(lowest)) lowest = p;
            if (lowest != null) {
                data.quiet(lowest);
                endLasting(player, lowest);
            }
        }
        data.awaken(path);
        announceAwakening(player, path);
    }

    /**
     * Awakens {@code path} at a shrine. With two Paths already active, {@code quiet} names the one
     * to seal first; without room and without a valid {@code quiet}, nothing happens.
     */
    public static boolean awaken(ServerPlayer player, VrilPath path, VrilPath quiet) {
        return awaken(player, path, quiet, false);
    }

    /** As {@link #awaken(ServerPlayer, VrilPath, VrilPath)}; at the Debug Wayshrine ({@code debug})
     *  the Seeker needs no leyline nodes. */
    public static boolean awaken(ServerPlayer player, VrilPath path, VrilPath quiet, boolean debug) {
        VrilData data = data(player);
        if (path == VrilPath.NONE || data.awakened(path)) return false;
        if (path == VrilPath.SEEKER && !debug && !seekerReady(player, data)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.path.seeker_nodes",
                    VrilBalance.SEEKER_NODES, data.visitedNodeCount()));
            return false;
        }
        if (!makeRoom(player, quiet)) return false;
        data.awaken(path);
        announceAwakening(player, path);
        return true;
    }

    /** The Seeker Path wakes only for one who has walked the lines: {@link VrilBalance#SEEKER_NODES} nodes. */
    public static boolean seekerReady(Player player, VrilData data) {
        return player.getAbilities().instabuild || data.visitedNodeCount() >= VrilBalance.SEEKER_NODES;
    }

    /** Reopens a quieted Path, sealing {@code quiet} first when two are active. The caller puts
     *  the shrine to sleep: reopening costs that shrine's light. */
    public static boolean reopen(ServerPlayer player, VrilPath path, VrilPath quiet) {
        VrilData data = data(player);
        if (!data.quieted(path) || !makeRoom(player, quiet)) return false;
        data.reopen(path);
        player.sendSystemMessage(Component.translatable("message.agartha.path.reopened",
                Component.translatable("screen.agartha.wayshrine.path." + path.getSerializedName())));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.awaken"), SoundSource.PLAYERS,
                0.6F, 1F);
        sync(player);
        return true;
    }

    /** Makes an active Path the primary one; the caller puts the shrine to sleep. */
    public static boolean makePrimary(ServerPlayer player, VrilPath path) {
        VrilData data = data(player);
        if (data.primary() == path || !data.setPrimary(path)) return false;
        player.sendSystemMessage(Component.translatable("message.agartha.path.primary",
                Component.translatable("screen.agartha.wayshrine.path." + path.getSerializedName())));
        sync(player);
        return true;
    }

    /** Ensures there is room for another active Path, quieting {@code quiet} if needed. */
    private static boolean makeRoom(ServerPlayer player, VrilPath quiet) {
        VrilData data = data(player);
        if (data.roomForPath()) return true;
        if (quiet == VrilPath.NONE || !data.active(quiet)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.path.limit"));
            return false;
        }
        data.quiet(quiet);
        endLasting(player, quiet);
        player.sendSystemMessage(Component.translatable("message.agartha.path.quieted",
                Component.translatable("screen.agartha.wayshrine.path." + quiet.getSerializedName())));
        return true;
    }

    /** A quieted Path's lasting spells end at once: its glows, wards, glides and steeds. */
    public static void endLasting(ServerPlayer player, VrilPath path) {
        switch (path) {
            case KEEPER -> {
                player.removeEffect(AgarthaMagic.LANTERN_GLOW);
                player.removeEffect(AgarthaMagic.WARD);
                player.removeEffect(AgarthaMagic.MENDING);
                player.level().getEntitiesOfClass(VrilLight.class, player.getBoundingBox().inflate(16.0),
                        light -> light.follows(player.getUUID())).forEach(Entity::discard);
            }
            case WAYFARER -> {
                player.removeEffect(AgarthaMagic.GLIDE);
                dev.agartha.entity.VrilSteed.dismissAll(player.level(), player);
            }
            default -> { }
        }
    }

    private static void announceAwakening(ServerPlayer player, VrilPath path) {
        player.sendSystemMessage(Component.translatable("message.agartha.path.awakened." + path.getSerializedName()));
        dev.agartha.quest.QuestEvents.pathAwakened(player);
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.awaken"), SoundSource.PLAYERS,
                0.6F, 1F);
        grantUnlocked(player);
    }

    /** Adds attunement (spent on Path tiers at a Wayshrine). */
    public static void attune(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        VrilData data = data(player);
        data.addAttunement(amount);
        player.sendOverlayMessage(Component.translatable("message.agartha.attunement.gained", amount, data.attunement()));
        grantUnlocked(player);
    }

    /** The Kindling of the Wayshrine at {@code shrine} completed for this caster: attune, and count
     *  the shrine toward the chapter 3 quest. (Paths are awakened in the shrine's dialog.) */
    static void onKindling(ServerPlayer player, int attunement, ServerLevel level, net.minecraft.core.BlockPos shrine) {
        VrilData data = data(player);
        data.recordKindling();
        boolean newShrine = data.recordKindledShrine(level.dimension().identifier(), shrine.asLong());
        player.sendSystemMessage(Component.translatable("message.agartha.ritual.kindled"));
        // Chapter 3 asks for different Wayshrines: say whether this one counted, until it is done.
        int needed = dev.agartha.quest.Journal.SHRINES_FOR_THREE_FLAMES;
        int count = data.kindledShrineCount();
        if (newShrine && count <= needed) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.new_shrine", count, needed));
        } else if (!newShrine && count < needed) {
            player.sendSystemMessage(Component.translatable("message.agartha.ritual.same_shrine", count, needed));
        }
        attune(player, attunement);
        dev.agartha.quest.QuestEvents.wayshrineKindled(player, data.kindledShrineCount());
    }

    // ---- Wayshrine progression (the caller checks the player is at a kindled shrine) ----

    /** Why {@code path} can't go to tier {@code next} beyond its price, as a message key, or null.
     *  Tier 4 needs the Guardian of the Threshold beaten; tier 5 the faction choice for this Path. */
    public static @Nullable String tierGate(VrilData data, dev.agartha.boss.DreamProgress dream, VrilPath path, int next) {
        if (data.quieted(path)) return "message.agartha.path.tier.quieted";
        if (next == VrilBalance.GUARDIAN_TIER && !dream.guardianTierUnlocked()) return "message.agartha.path.tier.needs_guardian";
        if (next == VrilBalance.FACTION_TIER && !dream.factionTierUnlocked(path.getSerializedName())) return "message.agartha.path.tier.needs_faction";
        return null;
    }

    /** Raises an awakened Path one tier, paying its attunement and experience levels. */
    public static boolean levelUp(ServerPlayer player, VrilPath path) {
        VrilData data = data(player);
        int next = data.tier(path) + 1;
        if (path == VrilPath.NONE || !data.awakened(path) || next > VrilBalance.MAX_TIER) return false;
        String gate = tierGate(data, dev.agartha.boss.DreamEncounterManager.progress(player), path, next);
        if (gate != null && !player.getAbilities().instabuild) {
            player.sendOverlayMessage(Component.translatable(gate));
            return false;
        }
        int attunement = VrilBalance.tierUpAttunement(next), levels = VrilBalance.tierUpLevels(next);
        boolean free = player.getAbilities().instabuild;
        if (!free && (data.availableAttunement() < attunement || player.experienceLevel < levels)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.path.tier.cannot_afford"));
            return false;
        }
        if (!free) {
            data.spendAttunement(attunement);
            player.giveExperienceLevels(-levels);
        }
        data.setTier(path, next);
        data.setWidenings(data.widenings() + VrilBalance.LEVEL_UP_FREE_WIDENINGS);
        if (next >= 2) insight(player, VrilBalance.HIGH_TIER_INSIGHT);
        player.sendSystemMessage(Component.translatable("message.agartha.path.tier." + path.getSerializedName(), next));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.tier"), SoundSource.PLAYERS,
                0.8F, 1F);
        sync(player);
        return true;
    }

    /** Buys the next max-Vril widening with available attunement (rising price). Returns false
     *  if the player can't; the caller puts the shrine to sleep on success. */
    public static boolean widen(ServerPlayer player) {
        VrilData data = data(player);
        int cost = VrilBalance.wideningCost(data.widenings());
        if (!data.awakened(VrilPath.NONE)) return false;
        boolean free = player.getAbilities().instabuild;
        if (!free && !data.spendAttunement(cost)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.vril.widen.cannot_afford", cost));
            return false;
        }
        data.setWidenings(data.widenings() + 1);
        player.sendSystemMessage(Component.translatable("message.agartha.vril.widened", VrilBalance.formatVril(data.maxVril())));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.tier"), SoundSource.PLAYERS,
                0.8F, 0.85F);
        sync(player);
        return true;
    }

    /** The glyphs a Wayshrine could teach this player: unlearned shrine glyphs of their awakened Paths. */
    public static List<Identifier> shrineGlyphs(Registry<Glyph> registry, VrilData data) {
        return shrineGlyphs(asMap(registry), data);
    }

    /** The glyphs a shrine of {@code shrine} could teach (every shrine's for null). */
    public static List<Identifier> shrineGlyphs(Registry<Glyph> registry, VrilData data, @Nullable ShrineType shrine) {
        return shrineGlyphs(asMap(registry), data, shrine);
    }

    public static List<Identifier> lessonPool(Registry<Glyph> registry, VrilData data, @Nullable ShrineType shrine) {
        return lessonPool(asMap(registry), data, shrine);
    }

    private static Map<Identifier, Glyph> asMap(Registry<Glyph> registry) {
        Map<Identifier, Glyph> map = new java.util.HashMap<>();
        registry.listElements().forEach(h -> map.put(h.key().identifier(), h.value()));
        return map;
    }

    public static List<Identifier> shrineGlyphs(Map<Identifier, Glyph> glyphs, VrilData data) {
        return shrineGlyphs(glyphs, data, null);
    }

    /** The glyphs a shrine of {@code shrine} could teach this player; every shrine's for null
     *  (scrolls, and the {@code shrines.wayshrine_teaches_all} option). */
    public static List<Identifier> shrineGlyphs(Map<Identifier, Glyph> glyphs, VrilData data,
            @Nullable ShrineType shrine) {
        List<Identifier> pool = new java.util.ArrayList<>();
        for (Map.Entry<Identifier, Glyph> holder : glyphs.entrySet()) {
            Glyph g = holder.getValue();
            Identifier id = holder.getKey();
            // Pathless shrine glyphs (the Forms) are open to anyone with a Path awakened. A shrine only
            // teaches what the player's tiers already let them cast: a Path's higher glyphs wait for it.
            if (g.learnedFrom() == Glyph.Source.SHRINE && data.active(g.path()) && usable(data, g)
                    && !data.glyphs().contains(id) && (shrine == null ? !Glyph.NO_SHRINE.equals(g.shrine())
                            : g.taughtAt(shrine)) && standingAllows(data, id)) {
                pool.add(id);
            }
        }
        pool.sort(null);
        return pool;
    }

    /** What the creative-only Debug Wayshrine teaches: every glyph the player doesn't know, whatever
     *  its usual source (shrine, relic, dream, deed, faction, leyline), Path, tier or standing. */
    public static List<Identifier> debugGlyphs(Registry<Glyph> registry, VrilData data) {
        return debugGlyphs(asMap(registry), data);
    }

    public static List<Identifier> debugGlyphs(Map<Identifier, Glyph> glyphs, VrilData data) {
        List<Identifier> pool = new java.util.ArrayList<>();
        for (Identifier id : glyphs.keySet()) if (!data.glyphs().contains(id)) pool.add(id);
        pool.sort(null);
        return pool;
    }

    /** Glyphs a faction keeps until it trusts the player (Paths and Progression, "Faction standing"). */
    private static final Map<String, Map.Entry<Faction, Faction.Level>> STANDING_GATES = Map.of(
            "hollow_step", Map.entry(Faction.HOLLOWED, Faction.Level.TRUSTED),
            "hover", Map.entry(Faction.WAYFARERS, Faction.Level.NEUTRAL),
            "gate", Map.entry(Faction.SEEKERS, Faction.Level.TRUSTED),
            "cleanse", Map.entry(Faction.KEEPERS, Faction.Level.NEUTRAL));

    /** Whether this player's standing lets a shrine teach {@code id}. */
    public static boolean standingAllows(VrilData data, Identifier id) {
        var gate = STANDING_GATES.get(id.getPath());
        return gate == null || Standing.meets(data, gate.getKey(), gate.getValue());
    }

    /**
     * The glyphs the next lesson draws from. Players start with no glyphs, so the first lessons
     * build a first castable spell: a Form that binds with an Effect of the player's Paths, then
     * an Effect castable now that binds with a Form they know. After that, any of
     * {@link #shrineGlyphs}.
     */
    public static List<Identifier> lessonPool(Registry<Glyph> registry, VrilData data) {
        return lessonPool(asMap(registry), data);
    }

    public static List<Identifier> lessonPool(Map<Identifier, Glyph> glyphs, VrilData data) {
        return lessonPool(glyphs, data, null);
    }

    public static List<Identifier> lessonPool(Map<Identifier, Glyph> glyphs, VrilData data, @Nullable ShrineType shrine) {
        List<Identifier> pool = shrineGlyphs(glyphs, data, shrine);
        java.util.function.Function<Identifier, Glyph> glyph = glyphs::get;
        // Effects of the player's Paths castable at their tiers now, known or a shrine could teach
        // them (relic Effects aren't taught here, so they don't steer the first lessons).
        List<Map.Entry<Identifier, Glyph>> castable = glyphs.entrySet().stream()
                .filter(e -> e.getValue().kind() == Glyph.Kind.EFFECT && usable(data, e.getValue())
                        && (e.getValue().learnedFrom() == Glyph.Source.SHRINE || data.glyphs().contains(e.getKey())))
                .toList();
        List<Identifier> knownForms = data.glyphs().stream()
                .filter(id -> glyph.apply(id) != null && glyph.apply(id).kind() == Glyph.Kind.FORM).toList();
        List<Identifier> step;
        if (knownForms.isEmpty()) {
            step = pool.stream().filter(id -> glyph.apply(id).kind() == Glyph.Kind.FORM
                    && usable(data, glyph.apply(id)) && castable.stream().anyMatch(e -> binds(e.getValue(), id))).toList();
        } else if (castable.stream().noneMatch(e -> data.glyphs().contains(e.getKey())
                && knownForms.stream().anyMatch(f -> binds(e.getValue(), f)))) {
            step = pool.stream().filter(id -> castable.stream().anyMatch(e -> e.getKey().equals(id)
                    && knownForms.stream().anyMatch(f -> binds(e.getValue(), f)))).toList();
        } else if (data.active(VrilPath.KEEPER) && pool.contains(INVERT) && data.glyphs().stream().anyMatch(id ->
                glyph.apply(id) != null && glyph.apply(id).path() == VrilPath.KEEPER
                        && GlyphEffects.INVERTIBLE.contains(id.getPath()))) {
            // A Keeper learns Invert early, right after their first invertible Effect: Heal turns to Wither,
            // the Keeper's first way to hurt.
            step = List.of(INVERT);
        } else {
            step = List.of();
        }
        return step.isEmpty() ? pool : step;
    }

    private static final Identifier INVERT = Identifier.fromNamespaceAndPath(dev.agartha.Agartha.MOD_ID, "invert");

    private static boolean binds(Glyph effect, Identifier form) {
        return effect.forms().isEmpty() || effect.forms().contains(form);
    }

    /** Teaches one random glyph from {@link #lessonPool}; returns it, or null if there is none. */
    /**
     * A Vael glyph scroll (found at Wayshrine sites, given by Elder Ilsa): one lesson from the same
     * pool a kindled Wayshrine teaches from, free of attunement. Unreadable before any Path is
     * awake. Returns the glyph learned, or null (and says why).
     */
    public static @Nullable Identifier learnFromScroll(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return null;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.glyph_scroll.unreadable"));
            return null;
        }
        List<Identifier> pool = lessonPool(registry.get(), data);
        if (pool.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.glyph_scroll.nothing"));
            return null;
        }
        Identifier id = pool.get(player.getRandom().nextInt(pool.size()));
        data.learn(id);
        player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                Component.translatable(glyphKey(id))));
        sync(player);
        return id;
    }

    /** A Relic Tablet: one unlearned relic glyph at random. Returns it, or null (and says why). */
    public static @Nullable Identifier learnRelic(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return null;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.glyph_scroll.unreadable"));
            return null;
        }
        List<Identifier> pool = relicPool(asMap(registry.get()), data);
        if (pool.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.relic.nothing"));
            return null;
        }
        Identifier id = pool.get(player.getRandom().nextInt(pool.size()));
        data.learn(id);
        player.sendSystemMessage(Component.translatable("message.agartha.relic.learned",
                Component.translatable(glyphKey(id))));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.learn"), SoundSource.PLAYERS,
                0.8F, 1F);
        sync(player);
        return id;
    }

    /** A tablet that names {@code id}: teaches that glyph (any glyph, whatever its usual source). */
    public static @Nullable Identifier learnFromTablet(ServerPlayer player, Identifier id) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty() || registry.get().getValue(id) == null) return null;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.glyph_scroll.unreadable"));
            return null;
        }
        if (!data.learn(id)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.relic.known", Component.translatable(glyphKey(id))));
            return null;
        }
        player.sendSystemMessage(Component.translatable("message.agartha.relic.learned", Component.translatable(glyphKey(id))));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.learn"), SoundSource.PLAYERS,
                0.8F, 1F);
        sync(player);
        return id;
    }

    /** Unlearned relic glyphs, sorted. */
    public static List<Identifier> relicPool(Map<Identifier, Glyph> glyphs, VrilData data) {
        List<Identifier> pool = new java.util.ArrayList<>();
        for (Map.Entry<Identifier, Glyph> e : glyphs.entrySet()) {
            if (e.getValue().learnedFrom() == Glyph.Source.RELIC && !data.glyphs().contains(e.getKey())) pool.add(e.getKey());
        }
        pool.sort(null);
        return pool;
    }

    public static @Nullable Identifier learnAtShrine(ServerPlayer player) {
        return learnAtShrine(player, null);
    }

    /** What a lesson at a shrine of {@code shrine} costs this player: more at Distrusted standing. */
    public static int lessonPrice(VrilData data, @Nullable ShrineType shrine) {
        return shrine != null && Standing.level(data, shrine.faction()) == Faction.Level.DISTRUSTED
                ? VrilBalance.DISTRUSTED_LESSON_ATTUNEMENT : VrilBalance.LESSON_ATTUNEMENT;
    }

    /** A lesson at a lit shrine of {@code shrine} (null: any glyph a shrine teaches). */
    public static @Nullable Identifier learnAtShrine(ServerPlayer player, @Nullable ShrineType shrine) {
        return learnAtShrine(player, shrine, false);
    }

    /** A lesson at a lit shrine; {@code debug} (the Debug Wayshrine) draws from {@link #debugGlyphs}. */
    public static @Nullable Identifier learnAtShrine(ServerPlayer player, @Nullable ShrineType shrine, boolean debug) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return null;
        VrilData data = data(player);
        List<Identifier> pool = debug ? debugGlyphs(asMap(registry.get()), data) : lessonPool(asMap(registry.get()), data,
                shrine == null || dev.agartha.config.AgarthaConfig.wayshrineTeachesAll() ? null : shrine);
        if (pool.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.agartha.wayshrine.nothing_to_learn"));
            return null;
        }
        int price = lessonPrice(data, shrine);
        if (!player.getAbilities().instabuild && !data.spendAttunement(price)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.wayshrine.lesson.cannot_afford", price));
            return null;
        }
        Identifier id = pool.get(player.getRandom().nextInt(pool.size()));
        data.learn(id);
        player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                Component.translatable(glyphKey(id))));
        sync(player);
        return id;
    }

    // ---- Insight and glyph mastery ----

    /** Grants Insight, spent on glyph mastery at a lit shrine. */
    public static void insight(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        VrilData data = data(player);
        data.addInsight(amount);
        player.sendSystemMessage(Component.translatable("message.agartha.insight.gained", amount, data.availableInsight()));
        sync(player);
    }

    /** Why {@code glyph} can't rise to its next mastery rank, as a message key, or null if it can
     *  (price aside). Forms and Effects have ranks; Modifiers don't. */
    public static @Nullable String masteryGate(VrilData data, Identifier id, @Nullable Glyph glyph) {
        if (glyph == null || glyph.kind() == Glyph.Kind.MODIFIER) return "message.agartha.mastery.no_ranks";
        if (!data.glyphs().contains(id)) return "message.agartha.mastery.unknown";
        int next = data.mastery(id) + 1;
        if (next > VrilBalance.MAX_MASTERY) return "message.agartha.mastery.max";
        if (glyph.path() != VrilPath.NONE && data.quieted(glyph.path())) return "message.agartha.spell.sealed";
        int tier = glyph.path() == VrilPath.NONE
                ? data.activePaths().stream().mapToInt(data::tier).max().orElse(0)
                : data.tier(glyph.path());
        if (tier < VrilBalance.masteryTier(next)) return "message.agartha.mastery.needs_tier";
        return null;
    }

    /** Buys the next mastery rank of a known Form or Effect with Insight. */
    public static boolean buyMastery(ServerPlayer player, Identifier id, int choiceOrdinal) {
        Optional<Registry<Glyph>> registry = glyphs(player.level());
        if (registry.isEmpty()) return false;
        VrilData data = data(player);
        Glyph glyph = registry.get().getValue(id);
        Mastery.Choice[] options = Mastery.Choice.values();
        if (choiceOrdinal < 0 || choiceOrdinal >= options.length) return false;
        Mastery.Choice choice = options[choiceOrdinal];
        String gate = masteryGate(data, id, glyph);
        if (gate != null) {
            int rank = Math.min(VrilBalance.MAX_MASTERY, data.mastery(id) + 1);
            player.sendOverlayMessage(Component.translatable(gate, Component.translatable(glyphKey(id)),
                    VrilBalance.masteryTier(rank), Component.translatable("enchantment.level." + rank)));
            return false;
        }
        if (!Mastery.eligibleChoices(data, id, glyph).contains(choice)) {
            player.sendOverlayMessage(Component.translatable("message.agartha.mastery.choice_invalid"));
            return false;
        }
        int next = data.mastery(id) + 1;
        boolean free = player.getAbilities().instabuild;
        if (!free && !data.spendInsight(VrilBalance.masteryInsight(next))) {
            player.sendOverlayMessage(Component.translatable("message.agartha.mastery.cannot_afford",
                    VrilBalance.masteryInsight(next)));
            return false;
        }
        if (!data.addMasteryChoice(id, choice)) return false;
        player.sendSystemMessage(Component.translatable("message.agartha.mastery.raised",
            Component.translatable(glyphKey(id)), Component.translatable("enchantment.level." + next),
            Component.translatable("screen.agartha.wayshrine.mastery.choice." + choice.getSerializedName())));
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.learn"), SoundSource.PLAYERS,
                0.8F, 1F);
        sync(player);
        return true;
    }
}
