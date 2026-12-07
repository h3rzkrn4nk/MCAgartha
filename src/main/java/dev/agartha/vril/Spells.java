package dev.agartha.vril;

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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * Server-side Vril casting (design §6, §15.6). The client only sends glyph ids
 * ({@link dev.agartha.network.PrepareSpellPayload}); everything is validated here.
 *
 * <p>Forms and effects are implemented by glyph id path: forms {@code self} and
 * {@code projectile}; effects {@code light}, {@code heal}, {@code ward}, {@code shadow} and
 * {@code drain}, and the Wayfarer's {@code dash}, {@code glide}, {@code satchel} and
 * {@code steed} (Self only). A glyph registered by data without an implementation is refused,
 * never cast.
 */
public final class Spells {
    public static final Set<String> FORMS = Set.of("self", "projectile");
    public static final Set<String> EFFECTS = Set.of("light", "heal", "ward", "shadow", "drain",
            "dash", "glide", "satchel", "steed");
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

    private static Optional<Registry<Glyph>> glyphs(ServerLevel level) {
        return level.registryAccess().registry(VrilRegistries.GLYPH);
    }

    private static List<SpellGrammar.Entry> resolve(Registry<Glyph> registry, List<ResourceLocation> ids) {
        List<SpellGrammar.Entry> entries = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) entries.add(new SpellGrammar.Entry(id, registry.get(id)));
        return entries;
    }

    /** Whether Java implements this form/effect pair. */
    static boolean implemented(ResourceLocation form, ResourceLocation effect) {
        return FORMS.contains(form.getPath()) && EFFECTS.contains(effect.getPath());
    }

    // ---- Preparing ----

    /** Stores a drawn spell as the player's prepared spell, after validating it. */
    public static void prepare(ServerPlayer player, List<ResourceLocation> ids) {
        if (!valid(player, ids)) return;
        data(player).prepare(ids);
        sync(player);
        player.displayClientMessage(Component.translatable("message.agartha.spell.prepared", spellName(ids)), true);
    }

    /** Saves a spell to one of the glyph wheel's slots (0-based); an empty spell clears the slot. Only
     *  within {@link VrilBalance#SHRINE_SAVE_RADIUS} of a kindled Wayshrine. */
    public static void saveSlot(ServerPlayer player, int slot, List<ResourceLocation> ids) {
        if (slot < 0 || slot >= VrilData.SPELL_SLOTS) return;
        // Spells are inscribed (or wiped) only at a kindled Wayshrine; binding a saved one works anywhere.
        if (!VrilField.nearKindledShrine(player.serverLevel(), player.blockPosition(), VrilBalance.SHRINE_SAVE_RADIUS)) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.save_needs_shrine"), true);
            return;
        }
        if (!ids.isEmpty() && !valid(player, ids)) return;
        data(player).setSlot(slot, ids);
        sync(player);
        player.displayClientMessage(ids.isEmpty()
                ? Component.translatable("message.agartha.spell.slot_cleared", slot + 1)
                : Component.translatable("message.agartha.spell.saved", slot + 1, spellName(ids)), true);
    }

    /** Whether {@code ids} is a spell the player can bind; if not, tells them why. */
    private static boolean valid(ServerPlayer player, List<ResourceLocation> ids) {
        Optional<Registry<Glyph>> registry = glyphs(player.serverLevel());
        if (registry.isEmpty()) return false;
        List<SpellGrammar.Entry> entries = resolve(registry.get(), ids);
        SpellGrammar.Problem problem = SpellGrammar.check(entries, data(player).glyphs());
        if (problem == SpellGrammar.Problem.NONE && !implemented(ids.get(0), ids.get(1))) {
            problem = SpellGrammar.Problem.DOES_NOT_BIND;
        }
        if (problem != SpellGrammar.Problem.NONE) {
            player.displayClientMessage(Component.translatable(
                    "message.agartha.spell.invalid." + problem.name().toLowerCase(java.util.Locale.ROOT)), true);
            return false;
        }
        return true;
    }

    /** "Self · Light · Power": the spell's glyph names. */
    public static Component spellName(List<ResourceLocation> ids) {
        Component name = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) name = name.copy().append(" · ");
            name = name.copy().append(Component.translatable(glyphKey(ids.get(i))));
        }
        return name;
    }

    public static String glyphKey(ResourceLocation id) {
        return "glyph." + id.getNamespace() + "." + id.getPath();
    }

    // ---- Casting ----

    /** Casts the player's prepared spell with a focus. Returns whether a spell went off. */
    public static boolean cast(ServerPlayer player) {
        VrilData data = data(player);
        if (data.prepared().isEmpty()) {
            player.displayClientMessage(Component.translatable(data.awakened(VrilPath.NONE)
                    ? "message.agartha.spell.none_prepared" : "message.agartha.spell.unawakened"), true);
            return false;
        }
        return cast(player, data.prepared());
    }

    /**
     * Quick cast: casts saved spell {@code slot} (0-based) with the focus in either hand, without
     * changing the bound spell. Wears the focus like a normal cast. Returns whether it went off.
     */
    public static boolean quickCast(ServerPlayer player, int slot) {
        if (slot < 0 || slot >= VrilData.SPELL_SLOTS) return false;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE)) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.unawakened"), true);
            return false;
        }
        net.minecraft.world.InteractionHand hand = player.getMainHandItem().is(AgarthaMagic.VRIL_FOCUS)
                ? net.minecraft.world.InteractionHand.MAIN_HAND
                : player.getOffhandItem().is(AgarthaMagic.VRIL_FOCUS) ? net.minecraft.world.InteractionHand.OFF_HAND : null;
        if (hand == null) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.needs_focus"), true);
            return false;
        }
        List<ResourceLocation> ids = data.slot(slot);
        if (ids.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.slot_empty", slot + 1), true);
            return false;
        }
        if (!cast(player, ids)) return false;
        player.swing(hand, true);
        if (!dev.agartha.boss.DreamEncounterManager.inDream(player))
            player.getItemInHand(hand).hurtAndBreak(VrilBalance.STAFF_CAST_WEAR, player, LivingEntity.getSlotForHand(hand));
        return true;
    }

    /** Casts {@code ids} (a spell the player knows) with a focus. Returns whether it went off. */
    private static boolean cast(ServerPlayer player, List<ResourceLocation> ids) {
        if (!dev.agartha.boss.DreamEncounterManager.canCastSpell(player, ids)) return false;
        ServerLevel level = player.serverLevel();
        VrilData data = data(player);
        long now = level.getGameTime();
        // Casting Steed while a steed is out only sends it away: no Vril, no cooldown.
        if (ids.size() >= 2 && ids.get(1).getPath().equals("steed") && ids.get(1).getNamespace().equals(dev.agartha.Agartha.MOD_ID)
                && dev.agartha.entity.VrilSteed.dismissAll(level, player) > 0) {
            return true;
        }
        if (ids.size() >= 2 && now < data.cooldownUntil(ids.get(1))) return false;
        Optional<Registry<Glyph>> registry = glyphs(level);
        if (registry.isEmpty()) return false;
        List<SpellGrammar.Entry> entries = resolve(registry.get(), ids);
        SpellGrammar.Problem problem = SpellGrammar.check(entries, data.glyphs());
        if (problem != SpellGrammar.Problem.NONE || !implemented(ids.get(0), ids.get(1))) {
            player.displayClientMessage(Component.translatable("message.agartha.spell.unbound"), true);
            return false;
        }
        List<Glyph> spell = entries.stream().map(SpellGrammar.Entry::glyph).toList();
        for (Glyph g : spell) {
            if (g.path() != VrilPath.NONE && data.tier(g.path()) < g.tier()) {
                player.displayClientMessage(Component.translatable("message.agartha.spell.tier_locked"), true);
                return false;
            }
        }
        // Glyphs that want a strong field (Power) still work outside one, at a higher cost.
        boolean free = player.getAbilities().instabuild || dev.agartha.boss.DreamEncounterManager.inDream(player);
        float cost = SpellGrammar.cost(spell, VrilField.strength(level, player.blockPosition()));
        // Short of Vril, the spell draws the rest from the caster's own self: each missing point
        // becomes corruption, and what corruption can no longer hold (at its cap) is paid in health.
        float overdraw = free ? 0F : Math.max(0F, cost - data.vril());
        if (!free) {
            data.setVril(data.vril() - (cost - overdraw));
            if (overdraw > 0F) {
                VrilBalance.Overdraw paid = VrilBalance.overdraw(overdraw, data.corruption());
                data.addCorruption(paid.corruption());
                level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS,
                        1.0F, 0.7F);
                if (paid.damage() > 0F) {
                    player.hurt(level.damageSources().magic(), paid.damage());
                    player.displayClientMessage(Component.translatable("message.agartha.spell.overdraw_damage",
                            Math.round(overdraw)), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.agartha.spell.overdraw",
                            Math.round(overdraw)), true);
                }
            }
        }
        float magnitude = SpellGrammar.magnitude(spell);
        String form = ids.get(0).getPath();
        String effect = ids.get(1).getPath();
        if (form.equals("projectile")) {
            SpellBolt bolt = new SpellBolt(level, player, effect, magnitude);
            bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0F, 1.6F, 0F);
            level.addFreshEntity(bolt);
        } else {
            applySelf(level, player, effect, magnitude);
        }
        if (!free) {
            float corruption = SpellGrammar.corruption(spell);
            if (VrilBalance.strained(data.vril(), data.maxVril())) corruption += VrilBalance.STRAIN_CORRUPTION;
            data.addCorruption(corruption);
        }
        data.setCooldownUntil(ids.get(1), now + SpellGrammar.cooldown(spell));
        sync(player);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                effect.equals("shadow") || effect.equals("drain") ? SoundEvents.EVOKER_CAST_SPELL
                        : SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.7F, 1.2F + level.getRandom().nextFloat() * 0.2F);
        return true;
    }

    private static void applySelf(ServerLevel level, ServerPlayer player, String effect, float magnitude) {
        switch (effect) {
            case "light" -> {
                // One Lantern Glow per caster: a recast replaces the old light.
                level.getEntitiesOfClass(VrilLight.class, player.getBoundingBox().inflate(16.0),
                        light -> light.follows(player.getUUID())).forEach(Entity::discard);
                int duration = seconds(magnitude);
                level.addFreshEntity(VrilLight.following(level, player, duration));
                // Replaced, not extended: a recast's glow lasts as long as its new light.
                player.removeEffect(AgarthaMagic.LANTERN_GLOW);
                player.addEffect(new MobEffectInstance(AgarthaMagic.LANTERN_GLOW, duration, 0, false, false, true));
            }
            case "heal" -> heal(player, magnitude);
            case "dash" -> dash(player, magnitude);
            case "glide" -> {
                int duration = seconds(magnitude);
                player.removeEffect(AgarthaMagic.GLIDE);
                player.addEffect(new MobEffectInstance(AgarthaMagic.GLIDE, duration, 0, false, false, true));
            }
            case "satchel" -> Satchel.open(player);
            case "steed" -> dev.agartha.entity.VrilSteed.summon(level, player);
            case "ward" -> {
                int duration = seconds(magnitude);
                for (LivingEntity ally : level.getEntitiesOfClass(LivingEntity.class,
                        player.getBoundingBox().inflate(WARD_RING_RADIUS), e -> e == player || isAlly(player, e))) {
                    ward(ally, duration);
                }
            }
            default -> { }
        }
        level.sendParticles(particleFor(effect), player.getX(), player.getY() + 1.0, player.getZ(),
                16, 0.4, 0.6, 0.4, 0.02);
    }

    /** A spell bolt's payload reaching {@code target} (null when it hit a block or expired). */
    public static void applyBolt(ServerLevel level, Entity bolt, @Nullable LivingEntity owner, String effect,
            float magnitude, @Nullable LivingEntity target, Vec3 at) {
        switch (effect) {
            case "light" -> level.addFreshEntity(VrilLight.fixed(level, at, seconds(magnitude)));
            case "heal" -> { if (target != null) heal(target, magnitude); }
            case "ward" -> { if (target != null) ward(target, seconds(magnitude)); }
            case "shadow" -> {
                if (target != null) target.hurt(level.damageSources().indirectMagic(bolt, owner), magnitude);
            }
            case "drain" -> {
                if (target != null) {
                    float before = target.getHealth();
                    target.hurt(level.damageSources().indirectMagic(bolt, owner), magnitude);
                    float dealt = Math.max(0F, before - target.getHealth());
                    if (owner != null && dealt > 0F) owner.heal(dealt);
                }
            }
            default -> { }
        }
        level.sendParticles(particleFor(effect), at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.02);
    }

    /** Air-dash: launches the caster where they look, on the ground or in the air. The launch
     *  replaces most of their current motion and forgives the fall so far. */
    private static void dash(ServerPlayer player, float magnitude) {
        double speed = Math.min(magnitude, VrilBalance.DASH_MAX_SPEED);
        Vec3 look = player.getLookAngle();
        double rise = Math.clamp(look.y * speed, -VrilBalance.DASH_MAX_RISE * 0.5, VrilBalance.DASH_MAX_RISE);
        // A dash along the ground still lifts a little, so it clears a step instead of scraping.
        if (player.onGround()) rise = Math.max(rise, 0.3);
        Vec3 horizontal = new Vec3(look.x, 0, look.z);
        horizontal = horizontal.lengthSqr() < 1.0E-6 ? Vec3.ZERO : horizontal.normalize().scale(speed);
        player.setDeltaMovement(player.getDeltaMovement().scale(0.2).add(horizontal.x, rise, horizontal.z));
        player.hurtMarked = true; // sends the new motion to the client, which moves the player
        player.resetFallDistance();
    }

    /** Heals {@code amount} health over time: Mending heals 1 per {@link VrilEffects.Mending#INTERVAL} ticks. */
    private static void heal(LivingEntity target, float amount) {
        int interval = VrilEffects.Mending.INTERVAL;
        int ticks = Math.max(interval, Math.round(amount * interval));
        target.addEffect(new MobEffectInstance(AgarthaMagic.MENDING, ticks, 0));
    }

    private static void ward(LivingEntity target, int duration) {
        target.addEffect(new MobEffectInstance(AgarthaMagic.WARD, duration, 0));
    }

    /** Other players count as allies unless teams set them apart; tamed animals if the caster owns them. */
    private static boolean isAlly(ServerPlayer caster, LivingEntity entity) {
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
            case "ward", "dash", "glide", "steed" -> AgarthaMagic.SPELL_WARD.get();
            case "satchel" -> AgarthaMagic.SPELL_LIGHT.get();
            default -> AgarthaMagic.SPELL_SHADOW.get();
        };
    }

    // ---- Learning ----

    /** Teaches every glyph the player now qualifies for and reports the new ones. */
    public static void grantUnlocked(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.serverLevel());
        if (registry.isEmpty()) return;
        VrilData data = data(player);
        for (Holder.Reference<Glyph> holder : registry.get().holders().toList()) {
            Glyph g = holder.value();
            boolean qualifies = switch (g.learnedFrom()) {
                case AWAKENING -> data.awakened(VrilPath.NONE);
                case SHRINE -> false; // taught one at a time at a kindled Wayshrine (learnAtShrine)
                case LEYLINE_NODE -> data.visitedNodeCount() > 0 && data.awakened(VrilPath.NONE);
            };
            ResourceLocation id = holder.key().location();
            if (qualifies && data.learn(id)) {
                player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                        Component.translatable(glyphKey(id))));
            }
        }
        sync(player);
    }

    /** Awakens a Path (first time only), with its message and glyphs. */
    public static void awaken(ServerPlayer player, VrilPath path) {
        VrilData data = data(player);
        if (data.awakened(path)) return;
        data.awaken(path);
        player.sendSystemMessage(Component.translatable("message.agartha.path.awakened." + path.getSerializedName()));
        dev.agartha.quest.QuestEvents.pathAwakened(player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.6F, 0.7F);
        grantUnlocked(player);
    }

    /** Adds attunement (spent on Path tiers at a Wayshrine). */
    public static void attune(ServerPlayer player, int amount) {
        if (amount <= 0) return;
        VrilData data = data(player);
        data.addAttunement(amount);
        player.displayClientMessage(Component.translatable("message.agartha.attunement.gained", amount, data.attunement()), true);
        grantUnlocked(player);
    }

    /** The Kindling of the Wayshrine at {@code shrine} completed for this caster: attune, and count
     *  the shrine toward the chapter 3 quest. (Paths are awakened in the shrine's dialog.) */
    static void onKindling(ServerPlayer player, int attunement, ServerLevel level, net.minecraft.core.BlockPos shrine) {
        VrilData data = data(player);
        data.recordKindling();
        boolean newShrine = data.recordKindledShrine(level.dimension().location(), shrine.asLong());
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

    /** Raises an awakened Path one tier, paying its attunement and experience levels. */
    public static boolean levelUp(ServerPlayer player, VrilPath path) {
        VrilData data = data(player);
        int next = data.tier(path) + 1;
        if (path == VrilPath.NONE || !data.awakened(path) || next > VrilBalance.MAX_TIER) return false;
        int attunement = VrilBalance.tierUpAttunement(next), levels = VrilBalance.tierUpLevels(next);
        boolean free = player.getAbilities().instabuild;
        if (!free && (data.availableAttunement() < attunement || player.experienceLevel < levels)) {
            player.displayClientMessage(Component.translatable("message.agartha.path.tier.cannot_afford"), true);
            return false;
        }
        if (!free) {
            data.spendAttunement(attunement);
            player.giveExperienceLevels(-levels);
        }
        data.setTier(path, next);
        data.setWidenings(data.widenings() + VrilBalance.LEVEL_UP_FREE_WIDENINGS);
        player.sendSystemMessage(Component.translatable("message.agartha.path.tier." + path.getSerializedName(), next));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.8F, 1.1F);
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
            player.displayClientMessage(Component.translatable("message.agartha.vril.widen.cannot_afford", cost), true);
            return false;
        }
        data.setWidenings(data.widenings() + 1);
        player.sendSystemMessage(Component.translatable("message.agartha.vril.widened", VrilBalance.formatVril(data.maxVril())));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS,
                0.8F, 0.8F);
        sync(player);
        return true;
    }

    /** The glyphs a Wayshrine could teach this player: unlearned shrine glyphs of their awakened Paths. */
    public static List<ResourceLocation> shrineGlyphs(Registry<Glyph> registry, VrilData data) {
        return shrineGlyphs(asMap(registry), data);
    }

    private static Map<ResourceLocation, Glyph> asMap(Registry<Glyph> registry) {
        Map<ResourceLocation, Glyph> map = new java.util.HashMap<>();
        registry.holders().forEach(h -> map.put(h.key().location(), h.value()));
        return map;
    }

    public static List<ResourceLocation> shrineGlyphs(Map<ResourceLocation, Glyph> glyphs, VrilData data) {
        List<ResourceLocation> pool = new java.util.ArrayList<>();
        for (Map.Entry<ResourceLocation, Glyph> holder : glyphs.entrySet()) {
            Glyph g = holder.getValue();
            ResourceLocation id = holder.getKey();
            // Pathless shrine glyphs (the Forms) are open to anyone with a Path awakened.
            if (g.learnedFrom() == Glyph.Source.SHRINE && data.awakened(g.path())
                    && !data.glyphs().contains(id)) {
                pool.add(id);
            }
        }
        pool.sort(null);
        return pool;
    }

    /**
     * The glyphs the next lesson draws from. Players start with no glyphs, so the first lessons
     * build a first castable spell: a Form that binds with an Effect of the player's Paths, then
     * an Effect castable now that binds with a Form they know. After that, any of
     * {@link #shrineGlyphs}.
     */
    public static List<ResourceLocation> lessonPool(Registry<Glyph> registry, VrilData data) {
        return lessonPool(asMap(registry), data);
    }

    public static List<ResourceLocation> lessonPool(Map<ResourceLocation, Glyph> glyphs, VrilData data) {
        List<ResourceLocation> pool = shrineGlyphs(glyphs, data);
        java.util.function.Function<ResourceLocation, Glyph> glyph = glyphs::get;
        // Effects of the player's Paths castable at their tiers now, known or not.
        List<Map.Entry<ResourceLocation, Glyph>> castable = glyphs.entrySet().stream()
                .filter(e -> e.getValue().kind() == Glyph.Kind.EFFECT && data.awakened(e.getValue().path())
                        && data.tier(e.getValue().path()) >= e.getValue().tier())
                .toList();
        List<ResourceLocation> knownForms = data.glyphs().stream()
                .filter(id -> glyph.apply(id) != null && glyph.apply(id).kind() == Glyph.Kind.FORM).toList();
        List<ResourceLocation> step;
        if (knownForms.isEmpty()) {
            step = pool.stream().filter(id -> glyph.apply(id).kind() == Glyph.Kind.FORM
                    && castable.stream().anyMatch(e -> binds(e.getValue(), id))).toList();
        } else if (castable.stream().noneMatch(e -> data.glyphs().contains(e.getKey())
                && knownForms.stream().anyMatch(f -> binds(e.getValue(), f)))) {
            step = pool.stream().filter(id -> castable.stream().anyMatch(e -> e.getKey().equals(id)
                    && knownForms.stream().anyMatch(f -> binds(e.getValue(), f)))).toList();
        } else {
            step = List.of();
        }
        return step.isEmpty() ? pool : step;
    }

    private static boolean binds(Glyph effect, ResourceLocation form) {
        return effect.forms().isEmpty() || effect.forms().contains(form);
    }

    /** Teaches one random glyph from {@link #lessonPool}; returns it, or null if there is none. */
    /**
     * A Vael glyph scroll (found at Wayshrine sites, given by Elder Ilsa): one lesson from the same
     * pool a kindled Wayshrine teaches from, free of attunement. Unreadable before any Path is
     * awake. Returns the glyph learned, or null (and says why).
     */
    public static @Nullable ResourceLocation learnFromScroll(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.serverLevel());
        if (registry.isEmpty()) return null;
        VrilData data = data(player);
        if (!data.awakened(VrilPath.NONE)) {
            player.displayClientMessage(Component.translatable("message.agartha.glyph_scroll.unreadable"), true);
            return null;
        }
        List<ResourceLocation> pool = lessonPool(registry.get(), data);
        if (pool.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.glyph_scroll.nothing"), true);
            return null;
        }
        ResourceLocation id = pool.get(player.getRandom().nextInt(pool.size()));
        data.learn(id);
        player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                Component.translatable(glyphKey(id))));
        sync(player);
        return id;
    }

    public static @Nullable ResourceLocation learnAtShrine(ServerPlayer player) {
        Optional<Registry<Glyph>> registry = glyphs(player.serverLevel());
        if (registry.isEmpty()) return null;
        VrilData data = data(player);
        List<ResourceLocation> pool = lessonPool(registry.get(), data);
        if (pool.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.agartha.wayshrine.nothing_to_learn"), true);
            return null;
        }
        if (!player.getAbilities().instabuild && !data.spendAttunement(VrilBalance.LESSON_ATTUNEMENT)) {
            player.displayClientMessage(Component.translatable("message.agartha.wayshrine.lesson.cannot_afford",
                    VrilBalance.LESSON_ATTUNEMENT), true);
            return null;
        }
        ResourceLocation id = pool.get(player.getRandom().nextInt(pool.size()));
        data.learn(id);
        player.sendSystemMessage(Component.translatable("message.agartha.glyph.learned",
                Component.translatable(glyphKey(id))));
        sync(player);
        return id;
    }
}
