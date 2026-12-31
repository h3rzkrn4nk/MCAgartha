package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.crossing.AgarthaAttachments;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.neoforged.neoforge.common.util.TriState;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import javax.annotation.Nullable;

/**
 * Spell levels: every Form and Effect a player knows rises from level 1 to {@link #MAX_LEVEL}, bought
 * with experience levels at a kindled Wayshrine. Each level past the first makes the glyph
 * {@link #STRENGTH_PER_LEVEL} stronger; levels {@link #FIRST_SPECIAL} and {@link #SECOND_SPECIAL}
 * each unlock one of the glyph's special effects (named {@code glyph.agartha.<glyph>.special.5} and
 * {@code .special.10} in the language file, and listed in {@code docs/magic/Glyph Compendium.md}).
 *
 * <p>This class holds the level rules and the specials that the shipped glyphs had as Mastery
 * perks before; the specials of the other glyphs live where those glyphs act ({@link GlyphEffects},
 * {@link GlyphEvents}, the spell entities), each behind {@link #has}.
 */
public final class SpellLevels {
    public static final int MAX_LEVEL = 10;
    public static final int FIRST_SPECIAL = 5, SECOND_SPECIAL = 10;
    /** Strength added by each level past the first: level 10 is ×1.27. */
    public static final float STRENGTH_PER_LEVEL = 0.03F;

    private SpellLevels() {
    }

    // ---- Levels ----

    /** Experience levels it costs to raise a glyph to {@code next} (2 to 10): 54 for a glyph in all. */
    public static int xpCost(int next) {
        return Math.clamp(next, 2, MAX_LEVEL);
    }

    /** The strength multiplier of a glyph at {@code level}. */
    public static float strength(int level) {
        return 1F + STRENGTH_PER_LEVEL * (Math.clamp(level, 1, MAX_LEVEL) - 1);
    }

    public static ResourceLocation id(String glyph) {
        return Mastery.id(glyph);
    }

    /** {@code caster}'s level in the glyph {@code glyph} (a path such as "ward"); 1 for anything but a player. */
    public static int level(@Nullable Entity caster, String glyph) {
        if (!(caster instanceof Player player)) return 1;
        return player.getData(AgarthaAttachments.VRIL).spellLevel(id(glyph));
    }

    /** Whether {@code caster} has {@code glyph} at {@code level} or higher (a special's level). */
    public static boolean has(@Nullable Entity caster, String glyph, int level) {
        return level(caster, glyph) >= level;
    }

    public static boolean has(VrilData data, String glyph, int level) {
        return data.spellLevel(id(glyph)) >= level;
    }

    /** How many of the glyph's two specials {@code caster} has: 0, 1 (level 5) or 2 (level 10). */
    public static int specials(@Nullable Entity caster, String glyph) {
        int level = level(caster, glyph);
        return level >= SECOND_SPECIAL ? 2 : level >= FIRST_SPECIAL ? 1 : 0;
    }

    /** Why {@code glyph} can't rise a level now, as a message key, or null if it can (price aside). */
    public static @Nullable String gate(VrilData data, ResourceLocation id, @Nullable Glyph glyph) {
        if (glyph == null || glyph.kind() == Glyph.Kind.MODIFIER) return "message.agartha.spell_level.no_levels";
        if (!data.glyphs().contains(id)) return "message.agartha.spell_level.unknown";
        if (data.spellLevel(id) >= MAX_LEVEL) return "message.agartha.spell_level.max";
        if (glyph.path() != VrilPath.NONE && data.quieted(glyph.path())) return "message.agartha.spell.sealed";
        return null;
    }

    /** Raises a known Form or Effect one level, paid in experience levels. Returns whether it rose. */
    public static boolean buy(ServerPlayer player, ResourceLocation id) {
        Registry<Glyph> registry = Spells.glyphs(player.serverLevel()).orElse(null);
        if (registry == null) return false;
        VrilData data = Spells.data(player);
        Glyph glyph = registry.get(id);
        String gate = gate(data, id, glyph);
        if (gate != null) {
            player.displayClientMessage(Component.translatable(gate, Component.translatable(Spells.glyphKey(id))), true);
            return false;
        }
        int next = data.spellLevel(id) + 1;
        int cost = xpCost(next);
        boolean free = player.getAbilities().instabuild;
        if (!free && player.experienceLevel < cost) {
            player.displayClientMessage(Component.translatable("message.agartha.spell_level.cannot_afford", cost), true);
            return false;
        }
        if (!free) player.giveExperienceLevels(-cost);
        data.setSpellLevel(id, next);
        player.sendSystemMessage(Component.translatable("message.agartha.spell_level.raised",
                Component.translatable(Spells.glyphKey(id)), next));
        if (next == FIRST_SPECIAL || next == SECOND_SPECIAL) {
            player.sendSystemMessage(Component.translatable("message.agartha.spell_level.special",
                    Component.translatable(Spells.glyphKey(id) + ".special." + next)));
        }
        player.level().playSound(null, player.blockPosition(), AgarthaSounds.cue("spell.learn"), SoundSource.PLAYERS,
                0.8F, next == FIRST_SPECIAL || next == SECOND_SPECIAL ? 0.9F : 1.05F);
        Spells.sync(player);
        return true;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SpellLevels::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(SpellLevels::onEffectExpired);
        NeoForge.EVENT_BUS.addListener(SpellLevels::onDeath);
        NeoForge.EVENT_BUS.addListener(SpellLevels::onPickup);
        NeoForge.EVENT_BUS.addListener(SpellLevels::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SpellLevels::onServerTick);
    }

    // ---- Specials of the shipped Forms and Effects ----

    /** Self 10: the Form's cost drops by this much (from 2 to 1). */
    public static final float SELF_COST_CUT = 1F;
    /** Self 5: lasting Effects cast on yourself last this much longer. */
    public static final float SELF_DURATION = 1.25F;
    /** Self 10: how often a Self cast may skip the strain corruption. */
    public static final int SELF_STRAIN_COOLDOWN = 60 * 20;
    /** Projectile 5: flight time in ticks (the base is {@code SpellBolt.LIFETIME}). */
    public static final int PROJECTILE_LIFETIME = 45;
    /** Projectile 5: what a piercing harmful bolt keeps for its second target. */
    public static final float PIERCE_FACTOR = 0.6F;
    /** Projectile 10: the most a bolt turns toward its quarry in a tick, in degrees. */
    public static final float HOMING_DEGREES_PER_TICK = 8F;
    /** Projectile 10: how far ahead a bolt looks for something to curve toward, and how far off its
     *  heading (degrees) that may be. */
    public static final double HOMING_RANGE = 16;
    public static final double HOMING_CONE_DEGREES = 45;
    /** Light 5: invisible entities this close to a Lantern Glow are outlined. */
    public static final double LIGHT_REVEAL_RADIUS = 8;
    /** Light 10: a Light bolt's damage to undead, Hollowed and corrupted mobs, and their burn. */
    public static final float LIGHT_SMITE = 4F;
    public static final int LIGHT_SMITE_FIRE_SECONDS = 2;
    /** Heal 10: absorption when Mending ends, and how long it holds. */
    public static final int HEAL_ABSORPTION_TICKS = 30 * 20;
    /** Ward 10: how hard a melee attacker on a warded target is thrown back. */
    public static final double WARD_REPEL = 1.0;
    /** Shadow 5: how long its chill lasts on the target, and the extra damage. */
    public static final int SHADOW_CHILL_TICKS = 40;
    public static final float SHADOW_DAMAGE = 2F;
    /** Shadow 10: Vril returned by a kill. */
    public static final float SHADOW_KILL_VRIL = 5F;
    /** Drain 5: the share of the damage dealt that heals the caster, and the most overflow kept as absorption. */
    public static final float DRAIN_HEAL = 1.25F;
    public static final float DRAIN_ABSORPTION_CAP = 4F;
    /** Drain 10: Vril taken from the target (players lose it, mobs give it freely). */
    public static final float DRAIN_VRIL = 5F;
    /** Dash 5: the highest a dash climbs (the base is {@link VrilBalance#DASH_MAX_RISE}), and the shove's reach. */
    public static final float DASH_RISE = 1.1F;
    public static final double DASH_SHOVE_RADIUS = 2.5;
    /** Glide 5: fall speed and drift cap. */
    public static final double GLIDE_FALL_SPEED = 0.1;
    public static final double GLIDE_MAX_DRIFT = 0.7;
    /** Glide 10: how much faster a crouching glider dives. */
    public static final double GLIDE_DIVE = 3.0;
    /** Satchel 5 and 10: the slots each opens on top of the Wayfarer tier's. */
    public static final int SATCHEL_SLOTS_PER_SPECIAL = 9;
    /** Steed 10: upkeep per second, extra movement speed, and attunement earned per extra heart. */
    public static final float STEED_UPKEEP = 0.3F;
    public static final double STEED_SPEED = 0.12;
    public static final int STEED_ATTUNEMENT_PER_HEART = 50;
    /** Touch: reach, and with level 5; strength with level 10. */
    public static final double TOUCH_REACH = 4.5, TOUCH_REACH_MASTERED = 6;
    public static final float TOUCH_STRENGTH = 1.15F;
    /** Ring: radius and per-target strength, and with level 5; level 10's echo. */
    public static final double RING_RADIUS = 4, RING_RADIUS_MASTERED = 5;
    public static final float RING_STRENGTH = 0.7F, RING_STRENGTH_MASTERED = 0.8F, RING_ECHO = 0.4F;
    public static final int RING_ECHO_DELAY = 20;
    /** Shadowstep: 1 s untouchable and 25% faster; level 5 is rank 2 (2 s, +75%), level 10 rank 3 (2.5 s, ×2). */
    public static final float SHADOWSTEP_SECONDS = 1F, SHADOWSTEP_SECONDS_PER_RANK = 0.5F;

    /** The cooldown keys specials keep in {@link VrilData#cooldownUntil}. */
    public static final ResourceLocation SELF_STRAIN_KEY = id("mastery/self_strain");
    public static final ResourceLocation DASH_CHARGE_KEY = id("mastery/dash_charge");

    /** Persistent-data keys a levelled Ward and Heal leave on their target. */
    static final String WARD_CATCH = "agartha.ward_catch";
    static final String WARD_REPEL_TAG = "agartha.ward_repel";
    static final String MENDING_ABSORB = "agartha.mending_absorb";

    /** Shadowsight: how much of full Night Vision's brightness it gives at level 1; it rises quadratically to
     *  35% of full Night Vision at level 10. */
    public static final float SHADOWSIGHT_BASE_SIGHT = 0.06F;
    public static final float SHADOWSIGHT_MAX_SIGHT = 0.35F;

    /** Shadowsight's night-vision strength (0..1) for spell {@code level}. */
    public static float shadowsightIntensity(int level) {
        int l = Math.clamp(level, 1, MAX_LEVEL);
        float progress = (l - 1F) / (MAX_LEVEL - 1F);
        return SHADOWSIGHT_BASE_SIGHT + (SHADOWSIGHT_MAX_SIGHT - SHADOWSIGHT_BASE_SIGHT) * progress * progress;
    }

    /** Shadowstep's length in ticks at {@code rank}, before Duration. */
    public static int shadowstepTicks(int rank, float magnitude) {
        return Math.round((SHADOWSTEP_SECONDS + SHADOWSTEP_SECONDS_PER_RANK * rank) * magnitude * 20F);
    }

    /** Shadowstep's rank (its speed amplifier) for {@code caster}: 0, then 2 at level 5 and 3 at level 10. */
    public static int shadowstepRank(@Nullable Entity caster) {
        return switch (specials(caster, "shadowstep")) {
            case 2 -> 3;
            case 1 -> 2;
            default -> 0;
        };
    }

    // ---- Costs, cooldowns and strain (Spells.cast) ----

    /** The spell's Vril cost after the caster's Form and Effect specials. */
    public static float cost(VrilData data, String form, String effect, float cost) {
        if (form.equals("self") && has(data, "self", SECOND_SPECIAL)) cost -= SELF_COST_CUT;
        if (effect.equals("satchel") && has(data, "satchel", SECOND_SPECIAL)) cost = 0F;
        return Math.max(0F, cost);
    }

    /**
     * Whether a cast still on cooldown may go off with a spare charge (Dash 10); if so, spends it.
     * The spare charge recovers over the Effect's own cooldown.
     */
    public static boolean spareCharge(VrilData data, ResourceLocation effect, long now, int cooldown) {
        if (!effect.equals(id("dash")) || !has(data, "dash", SECOND_SPECIAL)
            || now < data.cooldownUntil(DASH_CHARGE_KEY)) {
            return false;
        }
        data.setCooldownUntil(DASH_CHARGE_KEY, now + cooldown);
        return true;
    }

    /** Whether Self 10 forgives this Self cast's strain corruption; if so, starts its cooldown. */
    public static boolean forgiveStrain(VrilData data, String form, long now) {
        if (!form.equals("self") || !has(data, "self", SECOND_SPECIAL)
            || now < data.cooldownUntil(SELF_STRAIN_KEY)) {
            return false;
        }
        data.setCooldownUntil(SELF_STRAIN_KEY, now + SELF_STRAIN_COOLDOWN);
        return true;
    }

    /** What a special does to the Effect's own cooldown: Homeward 5 halves it; Gate 10 opens four times as often. */
    public static float cooldownFactor(VrilData data, String effect) {
        if (effect.equals("homeward") && has(data, "homeward", FIRST_SPECIAL)) return 0.5F;
        return effect.equals("gate") && has(data, "gate", SECOND_SPECIAL) ? 0.25F : 1F;
    }

    /** What a special does to the corruption a cast leaves: Void Collapse 10 leaves a third. */
    public static float corruptionFactor(VrilData data, String effect) {
        return effect.equals("void_collapse") && has(data, "void_collapse", SECOND_SPECIAL) ? 1F / 3F : 1F;
    }

    /** A lasting Effect's duration on the caster themselves, after Self 5. */
    public static int selfDuration(Player caster, int ticks) {
        return has(caster, "self", FIRST_SPECIAL) ? Math.round(ticks * SELF_DURATION) : ticks;
    }

    // ---- Forms ----

    public static double touchReach(Player caster) {
        return has(caster, "touch", FIRST_SPECIAL) ? TOUCH_REACH_MASTERED : TOUCH_REACH;
    }

    public static float touchStrength(Player caster) {
        return has(caster, "touch", SECOND_SPECIAL) ? TOUCH_STRENGTH : 1F;
    }

    public static double ringRadius(Player caster) {
        return has(caster, "ring", FIRST_SPECIAL) ? RING_RADIUS_MASTERED : RING_RADIUS;
    }

    public static float ringStrength(Player caster) {
        return has(caster, "ring", FIRST_SPECIAL) ? RING_STRENGTH_MASTERED : RING_STRENGTH;
    }

    /** A Ring 10 echo waiting to go off. */
    private record Echo(ServerLevel level, java.util.UUID caster, String effect, float magnitude, long at) {}

    private static final java.util.List<Echo> ECHOES = new java.util.ArrayList<>();

    /** Ring 10: a second, free pulse at 40% one second after the first. */
    public static void queueEchoPulse(ServerLevel level, ServerPlayer caster, String effect, float magnitude) {
        if (!has(caster, "ring", SECOND_SPECIAL)) return;
        ECHOES.add(new Echo(level, caster.getUUID(), effect, magnitude * RING_ECHO, level.getGameTime() + RING_ECHO_DELAY));
    }

    private static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (ECHOES.isEmpty()) return;
        java.util.Iterator<Echo> it = ECHOES.iterator();
        while (it.hasNext()) {
            Echo echo = it.next();
            if (echo.level().getGameTime() < echo.at()) continue;
            it.remove();
            if (echo.level().getPlayerByUUID(echo.caster()) instanceof ServerPlayer caster && caster.isAlive()
                    && caster.level() == echo.level()) {
                Spells.ring(echo.level(), caster, echo.effect(), echo.magnitude(), ringRadius(caster));
            }
        }
    }

    /** Projectile specials for a new bolt: 0 none, 1 longer flight and piercing, 2 also homing. */
    public static int projectileTier(@Nullable Entity caster) {
        return specials(caster, "projectile");
    }

    // ---- Effects ----

    /** Mending's amplifier: Heal 5 heals twice as fast (the same total, in half the time). */
    public static int mendingAmplifier(@Nullable Entity caster) {
        return has(caster, "heal", FIRST_SPECIAL) ? 1 : 0;
    }

    /** After a Heal lands: Heal 5 cures Poison and Wither; Heal 10 marks the target for absorption when Mending ends. */
    public static void afterHeal(@Nullable Entity caster, LivingEntity target) {
        target.getPersistentData().putBoolean(MENDING_ABSORB, has(caster, "heal", SECOND_SPECIAL));
        if (has(caster, "heal", FIRST_SPECIAL)) {
            target.removeEffect(MobEffects.POISON);
            target.removeEffect(MobEffects.WITHER);
        }
    }

    /** Ward's amplifier (Ward 5: damage ×0.6 instead of ×0.75), and the marks Ward 10 leaves. */
    public static int wardAmplifier(@Nullable Entity caster, LivingEntity target) {
        boolean ten = has(caster, "ward", SECOND_SPECIAL);
        CompoundTag tag = target.getPersistentData();
        tag.putBoolean(WARD_CATCH, ten);
        tag.putBoolean(WARD_REPEL_TAG, ten);
        return has(caster, "ward", FIRST_SPECIAL) ? 1 : 0;
    }

    /** Glide's amplifier carries the caster's Glide specials to the client, which moves the player:
     *  0 plain, 2 slower fall and wider drift (level 5), 3 also the dive (level 10). */
    public static int glideAmplifier(Player caster) {
        return switch (specials(caster, "glide")) {
            case 2 -> 3;
            case 1 -> 2;
            default -> 0;
        };
    }

    /** Glide's fall speed and drift cap at {@code amplifier} (see {@link #glideAmplifier}). */
    public static double glideFallSpeed(int amplifier, boolean diving) {
        double fall = amplifier >= 1 ? GLIDE_FALL_SPEED : VrilBalance.GLIDE_FALL_SPEED;
        return amplifier >= 3 && diving ? fall * GLIDE_DIVE : fall;
    }

    public static double glideMaxDrift(int amplifier) {
        return amplifier >= 2 ? GLIDE_MAX_DRIFT : VrilBalance.GLIDE_MAX_DRIFT;
    }

    /** The most a dash may climb for this caster. */
    public static double dashRise(Player caster) {
        return has(caster, "dash", FIRST_SPECIAL) ? DASH_RISE : VrilBalance.DASH_MAX_RISE;
    }

    /** Dash 5: mobs close to the dash's line are thrown aside. */
    public static void dashShove(ServerLevel level, ServerPlayer player, Vec3 direction, double length) {
        if (!has(player, "dash", FIRST_SPECIAL) || direction.lengthSqr() < 1.0E-6) return;
        Vec3 from = player.position();
        Vec3 dir = direction.normalize();
        for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().expandTowards(dir.scale(length)).inflate(DASH_SHOVE_RADIUS),
                e -> e != player && !(e instanceof Player) && e.isAlive() && !e.isAlliedTo(player))) {
            Vec3 at = mob.position();
            double along = Math.clamp(at.subtract(from).dot(dir), 0, length);
            Vec3 nearest = from.add(dir.scale(along));
            Vec3 away = new Vec3(at.x - nearest.x, 0, at.z - nearest.z);
            if (at.distanceTo(nearest) > DASH_SHOVE_RADIUS) continue;
            if (away.lengthSqr() < 1.0E-4) away = new Vec3(-dir.z, 0, dir.x);
            away = away.normalize();
            mob.knockback(0.8, -away.x, -away.z);
        }
    }

    /** A Light bolt's level 10 smite on what fears the light. */
    public static void lightBolt(ServerLevel level, Entity bolt, @Nullable LivingEntity owner, @Nullable LivingEntity target) {
        if (target == null || !has(owner, "light", SECOND_SPECIAL) || !fearsLight(target)) return;
        target.hurt( level.damageSources().indirectMagic(bolt, owner), LIGHT_SMITE);
        target.igniteForSeconds(LIGHT_SMITE_FIRE_SECONDS);
    }

    static boolean fearsLight(LivingEntity target) {
        if (target.getType().is(EntityTypeTags.UNDEAD) || dev.agartha.entity.CorruptedCreatures.isCorrupted(target)) return true;
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        return path.contains("hollow") || path.contains("corrupt");
    }

    /** The Shadow bolt's damage and, from level 5, its chill. */
    public static float shadow(@Nullable LivingEntity owner, @Nullable LivingEntity target, float magnitude) {
        if (!has(owner, "shadow", FIRST_SPECIAL)) return magnitude;
        if (target != null) {
            target.addEffect(target instanceof Player
                    ? new MobEffectInstance(MobEffects.DARKNESS, SHADOW_CHILL_TICKS, 0)
                    : new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SHADOW_CHILL_TICKS, 0));
        }
        return magnitude + SHADOW_DAMAGE;
    }

    /** Marks {@code target} as struck by this caster's Shadow, for Shadow 10's kill refund. */
    public static void markShadowKill(@Nullable LivingEntity owner, @Nullable LivingEntity target) {
        if (owner == null || target == null || !has(owner, "shadow", SECOND_SPECIAL)) return;
        target.getPersistentData().putLong("agartha.shadow_by_most", owner.getUUID().getMostSignificantBits());
        target.getPersistentData().putLong("agartha.shadow_by_least", owner.getUUID().getLeastSignificantBits());
        target.getPersistentData().putLong("agartha.shadow_at", target.level().getGameTime());
    }

    /** Drain's healing and the Vril it steals, after the hit dealt {@code dealt}. */
    public static void drain(@Nullable LivingEntity owner, @Nullable LivingEntity target, float dealt) {
        if (owner == null || dealt <= 0F) return;
        boolean five = has(owner, "drain", FIRST_SPECIAL);
        float heal = five ? dealt * DRAIN_HEAL : dealt;
        float room = owner.getMaxHealth() - owner.getHealth();
        owner.heal(heal);
        if (five && heal > room) {
            owner.setAbsorptionAmount(Math.min(DRAIN_ABSORPTION_CAP,
                    Math.max(owner.getAbsorptionAmount(), owner.getAbsorptionAmount() + heal - room)));
        }
        if (has(owner, "drain", SECOND_SPECIAL) && owner instanceof ServerPlayer caster) {
            float stolen = DRAIN_VRIL;
            if (target instanceof ServerPlayer victim) {
                VrilData theirs = Spells.data(victim);
                stolen = Math.min(stolen, theirs.vril());
                theirs.setVril(theirs.vril() - stolen);
                Spells.sync(victim);
            }
            VrilData mine = Spells.data(caster);
            mine.setVril(Math.min(mine.maxVril(), mine.vril() + stolen));
            Spells.sync(caster);
        }
    }

    /** Satchel slots for a player at Wayfarer {@code tier} with these Satchel specials. */
    public static int satchelSlots(VrilData data) {
        int slots = VrilBalance.satchelSlots(data.tier(VrilPath.WAYFARER));
        if (slots <= 0) return 0;
        if (has(data, "satchel", FIRST_SPECIAL)) slots += SATCHEL_SLOTS_PER_SPECIAL;
        if (has(data, "satchel", SECOND_SPECIAL)) slots += SATCHEL_SLOTS_PER_SPECIAL;
        return Math.min(slots, VrilBalance.SATCHEL_MAX_SLOTS);
    }

    /** The steed's upkeep per second for its summoner. */
    public static float steedUpkeep(Player summoner) {
        return has(summoner, "steed", SECOND_SPECIAL) ? STEED_UPKEEP : VrilBalance.STEED_UPKEEP_PER_SECOND;
    }

    /** Whether {@code summoner}'s steed walks on water (Steed 5). */
    public static boolean steedWalksOnWater(Player summoner) {
        return has(summoner, "steed", FIRST_SPECIAL);
    }

    /** Steed 10: extra speed and hearts for a newly summoned steed. */
    public static void steedSummoned(LivingEntity steed, Player summoner) {
        if (!has(summoner, "steed", SECOND_SPECIAL)) return;
        var speed = steed.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(speed.getBaseValue() * (1 + STEED_SPEED));
        int hearts = summoner.getData(AgarthaAttachments.VRIL).attunement() / STEED_ATTUNEMENT_PER_HEART;
        var health = steed.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health != null && hearts > 0) {
            health.setBaseValue(health.getBaseValue() + 2 * hearts);
            steed.setHealth(steed.getMaxHealth());
        }
    }

    // ---- Events ----

    /** Ward 10 stops the first projectile and throws a melee attacker back. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || !target.hasEffect(AgarthaMagic.WARD)) return;
        CompoundTag tag = target.getPersistentData();
        Entity direct = event.getSource().getDirectEntity();
        if (direct instanceof Projectile && (tag.contains(WARD_CATCH, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(WARD_CATCH) : false)) {
            tag.putBoolean(WARD_CATCH, false);
            event.setCanceled(true);
            direct.discard();
            if (target.level() instanceof ServerLevel level) {
                level.sendParticles(AgarthaMagic.SPELL_WARD.get(), target.getX(), target.getY() + 1, target.getZ(),
                        12, 0.4, 0.5, 0.4, 0.05);
            }
            return;
        }
        if (direct instanceof LivingEntity attacker && attacker == event.getSource().getEntity()
                && (tag.contains(WARD_REPEL_TAG, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(WARD_REPEL_TAG) : false)) {
            attacker.knockback(WARD_REPEL, target.getX() - attacker.getX(), target.getZ() - attacker.getZ());
            attacker.hurtMarked = true;
        }
    }

    /** Heal 10: Mending ending leaves absorption behind. */
    private static void onEffectExpired(MobEffectEvent.Expired event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (effect == null || !effect.is(AgarthaMagic.MENDING)) return;
        LivingEntity target = event.getEntity();
        if (!(target.getPersistentData().contains(MENDING_ABSORB, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? target.getPersistentData().getBoolean(MENDING_ABSORB) : false)) return;
        target.getPersistentData().putBoolean(MENDING_ABSORB, false);
        target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, HEAL_ABSORPTION_TICKS, 0));
    }

    /** Shadow 10: a kill within a few seconds of a levelled Shadow hit refunds Vril. */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        CompoundTag tag = dead.getPersistentData();
        long at = (tag.contains("agartha.shadow_at", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong("agartha.shadow_at") : Long.MIN_VALUE);
        if (at == Long.MIN_VALUE || level.getGameTime() - at > 60) return;
        java.util.UUID by = new java.util.UUID((tag.contains("agartha.shadow_by_most", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong("agartha.shadow_by_most") : 0L),
                (tag.contains("agartha.shadow_by_least", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong("agartha.shadow_by_least") : 0L));
        if (level.getPlayerByUUID(by) instanceof ServerPlayer caster) {
            VrilData data = Spells.data(caster);
            data.setVril(Math.min(data.maxVril(), data.vril() + SHADOW_KILL_VRIL));
            Spells.sync(caster);
        }
    }

    /** Satchel 5: what a full inventory can't take goes into the Satchel. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        ItemEntity item = event.getItemEntity();
        if (player.level().isClientSide() || item.hasPickUpDelay() || !has(player, "satchel", FIRST_SPECIAL)) return;
        ItemStack stack = item.getItem();
        if (stack.isEmpty() || hasRoom(player, stack)) return;
        VrilData data = player.getData(AgarthaAttachments.VRIL);
        if (!Satchel.open(data)) return;
        int slots = satchelSlots(data);
        if (!data.active(VrilPath.WAYFARER) || slots <= 0) return;
        NonNullList<ItemStack> satchel = Satchel.data(player).items();
        int before = stack.getCount();
        for (int i = 0; i < Math.min(slots, satchel.size()) && !stack.isEmpty(); i++) {
            ItemStack in = satchel.get(i);
            if (in.isEmpty()) {
                satchel.set(i, stack.split(stack.getMaxStackSize()));
            } else if (ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(move);
                stack.shrink(move);
            }
        }
        if (stack.getCount() != before) {
            player.take(item, before - stack.getCount());
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack);
            event.setCanPickup(TriState.FALSE);
        }
    }

    /** Whether the main inventory (hotbar included) could take at least one of {@code stack}. */
    private static boolean hasRoom(Player player, ItemStack stack) {
        var inventory = player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack in = inventory.getItem(i);
            if (in.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) return true;
        }
        return false;
    }

    /** Light 5: a levelled Lantern Glow outlines invisible creatures nearby. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) return;
        if (!player.hasEffect(AgarthaMagic.LANTERN_GLOW) || !has(player, "light", FIRST_SPECIAL)) return;
        for (LivingEntity hidden : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(LIGHT_REVEAL_RADIUS), e -> e != player && e.isInvisible())) {
            hidden.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
        }
    }
}
