package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.entity.SpellBarrier;
import dev.agartha.entity.SpellBolt;
import dev.agartha.entity.SpellConstruct;
import dev.agartha.entity.SpellGate;
import dev.agartha.entity.SpellRune;
import dev.agartha.entity.SpellZone;
import dev.agartha.entity.VrilLight;
import dev.agartha.registry.AgarthaMagic;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/**
 * The phase 6 glyphs (Glyph Compendium): how each Form delivers a spell, and what every Effect,
 * and every Effect turned by Invert, does to what it reaches. The thirteen glyphs shipped before
 * keep their own code in {@link Spells} (with their Mastery in {@link Mastery}); this class hands
 * them back there whenever they are cast plainly.
 */
public final class GlyphEffects {
    public enum Nature { BENEFICIAL, HARMFUL, UTILITY }

    /** Effects whose plain (not inverted) casts {@link Spells} already implements. */
    public static final Set<String> SHIPPED = Set.of("light", "heal", "ward", "shadow", "drain", "dash", "glide",
            "satchel", "steed");
    /** Every Path's damage Effect (Hollow has several; Shadow is the first). */
    public static final Set<String> DAMAGE = Set.of("radiance", "shadow", "windcut", "truestrike", "drain", "blast",
            "devour", "void_collapse", "frost", "ember");

    /** Whether the spell's strength is damage: its own, or what Edge adds to a weapon's hits ({@link Mastery#growth}). */
    public static boolean damages(String effect, boolean inverted) {
        if (inverted) return effect.equals("shadow") || effect.equals("heal") || effect.equals("restore");
        return DAMAGE.contains(effect) || effect.equals("dawn") || effect.equals("edge");
    }

    public static final Set<String> INVERTIBLE = Set.of("light", "heal", "ward", "restore", "grow", "cleanse", "bless",
            "stride", "shadow", "drain", "fear", "dash", "push", "sense", "mark", "reveal", "frost", "ember");
    public static final Set<String> SELF_ONLY = Set.of("dash", "glide", "satchel", "steed", "hover", "recall", "homeward", "rift",
            "hollow_step", "far_eye", "truesight", "shadowstep", "hindsight");
    /** Movement Effects: Delay never applies to them. */
    public static final Set<String> MOVEMENT = Set.of("dash", "glide", "hover", "rift", "hollow_step", "recall", "homeward", "hindsight");
    /** Effects a Touch may land on a block with. */
    public static final Set<String> BLOCK_EFFECTS = Set.of("light", "grow", "mark", "devour", "reveal", "remembrance",
            "gate", "barrier");
    /** Effects that work on an area around where they land, rather than on each target alone. */
    static final Set<String> AREA = Set.of("fear", "grow", "sense", "dawn", "void_collapse", "barrier", "blast");

    /** Effects that last (Duration lengthens them). */
    public static final Set<String> LASTING = Set.of("light", "heal", "ward", "glide", "stride", "bless", "last_light",
            "waterstride", "tidebreath", "hover", "truesight", "fear", "silence", "slumber", "mark", "edge", "barrier",
            "gate", "far_eye", "shadowstep", "sense", "reveal", "restore", "frost", "ember", "shadowsight");

    /**
     * Whether {@code modifier} changes anything about a {@code form} {@code effect} spell: the glyph
     * wheel offers only these, and the server refuses the rest. Power, Focus, Leyline and Quicken
     * apply to every spell; the others to the Forms and Effects they reshape.
     */
    public static boolean modifierApplies(String form, String effect, String modifier) {
        boolean selfOnly = SELF_ONLY.contains(effect);
        return switch (modifier) {
            case "power", "focus", "leyline", "quicken" -> true;
            case "duration" -> LASTING.contains(effect) || form.equals("rune");
            case "radius" -> form.equals("ring") || form.equals("rune") || form.equals("cone") || AREA.contains(effect)
                    || effect.equals("reveal") || effect.equals("dispel");
            case "range" -> form.equals("projectile") || form.equals("touch") || form.equals("rune") || form.equals("beam")
                    || form.equals("cone") || effect.equals("hollow_step") || effect.equals("sense");
            case "linger" -> !selfOnly && (form.equals("projectile") || form.equals("ring") || form.equals("rune"));
            case "split" -> form.equals("projectile") || form.equals("beam");
            case "invert" -> INVERTIBLE.contains(effect);
            case "echo", "delay" -> !selfOnly && !form.equals("beam");
            default -> false;
        };
    }

    public static final double RUNE_REACH = 4.5;
    public static final double CONE_RANGE = 6, CONE_HALF_ANGLE = 30;
    public static final float CONE_STRENGTH = 0.8F, RUNE_STRENGTH = 1.25F, BEAM_STRENGTH = 0.35F;
    public static final float LINGER_STRENGTH = 0.25F;
    /** Radiance burns what fears the light harder; Truestrike hits a Marked target twice as hard. */
    public static final float RADIANCE_FACTOR = 1.5F, TRUESTRIKE_MARKED_FACTOR = 1.6F;
    /** Windcut: extra damage per block-per-tick of the caster's speed, up to the cap (higher at level 5). */
    public static final float WINDCUT_PER_SPEED = 3F, WINDCUT_MAX_BONUS = 6F, WINDCUT_MAX_BONUS_LEVELLED = 9F;
    /** Specials: Radiance 5's factor against what fears the light; Truestrike 5's against a Marked target. */
    public static final float RADIANCE_FACTOR_LEVELLED = 1.75F, TRUESTRIKE_MARKED_FACTOR_LEVELLED = 2F;
    /** Cone 5's half angle, and Cone 10's depth. */
    public static final double CONE_HALF_ANGLE_LEVELLED = 45, CONE_RANGE_LEVELLED = 9;
    /** Persistent-data keys the specials leave on what they touch. */
    public static final String CLEANSED_UNTIL = "agartha.cleansed_until", STRIDE_FREE_UNTIL = "agartha.stride_free_until",
            MARKED_BY = "agartha.marked_by", SILENCE_DEAF = "agartha.silence_deaf", LAST_LIGHT_LEVEL = "agartha.last_light_level",
            EDGE_HEAL = "agartha.edge_heal";

    /** Windcut's speed bonus: the faster the caster moves, the sharper the cut. */
    public static float windcutBonus(net.minecraft.world.entity.Entity caster) {
        return windcutBonus(caster.getDeltaMovement().length(),
                SpellLevels.has(caster, "windcut", SpellLevels.FIRST_SPECIAL) ? WINDCUT_MAX_BONUS_LEVELLED : WINDCUT_MAX_BONUS);
    }

    public static float windcutBonus(double speed) {
        return windcutBonus(speed, WINDCUT_MAX_BONUS);
    }

    public static float windcutBonus(double speed, float cap) {
        return (float) Math.min(cap, Math.max(0, speed) * WINDCUT_PER_SPEED);
    }

    private static boolean five(@Nullable Entity caster, String glyph) {
        return SpellLevels.has(caster, glyph, SpellLevels.FIRST_SPECIAL);
    }

    private static boolean ten(@Nullable Entity caster, String glyph) {
        return SpellLevels.has(caster, glyph, SpellLevels.SECOND_SPECIAL);
    }

    /** Shadowsight 5: until this game time, Darkness and Blindness can't take hold (persistent data). */
    public static final String SHADOWSIGHT_UNTIL = "agartha.shadowsight_until";
    /** Shadowsight 10: how far around the target hostile mobs are outlined, and for how long. */
    static final double SHADOWSIGHT_GLOW_RADIUS = 24;
    static final int SHADOWSIGHT_GLOW_TICKS = 200;

    /** Shadowsight (Hollow): sight in the dark. 5: twice as long, and Darkness and Blindness are
     *  lifted and kept off while it lasts; 10: hostile mobs nearby glow for a while. */
    private static void shadowsight(SpellCast cast, @Nullable LivingEntity caster, LivingEntity t, float strength) {
        boolean five = five(caster, "shadowsight");
        int d = shadowsightDuration(cast, caster);
        // Its own effect, not Night Vision: the amplifier carries the spell level, and the client
        // brightens the dark only that much (a little at level 1, as much as Night Vision at 10).
        int level = Math.clamp(SpellLevels.level(caster, "shadowsight"), 1, SpellLevels.MAX_LEVEL);
        t.addEffect(new MobEffectInstance(AgarthaMagic.SHADOWSIGHT, d, level - 1, false, false, true));
        if (five) {
            t.removeEffect(MobEffects.DARKNESS);
            t.removeEffect(MobEffects.BLINDNESS);
            t.getPersistentData().putLong(SHADOWSIGHT_UNTIL, cast.level().getGameTime() + d);
        }
        if (ten(caster, "shadowsight")) {
            for (Mob mob : cast.level().getEntitiesOfClass(Mob.class, t.getBoundingBox().inflate(SHADOWSIGHT_GLOW_RADIUS),
                    m -> m.isAlive() && m instanceof net.minecraft.world.entity.monster.Enemy)) {
                mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, SHADOWSIGHT_GLOW_TICKS, 0, false, false));
            }
        }
        cast.level().sendParticles(Spells.particleFor("shadowsight"), t.getX(), t.getEyeY(), t.getZ(), 16, 0.3, 0.2, 0.3, 0.01);
    }

    private GlyphEffects() {
    }

    // ---- Targeting ----

    public static Nature nature(String effect, boolean inverted) {
        return switch (effect) {
            case "heal", "ward", "light", "restore", "bless", "stride", "cleanse" -> inverted ? Nature.HARMFUL
                    : Nature.BENEFICIAL;
            case "last_light", "waterstride", "tidebreath", "edge", "dawn", "shadowsight" -> Nature.BENEFICIAL;
            case "drain", "frost", "ember" -> inverted ? Nature.BENEFICIAL : Nature.HARMFUL;
            case "shadow", "fear", "blast", "silence", "thrall", "void_collapse", "slumber", "devour", "radiance", "windcut",
                    "truestrike" -> Nature.HARMFUL;
            case "shadowstep" -> Nature.BENEFICIAL;
            case "grow" -> inverted ? Nature.HARMFUL : Nature.UTILITY;
            case "reveal" -> inverted ? Nature.BENEFICIAL : Nature.UTILITY;
            default -> Nature.UTILITY;
        };
    }

    /** Whether {@code cast} may reach {@code e}: helpful spells reach you and allies, harmful ones
     *  everyone else, utility ones everything but you. Cleanse also reaches what fears the light. */
    public static boolean mayHit(SpellCast cast, LivingEntity e, boolean includeCaster) {
        // A boss that can't be hurt right now can't be touched by spells either: no damage, push or status.
        if (untouchable(e)) return false;
        boolean self = e.getUUID().equals(cast.casterId());
        ServerPlayer caster = cast.liveCaster();
        boolean ally = caster != null && Spells.isAlly(caster, e);
        if (cast.effect().equals("cleanse") && !cast.inverted() && SpellLevels.fearsLight(e)) return !self;
        if (cast.effect().equals("push") && cast.form().equals("rune")) return true; // a launch pad throws anyone
        if (cast.effect().equals("push") || cast.effect().equals("dispel")) return !self && !ally;
        return switch (nature(cast.effect(), cast.inverted())) {
            case BENEFICIAL -> (self && includeCaster) || ally;
            case HARMFUL -> !self && !ally;
            case UTILITY -> !self;
        };
    }

    /** Bosses shrug off control (Slumber, Fear, Thrall): vanilla bosses and Agartha's arena bosses. */
    static boolean boss(LivingEntity e) {
        return e.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                || e.entityTags().contains(dev.agartha.boss.ArenaBossFight.BOSS_TAG);
    }

    /** A boss in a phase where nothing can hurt it: spells pass it by. */
    public static boolean untouchable(LivingEntity e) {
        return dev.agartha.boss.WorldBosses.shielded(e) || dev.agartha.boss.DreamEncounterManager.shielded(e);
    }

    /** Hollowed and corrupted mobs (not plain undead). */
    static boolean hollowed(LivingEntity e) {
        String path = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return dev.agartha.entity.CorruptedCreatures.isCorrupted(e) || path.contains("hollow") || path.contains("corrupt");
    }

    static int shadowsightDuration(SpellCast cast, @Nullable LivingEntity caster) {
        return ticks(cast.magnitude(), cast) * (five(caster, "shadowsight") ? 2 : 1);
    }

    private static int ticks(float seconds, SpellCast cast) {
        return Math.max(20, Math.round(seconds * 20F * cast.durationFactor()));
    }

    // ---- Checks before anything is paid ----

    /** Why this spell can't be cast now, as a message key; null when it can. */
    public static @Nullable String refusal(ServerPlayer player, String form, String effect, int mods, float field) {
        if (player.hasEffect(AgarthaMagic.SILENCE)) return "message.agartha.spell.silenced";
        if ((mods & SpellCast.MOD_INVERT) != 0 && !INVERTIBLE.contains(effect)) return "message.agartha.spell.not_invertible";
        if ((mods & SpellCast.MOD_LEYLINE) != 0 && field < 0.3F) return "message.agartha.spell.no_line";
        SpellCast probe = new SpellCast(player.level(), player, player.getUUID(), form, effect, 0F, mods);
        switch (form) {
            case "touch" -> {
                Touch t = touchTarget(player, probe);
                if (t == null) return "message.agartha.spell.nothing_in_reach";
                if (effect.equals("devour") && t.target() == null) {
                    BlockState state = player.level().getBlockState(t.block());
                    if (state.getBlock() instanceof WayshrineBlock) return "message.agartha.spell.devour_flame";
                    if (!(state.getBlock() instanceof DeadVaelRootsBlock)
                            && !(state.getBlock() instanceof VrilCrystalBlock && VrilCrystalBlock.charged(state))) {
                        return "message.agartha.spell.nothing_in_reach";
                    }
                }
                if (effect.equals("gate") && gateDestination(player, t.block(), false) == null) {
                    return "message.agartha.spell.no_gate";
                }
            }
            case "rune" -> {
                if (runeSpot(player, probe) == null) return "message.agartha.spell.nothing_in_reach";
            }
            default -> { }
        }
        if (form.equals("self")) {
            switch (effect) {
                case "hollow_step" -> {
                    Vec3 step = hollowStep(player, HOLLOW_STEP_REACH, (mods & SpellCast.MOD_RANGE) != 0);
                    // In its lesson dream the cast is never refused; with nowhere to land, it stays put.
                    if (step == null && !dev.agartha.boss.DreamLessons.stepLesson(player)) {
                        return "message.agartha.spell.light_holds";
                    }
                }
                case "rift" -> {
                    if (riftTarget(player) == null) return "message.agartha.spell.no_rift";
                }
                case "far_eye" -> {
                    if (farEyeTarget(player) == null) return "message.agartha.spell.no_vision";
                }
                case "homeward" -> {
                    String why = homewardRefusal(player);
                    if (why != null) return why;
                }
                case Hindsight.GLYPH -> {
                    String why = Hindsight.refusal(player);
                    if (why != null) return why;
                }
                default -> { }
            }
        }
        return null;
    }

    // ---- Delivery by Form ----

    /** Delivers a paid spell by its Form. */
    public static void deliver(SpellCast cast) {
        ServerPlayer p = cast.liveCaster();
        if (p == null) return;
        if (cast.effect().equals("windcut")) cast = cast.withMagnitude(cast.magnitude() + windcutBonus(p));
        switch (cast.form()) {
            case "projectile" -> fireBolts(cast, p);
            case "touch" -> {
                Touch t = touchTarget(p, cast);
                if (t != null) touch(cast, p, t);
            }
            case "ring" -> ring(cast, p);
            case "cone" -> cone(cast, p);
            case "beam" -> BeamChannels.start(cast, p);
            case "rune" -> placeRune(cast, p);
            default -> self(cast, p);
        }
    }

    private static void fireBolts(SpellCast cast, ServerPlayer p) {
        boolean split = cast.has(SpellCast.MOD_SPLIT);
        float speed = (cast.has(SpellCast.MOD_RANGE) ? 3.2F : 1.6F) * Spells.castingWith().rangeFactor("projectile");
        for (int i = split ? -1 : 0; i <= (split ? 1 : 0); i++) {
            SpellBolt bolt = new SpellBolt(cast.level(), p, cast.effect(), cast.magnitude());
            bolt.master(SpellLevels.projectileTier(p), nature(cast.effect(), cast.inverted()) == Nature.HARMFUL);
            bolt.carry(cast.mods());
            bolt.shootFromRotation(p, p.getXRot(), p.getYRot() + i * 10F, 0F, speed, 0F);
            cast.level().addFreshEntity(bolt);
        }
    }

    /** A bolt's payload reaching {@code target} or a block. */
    public static void boltImpact(ServerLevel level, Entity bolt, @Nullable LivingEntity owner, String effect,
            float magnitude, int mods, @Nullable LivingEntity target, Vec3 at, @Nullable BlockPos block,
            @Nullable Direction face) {
        java.util.UUID id = owner == null ? new java.util.UUID(0, 0) : owner.getUUID();
        SpellCast cast = new SpellCast(level, owner instanceof ServerPlayer sp ? sp : null, id, "projectile", effect,
                magnitude, mods);
        if (plain(cast)) {
            Spells.applyBolt(level, bolt, owner, effect, magnitude, target, at);
        } else {
            impact(cast, target, at, block, face, magnitude, bolt);
        }
        linger(cast, at);
    }

    /** Whether {@link Spells} handles this cast as it always has. */
    static boolean plain(SpellCast cast) {
        return SHIPPED.contains(cast.effect()) && !cast.inverted();
    }

    /** A Projectile's or Beam pulse's landing. */
    public static void impact(SpellCast cast, @Nullable LivingEntity target, Vec3 at, @Nullable BlockPos block,
            @Nullable Direction face, float strength, Entity source) {
        // A boss that can't be hurt right now isn't touched at all; the spell lands as if it missed.
        if (target != null && untouchable(target)) target = null;
        String e = cast.effect();
        if (e.equals("barrier")) {
            wall(cast, block != null ? Vec3.atBottomCenterOf(block.above()) : at, strength);
        } else if (AREA.contains(e)) {
            area(cast, at, impactRadius(e) * cast.radiusFactor() * areaFactor(cast), strength, source);
        } else if (target != null) {
            hitEntity(cast, target, at, strength, source);
        } else if (block != null) {
            hitBlock(cast, block, face, at, strength, source);
        }
    }

    /** Dawn 5 and Blast 5 reach farther; Void Collapse 10 too. */
    static double areaFactor(SpellCast cast) {
        ServerPlayer c = cast.liveCaster();
        return switch (cast.effect()) {
            case "dawn" -> five(c, "dawn") ? 1.5 : 1.0;
            case "blast" -> five(c, "blast") ? 1.4 : 1.0;
            case "void_collapse" -> ten(c, "void_collapse") ? 1.4 : 1.0;
            default -> 1.0;
        };
    }

    private static double impactRadius(String effect) {
        return switch (effect) {
            case "fear" -> 3;
            case "grow" -> 1.5;
            case "dawn" -> 6;
            case "void_collapse" -> 5;
            case "blast" -> 2.5;
            case "sense" -> 24;
            default -> 3;
        };
    }

    /** What a Touch reaches: a living thing under the crosshair, or (for block Effects) a block face. */
    public record Touch(@Nullable LivingEntity target, Vec3 at, BlockPos block, @Nullable Direction face) {}

    public static @Nullable Touch touchTarget(ServerPlayer player, SpellCast cast) {
        double reach = cast.has(SpellCast.MOD_RANGE) ? 9 : SpellLevels.touchReach(player);
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1F).scale(reach));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult entity = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye,
                stop, player.getBoundingBox().expandTowards(stop.subtract(eye)).inflate(1.0),
                e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator(), eye.distanceToSqr(stop));
        if (entity != null && entity.getEntity() instanceof LivingEntity living) {
            return new Touch(living, entity.getLocation(), living.blockPosition(), null);
        }
        if (block.getType() == HitResult.Type.BLOCK && BLOCK_EFFECTS.contains(cast.effect())) {
            Vec3 at = block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()).scale(0.3));
            return new Touch(null, at, block.getBlockPos(), block.getDirection());
        }
        return null;
    }

    private static void touch(SpellCast cast, ServerPlayer p, Touch t) {
        float strength = cast.magnitude() * SpellLevels.touchStrength(p);
        if (plain(cast)) {
            Spells.touchPlain(cast.level(), p, cast.effect(), cast.magnitude(), t.target(), t.at());
            return;
        }
        if (t.target() != null) {
            hitEntity(cast, t.target(), t.at(), strength, p);
            if (cast.effect().equals("blast")) {
                // Point-blank: the blast throws the caster back too.
                Vec3 back = p.getLookAngle().scale(-1.2);
                p.setDeltaMovement(p.getDeltaMovement().add(back.x, 0.3, back.z));
                p.hurtMarked = true;
            }
        } else {
            if (cast.effect().equals("barrier")) wall(cast, Vec3.atBottomCenterOf(t.block().above()), strength);
            else if (cast.effect().equals("grow")) area(cast, Vec3.atCenterOf(t.block()), 1.5 * cast.radiusFactor()
                    + (cast.has(SpellCast.MOD_RADIUS) ? 1.5 : 0), strength, p);
            else hitBlock(cast, t.block(), t.face(), t.at(), strength, p);
        }
    }

    private static void ring(SpellCast cast, ServerPlayer p) {
        double radius = SpellLevels.ringRadius(p) * cast.radiusFactor();
        float strength = cast.magnitude() * SpellLevels.ringStrength(p);
        if (plain(cast)) {
            Spells.ring(cast.level(), p, cast.effect(), strength, radius);
            if (damages(cast.effect(), false)) dev.agartha.world.Coconuts.shake(cast.level(), p.position(), radius, p);
            SpellLevels.queueEchoPulse(cast.level(), p, cast.effect(), cast.magnitude());
        } else {
            area(cast, p.position().add(0, 0.5, 0), radius, strength, p);
            ringParticles(cast.level(), p.position(), radius, cast.effect());
        }
        linger(cast, p.position());
    }

    private static void cone(SpellCast cast, ServerPlayer p) {
        // Cone 5 widens it to 90 degrees; Cone 10 reaches 9 blocks at full strength.
        double depth = ten(p, "cone") ? CONE_RANGE_LEVELLED : CONE_RANGE;
        double range = depth * (cast.has(SpellCast.MOD_RANGE) ? 1.3 : 1.0) * cast.radiusFactor();
        float strength = cast.magnitude() * (ten(p, "cone") ? 1F : CONE_STRENGTH);
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        double halfAngle = five(p, "cone") ? CONE_HALF_ANGLE_LEVELLED : CONE_HALF_ANGLE;
        double cos = Math.cos(Math.toRadians(halfAngle));
        for (LivingEntity e : cast.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range),
                e -> e.isAlive() && !e.isSpectator() && e != p)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > range || to.normalize().dot(look) < cos) continue;
            if (!mayHit(cast, e, false) || Spells.isAlly(p, e)) continue;
            if (plain(cast)) Spells.applyBolt(cast.level(), p, p, cast.effect(), strength, e, e.position());
            else hitEntity(cast, e, e.getBoundingBox().getCenter(), strength, p);
        }
        if (damages(cast.effect(), cast.inverted())) dev.agartha.world.Coconuts.shake(cast.level(), eye, range,
                at -> at.subtract(eye).normalize().dot(look) >= cos, p);
        if (cast.effect().equals("grow")) area(cast, eye.add(look.scale(3)), 2, strength, p);
        coneOutline(cast.level(), Spells.particleFor(cast.effect()), eye, look, range, halfAngle);
    }

    /** Edge lines a Cone's outline draws, and the most points on its far rim. */
    static final int CONE_EDGES = 8, CONE_RIM_POINTS = 40;

    /**
     * Draws the Cone's actual reach: {@link #CONE_EDGES} lines along its sides, a ring halfway and a
     * dense rim at the far end, each point placed exactly (no spread), so the area it hit reads at a glance.
     */
    static void coneOutline(ServerLevel level, net.minecraft.core.particles.ParticleOptions particle, Vec3 eye, Vec3 look,
            double range, double halfAngleDegrees) {
        Vec3 axis = look.normalize();
        Vec3 right = axis.cross(Math.abs(axis.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(axis).normalize();
        double tan = Math.tan(Math.toRadians(halfAngleDegrees));
        for (int edge = 0; edge < CONE_EDGES; edge++) {
            double a = edge * 2 * Math.PI / CONE_EDGES;
            Vec3 side = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            for (double d = 1; d <= range; d += 0.6) {
                Vec3 at = eye.add(axis.scale(d)).add(side.scale(d * tan));
                level.sendParticles(particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        for (double d : new double[]{range * 0.5, range}) {
            double radius = d * tan;
            int points = (int) Math.clamp(Math.round(radius * 2 * Math.PI * 1.5), 8, CONE_RIM_POINTS);
            for (int i = 0; i < points; i++) {
                double a = i * 2 * Math.PI / points;
                Vec3 at = eye.add(axis.scale(d)).add(right.scale(Math.cos(a) * radius)).add(up.scale(Math.sin(a) * radius));
                level.sendParticles(particle, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
        // A soft fill along the axis, thickening toward the rim.
        for (int i = 1; i <= (int) range; i++) {
            Vec3 at = eye.add(axis.scale(i));
            double spread = i * tan * 0.5;
            level.sendParticles(particle, at.x, at.y, at.z, 2 + i, spread, spread, spread, 0.01);
        }
    }

    private static @Nullable BlockHitResult runeSpot(ServerPlayer p, SpellCast cast) {
        double reach = cast.has(SpellCast.MOD_RANGE) ? 9 : RUNE_REACH;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getViewVector(1F).scale(reach)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static void placeRune(SpellCast cast, ServerPlayer p) {
        BlockHitResult spot = runeSpot(p, cast);
        if (spot == null) return;
        // One rune per caster (two at Rune 10): a new one removes the oldest.
        List<SpellRune> mine = new ArrayList<>(cast.level().getEntities(AgarthaMagic.SPELL_RUNE.get(),
                r -> p.getUUID().equals(r.caster())));
        mine.sort(Comparator.comparingInt(r -> -r.tickCount));
        int keep = ten(p, "rune") ? 1 : 0;
        for (int i = 0; i < mine.size() - keep; i++) mine.get(i).discard();
        SpellRune rune = AgarthaMagic.SPELL_RUNE.get().create(cast.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (rune == null) return;
        Vec3 at = spot.getLocation().add(Vec3.atLowerCornerOf(spot.getDirection().getUnitVec3i()).scale(0.05));
        rune.setPos(at.x, at.y, at.z);
        int life = ten(p, "rune") ? SpellRune.LIFETIME_LEVELLED : SpellRune.LIFETIME;
        rune.setup(cast, cast.magnitude() * RUNE_STRENGTH, Math.round(life * cast.durationFactor()));
        rune.setCharges(five(p, "rune") ? 2 : 1);
        cast.level().addFreshEntity(rune);
        cast.level().playSound(null, BlockPos.containing(at), AgarthaSounds.cue("spell.mark"), SoundSource.PLAYERS, 0.8F, 1F);
    }

    /** Linger: a zone repeating the spell at 25% every second for 6 s where it landed. */
    public static void linger(SpellCast cast, Vec3 at) {
        if (!cast.has(SpellCast.MOD_LINGER) || SELF_ONLY.contains(cast.effect())) return;
        if (!cast.form().equals("projectile") && !cast.form().equals("ring") && !cast.form().equals("rune")) return;
        SpellZone zone = AgarthaMagic.SPELL_ZONE.get().create(cast.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (zone == null) return;
        zone.setPos(at.x, at.y, at.z);
        zone.setup(cast.without(SpellCast.MOD_LINGER), cast.magnitude() * LINGER_STRENGTH, SpellZone.LIFETIME);
        cast.level().addFreshEntity(zone);
    }

    private static void self(SpellCast cast, ServerPlayer p) {
        ServerLevel level = cast.level();
        String e = cast.effect();
        if (plain(cast)) {
            Spells.applySelf(level, p, e, cast.magnitude());
            return;
        }
        switch (e) {
            case "dash" -> recoil(p, cast.magnitude());
            case "push" -> {
                if (cast.inverted()) {
                    for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4),
                            t -> t != p && !Spells.isAlly(p, t))) push(p, t, p.position(), cast.magnitude(), true);
                } else {
                    skystep(p, cast.magnitude());
                }
            }
            case "hollow_step" -> {
                Vec3 to = hollowStep(p, cast.magnitude(), cast.has(SpellCast.MOD_RANGE));
                if (to == null) return;
                // Hollow Step 10: the step leaves a breath of Shadowstep behind.
                if (ten(p, "hollow_step")) p.addEffect(new MobEffectInstance(AgarthaMagic.SHADOWSTEP, 20, 0, false, false, true));
                level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
                Vec3 motion = p.getDeltaMovement();
                p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), false);
                p.setDeltaMovement(motion);
                p.hurtMarked = true;
                p.resetFallDistance();
                level.sendParticles(ParticleTypes.SQUID_INK, to.x, to.y + 1, to.z, 20, 0.3, 0.6, 0.3, 0.02);
            }
            case "hover" -> {
                if (p.hasEffect(AgarthaMagic.HOVER)) {
                    GlyphEvents.endHover(p);
                } else {
                    // Hover 10: up to three minutes, and quicker across (amplifier 1, read by the client).
                    boolean ten = ten(p, "hover");
                    p.addEffect(new MobEffectInstance(AgarthaMagic.HOVER, Math.min(ticks(cast.magnitude(), cast),
                            (ten ? 180 : 60) * 20), ten ? 1 : 0, false, false, true));
                }
            }
            case "recall" -> recall(cast, p);
            case "homeward" -> homeward(p);
            case "shadowstep" -> shadowstep(cast, p);
            case "rift" -> rift(cast, p);
            case Hindsight.GLYPH -> Hindsight.cast(p);
            case "far_eye" -> farEye(cast, p);
            case "truesight" -> truesight(cast, p);
            case "barrier" -> {
                boolean five = five(p, "barrier");
                barrierRing(cast, p.position(), 3, cast.magnitude() * (five ? 2 : 1),
                        Math.round(6 * 20 * cast.durationFactor() * (five ? 2 : 1)));
            }
            default -> {
                boolean areaSelf = AREA.contains(e) && !(e.equals("reveal") && cast.inverted());
                if ((e.equals("reveal") && !cast.inverted()) || (e.equals("light") && cast.inverted())) {
                    area(cast, p.position(), selfRadius(e) * cast.radiusFactor()
                            * (e.equals("reveal") && five(p, "reveal") ? 1.5 : 1), cast.magnitude(), p);
                } else if (areaSelf && !(e.equals("sense") && cast.inverted())) {
                    area(cast, p.position(), selfRadius(e) * cast.radiusFactor() * areaFactor(cast)
                            * (e.equals("sense") && cast.has(SpellCast.MOD_RANGE) ? 2 : 1)
                            * (e.equals("sense") && five(p, "sense") ? 1.5 : 1), cast.magnitude(), p);
                } else {
                    hitEntity(cast, p, p.position(), cast.magnitude(), p);
                }
            }
        }
        level.sendParticles(Spells.particleFor(e), p.getX(), p.getY() + 1.0, p.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
    }

    private static double selfRadius(String effect) {
        return switch (effect) {
            case "fear" -> 5;
            case "sense" -> 48;
            case "reveal" -> 16;
            case "dawn" -> 6;
            case "light" -> 4;
            default -> 4;
        };
    }

    // ---- Areas ----

    /** Applies the spell over a sphere: area Effects act on the place, others on each target they may reach. */
    public static void area(SpellCast cast, Vec3 center, double radius, float strength, Entity source) {
        ServerLevel level = cast.level();
        String e = cast.effect();
        boolean inv = cast.inverted();
        if (damages(e, inv)) dev.agartha.world.Coconuts.shake(level, center, radius, source);
        switch (e) {
            case "grow" -> grow(cast, center, radius, strength, cast.form().equals("ring") ? 0.7F : 1F);
            case "sense" -> {
                if (inv) forEachTarget(cast, center, radius, t -> veil(cast, t));
                else sense(cast, center, radius);
            }
            case "reveal" -> {
                if (inv) forEachTarget(cast, center, radius, t -> conceal(cast, t));
                else revealArea(cast, center, radius);
            }
            case "dawn" -> dawn(cast, center, radius, strength);
            case "void_collapse" -> voidCollapse(cast, center, radius, strength);
            case "barrier" -> wall(cast, center, strength);
            case "blast" -> blastArea(cast, center, radius, strength, source);
            case "dispel" -> dispelArea(cast, center, radius);
            case "light" -> {
                if (inv) {
                    gloomArea(cast, center, radius);
                } else if (!cast.form().equals("ring")) {
                    Spells.applyBolt(level, source, cast.liveCaster(), "light", strength, null, center);
                } else {
                    forEachTarget(cast, center, radius, t -> Spells.applyBolt(level, source, cast.liveCaster(), e,
                            strength, t, t.position()));
                }
            }
            case "push" -> {
                if (cast.form().equals("rune")) {
                    forEachTarget(cast, center, radius, t -> launch(t, 1.2));
                } else {
                    forEachTarget(cast, center, radius, t -> push(cast.liveCaster(), t, center, strength, inv));
                }
            }
            case "fear" -> forEachTarget(cast, center, radius, t -> fear(cast, t, center, strength));
            default -> forEachTarget(cast, center, radius, t -> {
                if (plain(cast)) Spells.applyBolt(level, source, cast.liveCaster(), e, strength, t, t.position());
                else hitEntity(cast, t, t.getBoundingBox().getCenter(), strength, source);
            });
        }
    }

    private static void forEachTarget(SpellCast cast, Vec3 center, double radius, java.util.function.Consumer<LivingEntity> action) {
        for (LivingEntity t : cast.level().getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(radius),
                t -> t.isAlive() && !t.isSpectator() && t.distanceToSqr(center) <= radius * radius
                        && mayHit(cast, t, true))) {
            action.accept(t);
        }
    }

    static void ringParticles(ServerLevel level, Vec3 c, double radius, String effect) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24;
            level.sendParticles(Spells.particleFor(effect), c.x + Math.cos(a) * radius, c.y + 0.3,
                    c.z + Math.sin(a) * radius, 1, 0.05, 0.1, 0.05, 0.0);
        }
    }

    // ---- On one target ----

    /** The Effect landing on one living thing. */
    public static void hitEntity(SpellCast cast, LivingEntity t, Vec3 at, float strength, Entity source) {
        ServerLevel level = cast.level();
        ServerPlayer c = cast.liveCaster();
        boolean inv = cast.inverted();
        switch (cast.effect()) {
            case "light" -> {
                if (inv) gloom(t);
                else Spells.applyBolt(level, source, c, "light", strength, t, at);
            }
            case "heal" -> {
                if (!inv) Spells.applyBolt(level, source, c, "heal", strength, t, at);
                else if (t.is(EntityTypeTags.UNDEAD)) t.heal(strength);
                else t.addEffect(new MobEffectInstance(MobEffects.WITHER, Math.round(strength) * 20 + 1, 1));
            }
            case "ward" -> {
                if (!inv) Spells.applyBolt(level, source, c, "ward", strength, t, at);
                else t.addEffect(new MobEffectInstance(AgarthaMagic.BANE, ticks(15, cast), 0));
            }
            case "shadow" -> {
                if (!inv) Spells.applyBolt(level, source, c, "shadow", strength, t, at);
                else if (SpellLevels.fearsLight(t)) t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength);
            }
            case "drain" -> {
                if (!inv) Spells.applyBolt(level, source, c, "drain", strength, t, at);
                else if (c != null && t != c) transfuse(c, t, strength);
            }
            case "restore" -> {
                if (inv) {
                    t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength);
                } else {
                    float room = t.getMaxHealth() - t.getHealth();
                    // At Hollowing a caster's own Restore heals them half.
                    float healed = t == c && c != null ? strength * VrilBalance.selfHealFactor(Spells.data(c).stage()) : strength;
                    t.heal(healed);
                    // Restore 5 cures the worst of it; 10 keeps what overflows as absorption.
                    if (five(c, "restore")) {
                        t.removeEffect(MobEffects.POISON);
                        t.removeEffect(MobEffects.WITHER);
                        t.removeEffect(AgarthaMagic.BANE);
                    }
                    if (ten(c, "restore") && healed > room) {
                        t.setAbsorptionAmount(Math.min(RESTORE_ABSORPTION_CAP,
                                Math.max(t.getAbsorptionAmount(), healed - room)));
                    }
                }
            }
            case "grow" -> {
                if (inv) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
                else if (t instanceof AgeableMob baby && baby.isBaby()) baby.ageUp(60 * Math.max(1, Math.round(strength)), true);
                // Grow 10: grown animals are ready to breed.
                else if (ten(c, "grow") && t instanceof net.minecraft.world.entity.animal.Animal animal && animal.canFallInLove()) animal.setInLove(c);
            }
            case "cleanse" -> {
                if (inv) taint(t);
                else cleanse(level, c, t, strength, source);
            }
            case "bless" -> {
                if (inv) {
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks(30, cast), 0));
                    t.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, ticks(30, cast), 0));
                } else {
                    // Bless 5: Regeneration II; Bless 10: the Blessing's Vril doubles (amplifier 1).
                    t.addEffect(new MobEffectInstance(AgarthaMagic.BLESSING, ticks(strength, cast), ten(c, "bless") ? 1 : 0));
                    t.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, five(c, "bless") ? 1 : 0));
                    t.addEffect(new MobEffectInstance(MobEffects.LUCK, ticks(strength, cast), 0));
                }
            }
            case "stride" -> {
                if (inv) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks(10, cast), 1));
                else stride(c, t, ticks(strength, cast));
            }
            case "radiance" -> {
                radiance(level, c, source, t, strength);
                // Radiance 10: the light leaps on to one more enemy close by.
                if (ten(c, "radiance")) {
                    LivingEntity next = nearestOther(cast, t, RADIANCE_LEAP);
                    if (next != null) radiance(level, c, source, next, strength * RADIANCE_LEAP_STRENGTH);
                }
            }
            case "windcut" -> {
                t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength);
                Vec3 from = c != null ? c.position() : at;
                Vec3 away = t.position().subtract(from);
                t.knockback(0.4, -away.x, -away.z);
                // Windcut 10: each cut keeps the caster moving.
                if (c != null && ten(c, "windcut")) c.addEffect(new MobEffectInstance(AgarthaMagic.STRIDE, 60, 0));
            }
            case "truestrike" -> {
                boolean marked = t.hasEffect(AgarthaMagic.MARKED);
                float factor = five(c, "truestrike") ? TRUESTRIKE_MARKED_FACTOR_LEVELLED : TRUESTRIKE_MARKED_FACTOR;
                t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength * (marked ? factor : 1F));
                // Striking true keeps the mark lit; Truestrike 10 marks what it hits.
                if (marked || ten(c, "truestrike")) mark(c, t, 200);
            }
            case "last_light" -> {
                t.addEffect(new MobEffectInstance(AgarthaMagic.LAST_LIGHT, ticks(strength, cast), 0));
                t.getPersistentData().putInt(LAST_LIGHT_LEVEL, SpellLevels.specials(c, "last_light"));
            }
            case "waterstride" -> {
                // Waterstride 5: twice as long, and quick on the water; 10: lava too (amplifier 1).
                int d = ticks(strength, cast) * (five(c, "waterstride") ? 2 : 1);
                t.addEffect(new MobEffectInstance(AgarthaMagic.WATERSTRIDE, d, ten(c, "waterstride") ? 1 : 0));
                if (five(c, "waterstride")) t.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, d, 0));
            }
            case "shadowsight" -> shadowsight(cast, c, t, strength);
            case "tidebreath" -> {
                // Tidebreath 5: Night Vision; 10: twice as long, and Haste to work the seabed.
                int d = ticks(strength, cast) * (ten(c, "tidebreath") ? 2 : 1);
                t.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, d, 0));
                t.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, d, 0));
                t.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, d, 0));
                if (five(c, "tidebreath")) t.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, d, 0));
                if (ten(c, "tidebreath")) t.addEffect(new MobEffectInstance(MobEffects.HASTE, d, 1));
            }
            case "edge" -> {
                // Edge 5: half as sharp again; 10: lasts a minute and each hit mends the wielder.
                t.addEffect(new MobEffectInstance(AgarthaMagic.EDGE, ticks(ten(c, "edge") ? 60 : 20, cast), 0));
                t.getPersistentData().putFloat(GlyphEvents.EDGE_BONUS, strength * (five(c, "edge") ? 1.5F : 1F));
                t.getPersistentData().putBoolean(EDGE_HEAL, ten(c, "edge"));
            }
            case "devour" -> {
                if (c != null) devour(level, c, t);
            }
            case "fear" -> fear(cast, t, c != null ? c.position() : at, strength);
            case "silence" -> silence(cast, t, ticks(strength, cast));
            case "blast" -> {
                blast(level, c, source, t, strength, at);
                if (ten(c, "blast")) {
                    SpellScheduler.after(level, 20, () -> {
                        if (t.isAlive()) blast(level, cast.liveCaster(), t, t, strength * BLAST_AFTERSHOCK, t.position());
                    });
                }
            }
            case "thrall" -> {
                if (c != null) Thralls.bind(c, t, ticks(strength, cast), source);
            }
            case "push" -> push(c, t, c != null ? c.position() : at, strength, inv);
            case "mark" -> {
                if (inv) obscure(c, t);
                else mark(c, t, ticks(strength, cast));
            }
            case "reveal" -> {
                if (inv) conceal(cast, t);
                else if (c != null) describe(c, t);
            }
            case "sense" -> {
                if (inv) veil(cast, t);
            }
            case "dispel" -> dispel(level, c, t);
            case "frost" -> {
                if (inv) {
                    t.setTicksFrozen(0);
                    t.removeEffect(MobEffects.SLOWNESS);
                    t.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks(30, cast), 0));
                } else if (t.canFreeze()) {
                    frost(level, c, source, t, strength);
                    // Frost 10: the cold leaps on to one more enemy close by, at half strength.
                    if (ten(c, "frost")) {
                        LivingEntity next = nearestOther(cast, t, FROST_LEAP);
                        if (next != null && next.canFreeze()) frost(level, c, source, next, strength * 0.5F);
                    }
                }
            }
            case "ember" -> {
                if (inv) {
                    t.clearFire();
                    t.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks(10, cast), 0));
                } else if (!t.fireImmune()) {
                    t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength);
                    // Ember 5: burns twice as long; 10: the flames spread to enemies close by.
                    float burn = 4F * cast.durationFactor() * (five(c, "ember") ? 2F : 1F);
                    t.igniteForSeconds(burn);
                    if (ten(c, "ember")) {
                        forEachTarget(cast, t.position(), EMBER_SPREAD, other -> {
                            if (other != t && !other.fireImmune()) other.igniteForSeconds(burn / 2F);
                        });
                    }
                }
            }
            case "slumber" -> {
                slumber(cast, t, strength);
                // Slumber 10: the sleep spreads to the mobs close by.
                if (ten(c, "slumber")) {
                    forEachTarget(cast, t.position(), SLUMBER_SPREAD, other -> {
                        if (other != t && !(other instanceof Player)) slumber(cast, other, strength);
                    });
                }
            }
            default -> { }
        }
        level.sendParticles(Spells.particleFor(cast.effect()), at.x, at.y, at.z, 10, 0.25, 0.25, 0.25, 0.02);
    }

    /** The Effect landing on a block (Touch, or a bolt that struck one). */
    public static void hitBlock(SpellCast cast, BlockPos pos, @Nullable Direction face, Vec3 at, float strength, Entity source) {
        ServerLevel level = cast.level();
        ServerPlayer c = cast.liveCaster();
        switch (cast.effect()) {
            case "light" -> {
                if (cast.inverted()) gloomArea(cast, at, 3);
                else Spells.applyBolt(level, source, c, "light", strength, null, at);
            }
            case "grow" -> grow(cast, Vec3.atCenterOf(pos), 1.5, strength, 1F);
            case "mark" -> {
                if (c == null || cast.inverted()) return;
                VrilData data = Spells.data(c);
                // Mark 10: six waypoints, each lasting half an hour.
                boolean ten = ten(c, "mark");
                data.addWaypoint(pos.asLong(), level.getGameTime() + Math.round((ten ? 30 : 10) * 60 * 20 * cast.durationFactor()),
                        ten ? 6 : 3);
                c.sendOverlayMessage(Component.translatable("message.agartha.mark.waypoint", pos.getX(), pos.getY(), pos.getZ()));
                Spells.sync(c);
            }
            case "devour" -> {
                if (c != null) devourBlock(level, c, pos);
            }
            case "reveal" -> {
                if (c != null && !cast.inverted()) describeBlock(c, pos);
            }
            case "remembrance" -> {
                if (c != null) remembrance(level, c, pos);
            }
            case "gate" -> {
                if (c != null) gate(cast, c, pos, strength);
            }
            default -> { }
        }
    }

    // ---- Special helpers ----

    public static final double RADIANCE_LEAP = 6, FROST_LEAP = 4, EMBER_SPREAD = 3, SLUMBER_SPREAD = 3;
    public static final float RADIANCE_LEAP_STRENGTH = 0.6F, RESTORE_ABSORPTION_CAP = 6F, BLAST_AFTERSHOCK = 0.5F;

    /** The living thing nearest {@code from} (not it, not the caster) that the spell may hit, within {@code radius}. */
    private static @Nullable LivingEntity nearestOther(SpellCast cast, LivingEntity from, double radius) {
        LivingEntity best = null;
        double bestD = radius * radius;
        for (LivingEntity e : cast.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(radius),
                e -> e != from && e.isAlive() && !e.isSpectator() && mayHit(cast, e, false))) {
            double d = e.distanceToSqr(from);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    private static void radiance(ServerLevel level, @Nullable ServerPlayer c, Entity source, LivingEntity t, float strength) {
        boolean fears = SpellLevels.fearsLight(t);
        float factor = !fears ? 1F : five(c, "radiance") ? RADIANCE_FACTOR_LEVELLED : RADIANCE_FACTOR;
        t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength * factor);
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
        if (fears && five(c, "radiance")) t.igniteForSeconds(3F);
        level.sendParticles(Spells.particleFor("radiance"), t.getX(), t.getY() + t.getBbHeight() / 2, t.getZ(), 8,
                0.2, 0.3, 0.2, 0.02);
    }

    /** What the game's own freezing damage does to a blaze, a magma cube or a strider. */
    private static final float FREEZE_EXTRA = 5F;

    private static void frost(ServerLevel level, @Nullable ServerPlayer c, Entity source, LivingEntity t, float strength) {
        boolean five = five(c, "frost");
        // Magic from the caster, like every other attack spell. The game's freezing damage names no one, and the bosses
        // take only what a player deals. The creatures it hurts most still take as much.
        t.hurtServer(level, level.damageSources().indirectMagic(source, c),
                t.is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES) ? strength * FREEZE_EXTRA : strength);
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, five ? 160 : 80, five ? 2 : 1));
        t.setTicksFrozen(Math.max(t.getTicksFrozen(), t.getTicksRequiredToFreeze() + (five ? 140 : 60)));
    }

    private static void slumber(SpellCast cast, LivingEntity t, float strength) {
        if (boss(t)) return;
        if (t instanceof Player) {
            t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2));
            t.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0));
            return;
        }
        // Slumber 5: half as long again, and the Hollowed sleep as deeply as the rest.
        boolean five = five(cast.liveCaster(), "slumber");
        int d = Math.round(ticks(strength, cast) * (five ? 1.5F : 1F)) / (hollowed(t) && !five ? 2 : 1);
        t.addEffect(new MobEffectInstance(AgarthaMagic.SLUMBER, d, 0));
        if (t instanceof Mob mob) mob.setTarget(null);
    }

    /** Stride; Stride 5 runs faster (amplifier 1); Stride 10 adds Jump Boost and shakes off Slowness. */
    private static void stride(@Nullable ServerPlayer c, LivingEntity t, int ticks) {
        t.addEffect(new MobEffectInstance(AgarthaMagic.STRIDE, ticks, five(c, "stride") ? 1 : 0));
        if (ten(c, "stride")) {
            t.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, ticks, 1));
            t.removeEffect(MobEffects.SLOWNESS);
            t.getPersistentData().putLong(STRIDE_FREE_UNTIL, t.level().getGameTime() + ticks);
        }
    }

    /** Mark: an outline (and, from level 5, the caster's name on it, so their blows land harder). */
    private static void mark(@Nullable ServerPlayer c, LivingEntity t, int ticks) {
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0));
        t.addEffect(new MobEffectInstance(AgarthaMagic.MARKED, ticks, 0));
        if (c != null && five(c, "mark")) t.getPersistentData().putString(MARKED_BY, c.getUUID().toString());
    }

    /** Silence; Silence 5 also leaves a mob deaf to new targets; Silence 10 draws a Vril a second from it. */
    private static void silence(SpellCast cast, LivingEntity t, int ticks) {
        t.addEffect(new MobEffectInstance(AgarthaMagic.SILENCE, ticks, 0));
        ServerPlayer c = cast.liveCaster();
        if (five(c, "silence") && t instanceof Mob mob) {
            mob.setTarget(null);
            t.getPersistentData().putBoolean(SILENCE_DEAF, true);
        }
        if (c == null || !ten(c, "silence")) return;
        ServerLevel level = cast.level();
        java.util.UUID caster = c.getUUID();
        for (int second = 1; second <= ticks / 20; second++) {
            SpellScheduler.after(level, second * 20, () -> {
                if (!t.isAlive() || !t.hasEffect(AgarthaMagic.SILENCE)) return;
                if (!(level.getPlayerByUUID(caster) instanceof ServerPlayer me)) return;
                float drawn = SILENCE_DRAW;
                if (t instanceof ServerPlayer victim) {
                    VrilData theirs = Spells.data(victim);
                    drawn = Math.min(drawn, theirs.vril());
                    theirs.setVril(theirs.vril() - drawn);
                    Spells.sync(victim);
                }
                VrilData mine = Spells.data(me);
                mine.setVril(Math.min(mine.maxVril(), mine.vril() + drawn));
                Spells.sync(me);
                level.sendParticles(Spells.particleFor("drain"), t.getX(), t.getY() + t.getBbHeight(), t.getZ(), 3,
                        0.2, 0.2, 0.2, 0.01);
            });
        }
    }

    public static final float SILENCE_DRAW = 1F;

    // ---- Keeper ----

    private static void cleanse(ServerLevel level, @Nullable ServerPlayer c, LivingEntity t, float strength, Entity source) {
        boolean cured = dev.agartha.entity.CorruptedCreatures.cleanse(t, c);
        if (!cured && SpellLevels.fearsLight(t) && t != c) {
            t.hurtServer(level, level.damageSources().indirectMagic(source, c), strength);
            return;
        }
        boolean five = five(c, "cleanse");
        if (five) {
            cleanseStatus(t);
        } else {
            for (Holder<MobEffect> bad : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.DARKNESS,
                    MobEffects.SLOWNESS, MobEffects.WEAKNESS, MobEffects.MINING_FATIGUE, AgarthaMagic.BANE,
                    AgarthaMagic.FEAR, AgarthaMagic.LURE, AgarthaMagic.SLUMBER, AgarthaMagic.SILENCE)) {
                t.removeEffect(bad);
            }
        }
        // Cleanse 10: nothing harmful takes hold again for a while.
        if (ten(c, "cleanse")) t.getPersistentData().putLong(CLEANSED_UNTIL, level.getGameTime() + CLEANSE_WARD_TICKS);
        if (t instanceof ServerPlayer player) {
            VrilData data = Spells.data(player);
            // No one cleanses themselves alone: on yourself it removes half (all of it, from level 5).
            float amount = strength / 100F * (player == c && !five ? 0.5F : 1F);
            data.setCorruption(Math.max(0F, data.corruption() - amount));
            VrilEvents.updateCorruptionEffect(player, data);
            Spells.sync(player);
        }
    }

    public static final int CLEANSE_WARD_TICKS = 10 * 20;

    private static void taint(LivingEntity t) {
        if (t instanceof ServerPlayer player) {
            Spells.data(player).addCorruption(0.02F);
            Spells.sync(player);
        } else {
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
        }
    }

    private static void grow(SpellCast cast, Vec3 center, double radius, float strength, float chance) {
        ServerLevel level = cast.level();
        BlockPos c = BlockPos.containing(center);
        // Grow 5: a block farther, and each plant grows twice over.
        boolean five = five(cast.liveCaster(), "grow");
        if (five) radius += 1;
        int r = (int) Math.ceil(radius);
        int growths = Math.max(1, Math.round(strength)) * (five ? 2 : 1);
        int done = 0;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
            if (done >= 64) break;
            if (pos.distToCenterSqr(center) > (radius + 0.5) * (radius + 0.5)) continue;
            if (chance < 1F && level.getRandom().nextFloat() > chance) continue;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof VrilCrystalBlock) continue;
            if (cast.inverted()) {
                if (state.getBlock() instanceof CropBlock crop && crop.getAge(state) > 0) {
                    level.setBlock(pos, crop.getStateForAge(crop.getAge(state) - 1), 2);
                    done++;
                } else if (state.getBlock() instanceof SaplingBlock) {
                    level.setBlock(pos, Blocks.DEAD_BUSH.defaultBlockState(), 3);
                    done++;
                }
            } else if (state.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, pos, state)) {
                for (int i = 0; i < growths; i++) {
                    BlockState now = level.getBlockState(pos);
                    if (now.getBlock() instanceof BonemealableBlock nb && nb.isValidBonemealTarget(level, pos, now)) {
                        nb.performBonemeal(level, level.getRandom(), pos, now);
                    }
                }
                level.levelEvent(1505, pos, 15); // bone-meal sparkles
                done++;
            }
        }
        forEachTarget(cast, center, radius, t -> hitEntity(cast, t, t.position(), strength, t));
    }

    private static void dawn(SpellCast cast, Vec3 center, double radius, float strength) {
        ServerLevel level = cast.level();
        SpellScheduler.after(level, 40, () -> {
            for (int pulse = 0; pulse < 6; pulse++) {
                SpellScheduler.after(level, pulse * 10 + 1, () -> {
                    ServerPlayer c = cast.liveCaster();
                    level.sendParticles(Spells.particleFor("light"), center.x, center.y + 1, center.z, 40, radius / 2,
                            radius / 3, radius / 2, 0.05);
                    for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class,
                            new net.minecraft.world.phys.AABB(center, center).inflate(radius),
                            t -> t.isAlive() && t.distanceToSqr(center) <= radius * radius)) {
                        boolean friend = t.getUUID().equals(cast.casterId()) || (c != null && Spells.isAlly(c, t));
                        boolean ten = ten(c, "dawn");
                        if (friend) {
                            t.heal(strength * 0.4F / 6F);
                            cleanseStatus(t);
                            // Dawn 10: the morning stays with allies, and burns what fears it.
                            if (ten) t.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
                        } else if (SpellLevels.fearsLight(t)) {
                            t.hurtServer(level, c != null ? level.damageSources().indirectMagic(c, c) : level.damageSources().magic(), strength / 6F);
                            if (ten) t.igniteForSeconds(3F);
                        }
                    }
                });
            }
            level.playSound(null, BlockPos.containing(center), AgarthaSounds.cue("spell.dome"), SoundSource.PLAYERS, 1F, 1F);
        });
    }

    private static void cleanseStatus(LivingEntity t) {
        for (MobEffectInstance effect : List.copyOf(t.getActiveEffects())) {
            if (effect.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) {
                t.removeEffect(effect.getEffect());
            }
        }
    }

    private static void gloom(LivingEntity t) {
        if (t instanceof Player) t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
        else t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
    }

    private static void gloomArea(SpellCast cast, Vec3 center, double radius) {
        forEachTarget(cast, center, radius, GlyphEffects::gloom);
        for (VrilLight light : cast.level().getEntitiesOfClass(VrilLight.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(radius))) {
            light.discard();
        }
    }

    /** A wall of three Barrier panels across the caster's line of sight at {@code at}. */
    private static void wall(SpellCast cast, Vec3 at, float absorb) {
        ServerPlayer c = cast.liveCaster();
        Vec3 dir = c == null ? new Vec3(1, 0, 0) : new Vec3(at.x - c.getX(), 0, at.z - c.getZ());
        if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(1, 0, 0);
        Vec3 across = new Vec3(-dir.z, 0, dir.x).normalize();
        // Barrier 5: the wall stands twice as long and takes twice the punishment.
        boolean five = five(c, "barrier");
        int life = Math.round(10 * 20 * cast.durationFactor() * (five ? 2 : 1));
        for (int i = -1; i <= 1; i++) barrier(cast, at.add(across.scale(i)), absorb * (five ? 2 : 1), life);
    }

    private static void barrierRing(SpellCast cast, Vec3 center, double radius, float absorb, int life) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2 / 12;
            barrier(cast, center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), absorb, life);
        }
    }

    private static void barrier(SpellCast cast, Vec3 at, float absorb, int life) {
        SpellBarrier panel = AgarthaMagic.SPELL_BARRIER.get().create(cast.level(),
                net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (panel == null) return;
        panel.setPos(at.x, at.y, at.z);
        panel.setup(cast, 0F, life);
        panel.setAbsorb(absorb);
        panel.setThorns(ten(cast.liveCaster(), "barrier"));
        cast.level().addFreshEntity(panel);
    }

    // ---- Hollow ----

    private static void transfuse(ServerPlayer c, LivingEntity t, float strength) {
        float give = Math.min(strength, c.getHealth() - 1F);
        if (give <= 0F) return;
        c.setHealth(c.getHealth() - give);
        t.heal(give);
    }

    /** Devour 5: half as much Vril again from everything; 10: it no longer corrupts. */
    private static float devourGain(ServerPlayer c, float gain) {
        float g = gain * (five(c, "devour") ? 1.5F : 1F);
        VrilItemEvents.devoured(c, g);
        return g;
    }

    private static float devourCorruption(ServerPlayer c, float corruption) {
        return ten(c, "devour") ? 0F : corruption;
    }

    private static void devour(ServerLevel level, ServerPlayer c, LivingEntity t) {
        VrilData data = Spells.data(c);
        float gain;
        if (t instanceof ServerPlayer victim) {
            t.hurtServer(level, level.damageSources().indirectMagic(c, c), 2F);
            VrilData theirs = Spells.data(victim);
            gain = Math.min(6F, theirs.vril());
            theirs.setVril(theirs.vril() - gain);
            Spells.sync(victim);
        } else if (hollowed(t)) {
            t.hurtServer(level, level.damageSources().indirectMagic(c, c), 3F);
            gain = 10F;
        } else {
            t.hurtServer(level, level.damageSources().indirectMagic(c, c), 2F);
            gain = 4F;
        }
        data.setVril(Math.min(data.maxVril(), data.vril() + devourGain(c, gain)));
        data.addCorruption(devourCorruption(c, 0.01F));
        Spells.sync(c);
    }

    private static void devourBlock(ServerLevel level, ServerPlayer c, BlockPos pos) {
        VrilData data = Spells.data(c);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof VrilCrystalBlock && VrilCrystalBlock.charged(state)
                && !dev.agartha.world.structure.AtlantisCity.socketed(level, pos)) {
            VrilCrystalBlock.drain(level, pos);
            data.setVril(Math.min(data.maxVril(), data.vril() + devourGain(c, 25F)));
            data.addCorruption(devourCorruption(c, 0.01F));
        } else if (state.getBlock() instanceof DeadVaelRootsBlock) {
            level.destroyBlock(pos, false);
            data.setVril(Math.min(data.maxVril(), data.vril() + devourGain(c, 5F)));
            data.addCorruption(devourCorruption(c, 0.02F));
        } else {
            return;
        }
        level.playSound(null, pos, AgarthaSounds.cue("spell.devour"), SoundSource.PLAYERS, 0.8F, 1F);
        Spells.sync(c);
    }

    /** Fear (or, inverted, Lure) on one mob; players are shaken instead. Bosses are immune. */
    private static void fear(SpellCast cast, LivingEntity t, Vec3 center, float strength) {
        if (boss(t)) return;
        // Fear 5: half as long again, and as long on the Hollowed; 10: the frightened are weakened.
        ServerPlayer c = cast.liveCaster();
        boolean five = five(c, "fear");
        int d = Math.round(ticks(strength, cast) * (five ? 1.5F : 1F)) / (hollowed(t) && !five ? 2 : 1);
        if (!cast.inverted() && ten(c, "fear")) t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, d, 1));
        if (t instanceof Player) {
            if (!cast.inverted()) {
                t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, d, 0));
            }
            return;
        }
        t.addEffect(new MobEffectInstance(cast.inverted() ? AgarthaMagic.LURE : AgarthaMagic.FEAR, d, 0));
        t.getPersistentData().putDouble(GlyphEvents.FEAR_X, center.x);
        t.getPersistentData().putDouble(GlyphEvents.FEAR_Y, center.y);
        t.getPersistentData().putDouble(GlyphEvents.FEAR_Z, center.z);
        if (t instanceof Mob mob) mob.setTarget(null);
        if (t instanceof PathfinderMob mob) GlyphEvents.steer(mob, center, cast.inverted());
    }

    private static void blast(ServerLevel level, @Nullable ServerPlayer c, Entity source, LivingEntity t, float dmg, Vec3 from) {
        t.hurtServer(level, level.damageSources().indirectMagic(source, c), dmg);
        Vec3 away = t.position().subtract(from);
        t.knockback(1.5, -away.x, -away.z);
        level.sendParticles(ParticleTypes.EXPLOSION, t.getX(), t.getY() + 1, t.getZ(), 1, 0, 0, 0, 0);
    }

    private static void blastArea(SpellCast cast, Vec3 center, double radius, float strength, Entity source) {
        blastArea(cast, center, radius, strength, source, true);
    }

    private static void blastArea(SpellCast cast, Vec3 center, double radius, float strength, Entity source, boolean first) {
        ServerLevel level = cast.level();
        ServerPlayer c = cast.liveCaster();
        boolean ring = cast.form().equals("ring");
        forEachTarget(cast, center, radius, t -> {
            double falloff = ring ? 1 : 1 - 0.5 * Math.min(1, Math.sqrt(t.distanceToSqr(center)) / Math.max(0.1, radius));
            blast(level, c, source, t, (float) (strength * falloff), center);
        });
        // Blast 5 spares the caster the Ring's backlash; Blast 10 follows with an aftershock.
        if (first && ring && c != null && !five(c, "blast")) c.hurtServer(level, level.damageSources().magic(), 2F);
        if (first && ten(c, "blast")) {
            SpellScheduler.after(level, 20, () -> blastArea(cast, center, radius, strength * BLAST_AFTERSHOCK, source, false));
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.playSound(null, BlockPos.containing(center), AgarthaSounds.cue("spell.blast"), SoundSource.PLAYERS, 1F, 1F);
    }

    private static void voidCollapse(SpellCast cast, Vec3 center, double radius, float strength) {
        ServerLevel level = cast.level();
        ServerPlayer caster = cast.liveCaster();
        if (caster != null) {
            VrilData data = Spells.data(caster);
            // Void Collapse 5: the scar heals in half the time.
            data.setVoidScarUntil(level.getGameTime() + (five(caster, "void_collapse") ? 5 : 10) * 60 * 20);
            data.updateScar(level.getGameTime());
            Spells.sync(caster);
        }
        SpellScheduler.after(level, 40, () -> {
            for (int pulse = 0; pulse < 6; pulse++) {
                SpellScheduler.after(level, pulse * 10 + 1, () -> {
                    ServerPlayer c = cast.liveCaster();
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y, center.z, 60, radius / 2,
                            radius / 2, radius / 2, 0.1);
                    for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class,
                            new net.minecraft.world.phys.AABB(center, center).inflate(radius),
                            t -> t.isAlive() && t.distanceToSqr(center) <= radius * radius && !untouchable(t))) {
                        Vec3 in = center.subtract(t.position()).normalize().scale(0.35);
                        t.setDeltaMovement(t.getDeltaMovement().add(in));
                        t.hurtMarked = true;
                        boolean friend = t.getUUID().equals(cast.casterId()) || (c != null && Spells.isAlly(c, t));
                        // Credited to the caster, so it counts against bosses (which take only players' hits).
                        if (!friend) t.hurtServer(level, c != null ? level.damageSources().indirectMagic(c, c) : level.damageSources().magic(), strength / 6F);
                    }
                });
            }
            level.playSound(null, BlockPos.containing(center), AgarthaSounds.cue("spell.quake"), SoundSource.PLAYERS, 1F, 1F);
        });
    }

    // ---- Wayfarer ----

    /** Shadowstep: a breath in the shadows, untouchable and quick. Levels 5 and 10 lengthen it and
     *  add speed; at level 10 the mobs hunting the caster lose them. */
    private static void shadowstep(SpellCast cast, ServerPlayer p) {
        int rank = SpellLevels.shadowstepRank(p);
        int ticks = Math.max(10, Math.round(SpellLevels.shadowstepTicks(rank, cast.magnitude()) * cast.durationFactor()));
        p.addEffect(new MobEffectInstance(AgarthaMagic.SHADOWSTEP, ticks, rank, false, false, true));
        ServerLevel level = cast.level();
        if (ten(p, "shadowstep")) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p)) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
        }
        level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 24, 0.3, 0.6, 0.3, 0.02);
        level.playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.mirror"), SoundSource.PLAYERS, 0.8F, 1F);
    }

    private static void recoil(ServerPlayer p, float magnitude) {
        double speed = Math.min(magnitude, VrilBalance.DASH_MAX_SPEED);
        Vec3 back = new Vec3(-p.getLookAngle().x, 0, -p.getLookAngle().z);
        if (back.lengthSqr() > 1.0E-6) back = back.normalize().scale(speed);
        p.setDeltaMovement(p.getDeltaMovement().scale(0.2).add(back.x, 0.3, back.z));
        p.hurtMarked = true;
        p.resetFallDistance();
    }

    /** Skystep: a controlled leap of about six blocks (more with Power; half as high again from Push 5); a fall
     *  below where it began still hurts. */
    private static void skystep(ServerPlayer p, float magnitude) {
        launch(p, Math.min(five(p, "push") ? 2.0 : 1.6, 0.66 * magnitude * (five(p, "push") ? 1.5 : 1.0)));
    }

    private static void launch(LivingEntity t, double up) {
        t.setDeltaMovement(t.getDeltaMovement().x, up, t.getDeltaMovement().z);
        t.hurtMarked = true;
        t.resetFallDistance();
        GlyphEvents.startLeap(t);
    }

    private static void push(@Nullable ServerPlayer c, LivingEntity t, Vec3 from, float strength, boolean pull) {
        // Every shove hurts a little; Push 5 shoves half as hard again; Push 10 hurts more and staggers.
        if (five(c, "push")) strength *= 1.5F;
        if (!pull && t != c && t.level() instanceof ServerLevel level) {
            boolean ten = ten(c, "push");
            t.hurtServer(level, level.damageSources().indirectMagic(c, c), ten ? PUSH_DAMAGE_LEVELLED : PUSH_DAMAGE);
            if (ten) t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1));
        }
        Vec3 d = t.position().subtract(from);
        if (pull) {
            Vec3 in = d.scale(-1).normalize().scale(0.5 * strength);
            t.setDeltaMovement(t.getDeltaMovement().add(in.x, 0.2, in.z));
        } else {
            t.knockback(strength, -d.x, -d.z);
        }
        t.hurtMarked = true;
    }

    /** Damage a Push shove deals to what it shoves, and at level 10. */
    public static final float PUSH_DAMAGE = 2F, PUSH_DAMAGE_LEVELLED = 4F;

    private static void recall(SpellCast cast, ServerPlayer p) {
        ServerLevel level = cast.level();
        VrilData data = Spells.data(p);
        long day = level.getOverworldClockTime() / 24000L;
        String dim = level.dimension().identifier().toString();
        boolean anchored = dim.equals(data.recallDimension()) && data.recallDay() >= day - 1;
        if (p.isShiftKeyDown() || !anchored) {
            data.setRecall(dim, p.blockPosition().asLong(), day);
            p.sendOverlayMessage(Component.translatable("message.agartha.recall.anchor"));
            Spells.sync(p);
            return;
        }
        boolean free = p.getAbilities().instabuild;
        if (!free && !data.spend(15F)) {
            p.sendOverlayMessage(Component.translatable("message.agartha.recall.no_vril"));
            return;
        }
        Spells.sync(p);
        Vec3 start = p.position();
        float health = p.getHealth();
        p.sendOverlayMessage(Component.translatable("message.agartha.recall.channel"));
        // Recall 5: half the stand (1.5 s) and half the cooldown.
        boolean five = five(p, "recall");
        int stepTicks = five ? 5 : 10;
        for (int i = 1; i <= 6; i++) {
            final int step = i;
            SpellScheduler.after(level, i * stepTicks, () -> {
                if (!p.isAlive() || p.isRemoved() || p.level() != level) return;
                if (p.getPersistentData().getBooleanOr("agartha.recall_broken", false)) return;
                if (p.position().distanceToSqr(start) > 0.25 || p.getHealth() < health) {
                    p.getPersistentData().putBoolean("agartha.recall_broken", true);
                    data.setVril(Math.min(data.maxVril(), data.vril() + (free ? 0F : 15F)));
                    Spells.sync(p);
                    p.sendOverlayMessage(Component.translatable("message.agartha.recall.broken"));
                    return;
                }
                level.sendParticles(Spells.particleFor("ward"), p.getX(), p.getY() + 0.2, p.getZ(), 8, 0.4, 0.1, 0.4, 0.01);
                if (step == 6) {
                    BlockPos to = BlockPos.of(data.recallPos());
                    // Recall 10: allies standing close come along.
                    List<LivingEntity> company = ten(p, "recall")
                            ? level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3),
                                    e -> e != p && e.isAlive() && Spells.isAlly(p, e))
                            : List.of();
                    p.teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
                    p.resetFallDistance();
                    for (LivingEntity ally : company) {
                        ally.teleportTo(level, to.getX() + 0.5, to.getY(), to.getZ() + 0.5, Set.of(), ally.getYRot(),
                                ally.getXRot(), true);
                        ally.resetFallDistance();
                    }
                    Identifier recall = Mastery.id("recall");
                    long cooldown = Math.max(VrilBalance.MIN_CAST_COOLDOWN, Math.round(VrilBalance.RECALL_COOLDOWN
                            * Mastery.cooldown(data, recall, recall) * (five ? 0.5F : 1F)));
                    data.setCooldownUntil(recall, level.getGameTime() + cooldown);
                    Spells.sync(p);
                    level.playSound(null, to, AgarthaSounds.cue("spell.blink"), SoundSource.PLAYERS, 0.8F, 1F);
                }
            });
        }
        SpellScheduler.after(level, 6 * stepTicks + 1, () -> p.getPersistentData().remove("agartha.recall_broken"));
    }

    // ---- Homeward ----

    /** Where Homeward would carry {@code p}: their bed or respawn anchor, else the world spawn,
     *  as respawning would (an anchor's charge is not used). */
    static net.minecraft.world.level.portal.TeleportTransition homewardTarget(ServerPlayer p) {
        return p.findRespawnPositionAndUseSpawnBlock(false, e -> { });
    }

    /** Why Homeward can't go now, or null: never out of a dream, and into another dimension only at level 10. */
    static @Nullable String homewardRefusal(ServerPlayer p) {
        if (dev.agartha.boss.DreamEncounterManager.inDream(p)) return "message.agartha.homeward.dream";
        if (homewardTarget(p).newLevel() != p.level() && !ten(p, "homeward")) return "message.agartha.homeward.other_world";
        return null;
    }

    /** Homeward: at once to the caster's bed or respawn point (the world spawn without one). */
    private static void homeward(ServerPlayer p) {
        if (homewardRefusal(p) != null) return;
        var to = homewardTarget(p);
        ServerLevel from = p.level();
        from.sendParticles(Spells.particleFor("homeward"), p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        from.playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.blink"), SoundSource.PLAYERS, 0.8F, 1F);
        p.stopRiding();
        p.teleport(to);
        p.resetFallDistance();
        to.newLevel().sendParticles(Spells.particleFor("homeward"), p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        to.newLevel().playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.blink"), SoundSource.PLAYERS, 0.8F, 1F);
        p.sendOverlayMessage(Component.translatable(to.missingRespawnBlock()
                ? "message.agartha.homeward.no_bed" : "message.agartha.homeward.arrived"));
    }

    /** The node a Rift would carry the player to, or null when there is no line here or none that way. */
    static @Nullable Vec3 riftTarget(ServerPlayer p) {
        ServerLevel level = p.level();
        // Rift 5 also answers a weaker line.
        float needs = five(p, "rift") ? 0.25F : 0.5F;
        if (!level.dimension().equals(VrilField.AGARTHA) || VrilField.strength(level, p.blockPosition()) < needs) return null;
        dev.agartha.world.Leylines lines = dev.agartha.world.Leylines.forSeed(level.getSeed());
        int cx = Math.floorDiv(p.getBlockX(), dev.agartha.world.Leylines.CELL);
        int cz = Math.floorDiv(p.getBlockZ(), dev.agartha.world.Leylines.CELL);
        Vec3 look = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize();
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                dev.agartha.world.Leylines.Node n = lines.node(cx + dx, cz + dz);
                Vec3 to = new Vec3(n.x() - p.getX(), 0, n.z() - p.getZ());
                double d = to.length();
                if (d < 32 || d > 1000 || to.normalize().dot(look) < Math.cos(Math.toRadians(45))) continue;
                if (d < bestD) {
                    bestD = d;
                    best = new Vec3(n.x(), p.getY(), n.z());
                }
            }
        }
        return best;
    }

    private static void rift(SpellCast cast, ServerPlayer p) {
        Vec3 node = riftTarget(p);
        if (node == null) return;
        ServerLevel level = cast.level();
        p.setInvulnerable(true);
        p.getPersistentData().putBoolean(GlyphEvents.RIFTING, true);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 70, 0, false, false));
        level.sendParticles(Spells.particleFor("ward"), p.getX(), p.getY() + 1, p.getZ(), 40, 0.4, 0.8, 0.4, 0.1);
        // Rift 10: the ride is over in half a second, and the rider arrives running.
        boolean ten = ten(p, "rift");
        SpellScheduler.after(level, ten ? 10 : 60, () -> {
            p.setInvulnerable(false);
            p.getPersistentData().remove(GlyphEvents.RIFTING);
            if (!p.isAlive() || p.level() != level) return;
            Vec3 to = safeSpot(level, BlockPos.containing(node));
            p.teleportTo(level, to.x, to.y, to.z, Set.of(), p.getYRot(), p.getXRot(), true);
            p.resetFallDistance();
            if (ten) p.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 1));
            level.sendParticles(Spells.particleFor("ward"), to.x, to.y + 1, to.z, 40, 0.4, 0.8, 0.4, 0.1);
        });
    }

    /** A spot near {@code around} where a player can stand: solid below, two free blocks above. */
    static Vec3 safeSpot(ServerLevel level, BlockPos around) {
        level.getChunk(around);
        for (int dy = 0; dy <= 96; dy++) {
            for (int sign : new int[] {1, -1}) {
                BlockPos at = around.offset(0, dy * sign, 0);
                if (at.getY() <= level.getMinY() || at.getY() >= level.getMaxY()) continue;
                if (level.getBlockState(at.below()).isSolid() && level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                        && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
                    return Vec3.atBottomCenterOf(at);
                }
            }
        }
        return Vec3.atBottomCenterOf(level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, around));
    }

    /** Hollow Step's landing: the farthest dark, free spot up to {@code distance} ahead, through at most
     *  two solid blocks; null when there is none (or every free spot is lit). Its lesson dream is
     *  forgiving: the step goes level wherever the caster looks, light never holds them, and a wall
     *  met at a slant may count as up to four blocks. */
    static @Nullable Vec3 hollowStep(ServerPlayer p, float distance, boolean range) {
        // Hollow Step 5 reaches half as far again; 10 steps into lit places as well.
        double max = distance * (five(p, "hollow_step") ? 1.5 : 1.0) * (range ? 1.3 : 1.0);
        boolean lesson = dev.agartha.boss.DreamLessons.stepLesson(p);
        boolean anyLight = lesson || ten(p, "hollow_step");
        Vec3 look = lesson ? Vec3.directionFromRotation(0F, p.getYRot()) : p.getLookAngle();
        ServerLevel level = p.level();
        Vec3 feet = p.position();
        int solid = 0;
        Vec3 best = null;
        BlockPos last = null;
        for (double d = 0.5; d <= max; d += 0.5) {
            Vec3 at = feet.add(look.scale(d));
            BlockPos pos = BlockPos.containing(at.x, at.y + 0.5, at.z);
            if (!pos.equals(last)) {
                last = pos;
                if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                    if (++solid > (lesson ? 4 : 2)) break;
                    continue;
                }
            }
            Vec3 delta = at.subtract(feet);
            if (level.noCollision(p, p.getBoundingBox().move(delta))
                    && (anyLight || level.getBrightness(LightLayer.BLOCK, BlockPos.containing(at)) <= 7)) {
                best = at;
            }
        }
        return best != null && best.distanceToSqr(feet) >= 4 ? best : null;
    }

    /** Hollow Step's base reach in blocks (its magnitude), used to check before the cast. */
    static final float HOLLOW_STEP_REACH = 12F;

    // ---- Seeker ----

    private static void sense(SpellCast cast, Vec3 center, double radius) {
        ServerLevel level = cast.level();
        ServerPlayer c = cast.liveCaster();
        if (c == null) return;
        List<BlockPos> found = scan(level, BlockPos.containing(center), (int) radius,
                s -> (s.getBlock() instanceof VrilCrystalBlock && VrilCrystalBlock.charged(s)) || s.getBlock() instanceof WayshrineBlock);
        found.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(center)));
        // Sense 5: the outlines hold for half a minute.
        int shown = Highlights.show(level, found, Math.round((five(c, "sense") ? 30 : 10) * 20 * cast.durationFactor()));
        if (level.dimension().equals(VrilField.AGARTHA)) {
            dev.agartha.world.Leylines lines = dev.agartha.world.Leylines.forSeed(level.getSeed());
            double[] near = lines.nearestPoint(center.x, center.z);
            if (near != null) {
                Vec3 to = new Vec3(near[0] - center.x, 0, near[1] - center.z);
                double d = to.length();
                Vec3 dir = d < 1 ? Vec3.ZERO : to.scale(1 / d);
                for (int i = 1; i <= Math.min(16, (int) d); i++) {
                    level.sendParticles(c, ParticleTypes.END_ROD, true, true, center.x + dir.x * i, center.y + 1,
                            center.z + dir.z * i, 1, 0, 0, 0, 0);
                }
                c.sendSystemMessage(Component.translatable("message.agartha.sense.line", Math.round(d)));
            }
            // Sense 10: the way to the nearest leyline node not yet visited.
            if (ten(c, "sense")) senseNode(level, c, center, lines);
        }
        c.sendOverlayMessage(Component.translatable("message.agartha.sense.found", shown));
    }

    /** Points {@code c} toward the nearest leyline node they haven't visited, within two cells. */
    private static void senseNode(ServerLevel level, ServerPlayer c, Vec3 center, dev.agartha.world.Leylines lines) {
        VrilData data = Spells.data(c);
        int cx = Math.floorDiv((int) Math.floor(center.x), dev.agartha.world.Leylines.CELL);
        int cz = Math.floorDiv((int) Math.floor(center.z), dev.agartha.world.Leylines.CELL);
        dev.agartha.world.Leylines.Node best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                dev.agartha.world.Leylines.Node n = lines.node(cx + dx, cz + dz);
                if (data.visitedNode(n.cx(), n.cz())) continue;
                double d = Math.hypot(n.x() - center.x, n.z() - center.z);
                if (d < bestD) {
                    bestD = d;
                    best = n;
                }
            }
        }
        if (best == null) return;
        Vec3 dir = new Vec3(best.x() - center.x, 0, best.z() - center.z).normalize();
        for (int i = 2; i <= 12; i++) {
            level.sendParticles(c, ParticleTypes.SOUL_FIRE_FLAME, true, true, center.x + dir.x * i, center.y + 1.4,
                    center.z + dir.z * i, 1, 0, 0, 0, 0);
        }
        c.sendSystemMessage(Component.translatable("message.agartha.sense.node", Math.round(bestD),
                Component.translatable("direction.agartha." + compass(dir))));
    }

    /** The eight-point compass name of a horizontal direction (north is -Z). */
    static String compass(Vec3 dir) {
        double angle = Math.toDegrees(Math.atan2(dir.x, -dir.z));
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return names[Math.floorMod((int) Math.round(angle / 45.0), 8)];
    }

    private static void veil(SpellCast cast, LivingEntity t) {
        t.addEffect(new MobEffectInstance(AgarthaMagic.VEIL, ticks(10, cast), 0));
    }

    private static void obscure(@Nullable ServerPlayer c, LivingEntity t) {
        t.removeEffect(MobEffects.GLOWING);
        t.removeEffect(AgarthaMagic.MARKED);
        if (c != null && t instanceof Mob mob && mob.getTarget() == c) mob.setTarget(null);
    }

    private static void conceal(SpellCast cast, LivingEntity t) {
        t.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks(10, cast), 0));
    }

    private static void revealArea(SpellCast cast, Vec3 center, double radius) {
        ServerLevel level = cast.level();
        List<BlockPos> found = new ArrayList<>();
        BlockPos c = BlockPos.containing(center);
        int r = (int) Math.ceil(radius);
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if ((be instanceof Container || be instanceof SpawnerBlockEntity)
                            && be.getBlockPos().distToCenterSqr(center) <= radius * radius) {
                        found.add(be.getBlockPos());
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(center)));
        ServerPlayer p = cast.liveCaster();
        // Reveal 5: the outlines hold for half a minute.
        int shown = Highlights.show(level, found, Math.round((five(p, "reveal") ? 30 : 15) * 20 * cast.durationFactor()));
        if (p != null) p.sendOverlayMessage(Component.translatable("message.agartha.reveal.found", shown));
    }

    /** Touch Reveal on a mob: its health, armour and drops. */
    private static void describe(ServerPlayer c, LivingEntity t) {
        String drops = t.getLootTable().map(k -> k.identifier().toString()).orElse("-");
        c.sendSystemMessage(Component.translatable("message.agartha.reveal.mob", t.getDisplayName(),
                Math.round(t.getHealth()), Math.round(t.getMaxHealth()), t.getArmorValue(), drops));
    }

    /** Touch Reveal on a block: a container's contents, without opening it. */
    private static void describeBlock(ServerPlayer c, BlockPos pos) {
        BlockEntity be = c.level().getBlockEntity(pos);
        if (be instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) {
            // Reveal 10 reads even a chest nobody has opened: its loot is rolled as if it had been.
            if (!ten(c, "reveal")) {
                c.sendSystemMessage(Component.translatable("message.agartha.reveal.unopened"));
                return;
            }
            loot.unpackLootTable(c);
        }
        if (!(be instanceof Container container)) {
            c.sendOverlayMessage(Component.translatable("message.agartha.reveal.nothing"));
            return;
        }
        java.util.Map<net.minecraft.world.item.Item, Integer> counts = new java.util.LinkedHashMap<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            var stack = container.getItem(i);
            if (!stack.isEmpty()) counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        if (counts.isEmpty()) {
            c.sendSystemMessage(Component.translatable("message.agartha.reveal.empty"));
            return;
        }
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        int n = 0;
        for (var e : counts.entrySet()) {
            if (n++ > 0) list.append(", ");
            if (n > 10) {
                list.append("…");
                break;
            }
            list.append(Component.literal(e.getValue() + "× ")).append(e.getKey().getDefaultInstance().getHoverName());
        }
        c.sendSystemMessage(Component.translatable("message.agartha.reveal.contents", list));
    }

    /** Remembrance: a short vision at a structure, and the journal's attunement the first time. */
    private static void remembrance(ServerLevel level, ServerPlayer c, BlockPos pos) {
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, h -> true);
        if (start == null || !start.isValid()) {
            c.sendOverlayMessage(Component.translatable("message.agartha.remembrance.nothing"));
            return;
        }
        Identifier id = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getKey(start.getStructure());
        String key = "message.agartha.remembrance." + (id == null ? "generic" : id.getPath());
        c.sendSystemMessage(Component.translatableWithFallback(key,
                Component.translatable("message.agartha.remembrance.generic").getString()).withStyle(net.minecraft.ChatFormatting.ITALIC));
        Vec3 at = Vec3.atBottomCenterOf(pos.above());
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI * 2 / 3;
            level.sendParticles(ParticleTypes.SOUL, at.x + Math.cos(a) * 1.5, at.y + 0.5, at.z + Math.sin(a) * 1.5,
                    30, 0.15, 0.8, 0.15, 0.01);
        }
        // Remembrance 5: the vision shows where the place kept its things.
        if (five(c, "remembrance")) {
            List<BlockPos> stores = new ArrayList<>();
            var box = start.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    if (!level.hasChunk(cx, cz)) continue;
                    for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                        if (be instanceof Container && start.getPieces().stream()
                                .anyMatch(piece -> piece.getBoundingBox().isInside(be.getBlockPos()))) stores.add(be.getBlockPos());
                    }
                }
            }
            Highlights.show(level, stores, 30 * 20);
        }
        VrilData data = Spells.data(c);
        if (data.remember(start.getChunkPos().pack())) {
            // Remembrance 10: a first vision teaches three times as much.
            int attunement = ten(c, "remembrance") ? 3 : 1;
            data.addAttunement(attunement);
            c.sendSystemMessage(Component.translatable("message.agartha.remembrance.attunement", attunement));
            Spells.sync(c);
        }
    }

    /** Where a Gate from the shrine at {@code shrine} leads: the next lit shrine this player kindled. */
    static @Nullable BlockPos gateDestination(ServerPlayer p, BlockPos shrine, boolean advance) {
        ServerLevel level = p.level();
        BlockState state = level.getBlockState(shrine);
        if (!(state.getBlock() instanceof WayshrineBlock) || !state.getValue(WayshrineBlock.LIT)) return null;
        String dim = level.dimension().identifier().toString();
        List<String> keys = Spells.data(p).kindledShrineKeys();
        if (!keys.contains(dim + "@" + shrine.asLong())) return null;
        List<BlockPos> others = new ArrayList<>();
        for (String key : keys) {
            int at = key.lastIndexOf('@');
            if (at < 0 || !key.substring(0, at).equals(dim)) continue;
            BlockPos pos = BlockPos.of(Long.parseLong(key.substring(at + 1)));
            if (pos.equals(shrine)) continue;
            BlockState s = level.getBlockState(pos);
            if (s.getBlock() instanceof WayshrineBlock && s.getValue(WayshrineBlock.LIT)) others.add(pos);
        }
        if (others.isEmpty()) return null;
        int index = p.getPersistentData().getIntOr("agartha.gate_index", 0);
        if (advance) p.getPersistentData().putInt("agartha.gate_index", index + 1);
        return others.get(Math.floorMod(index, others.size()));
    }

    private static void gate(SpellCast cast, ServerPlayer p, BlockPos shrine, float seconds) {
        BlockPos other = gateDestination(p, shrine, true);
        if (other == null) return;
        ServerLevel level = cast.level();
        double distance = Math.sqrt(shrine.distSqr(other));
        // Gate 5: distance costs nothing more, and the gates stay open twice as long.
        boolean five = five(p, "gate");
        float extra = five ? 0F : Math.min(70F, (float) (distance / 100.0));
        VrilData data = Spells.data(p);
        if (!p.getAbilities().instabuild && extra > 0F && !data.spend(extra)) {
            p.sendOverlayMessage(Component.translatable("message.agartha.gate.no_vril", Math.round(extra)));
            return;
        }
        Vec3 here = besideShrine(level, shrine, p.position());
        Vec3 there = besideShrine(level, other, Vec3.atCenterOf(other).add(2, 0, 0));
        int life = Math.round(seconds * 20 * cast.durationFactor() * (five ? 2 : 1));
        spawnGate(cast, here, shrine, other, there.add(0, 0, 1.5), life);
        spawnGate(cast, there, other, shrine, here.add(0, 0, 1.5), life);
        p.sendSystemMessage(Component.translatable("message.agartha.gate.open", other.getX(), other.getY(), other.getZ(),
                Math.round(distance)));
        Spells.sync(p);
    }

    private static Vec3 besideShrine(ServerLevel level, BlockPos shrine, Vec3 toward) {
        Vec3 dir = new Vec3(toward.x - shrine.getX() - 0.5, 0, toward.z - shrine.getZ() - 0.5);
        if (dir.lengthSqr() < 0.01) dir = new Vec3(1, 0, 0);
        dir = dir.normalize().scale(2.5);
        return safeSpot(level, BlockPos.containing(shrine.getX() + 0.5 + dir.x, shrine.getY(), shrine.getZ() + 0.5 + dir.z));
    }

    private static void spawnGate(SpellCast cast, Vec3 at, BlockPos shrine, BlockPos other, Vec3 exit, int life) {
        SpellGate gate = AgarthaMagic.SPELL_GATE.get().create(cast.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (gate == null) return;
        gate.setPos(at.x, at.y, at.z);
        gate.setup(cast, 0F, life);
        gate.link(shrine, other, exit);
        cast.level().addFreshEntity(gate);
    }

    /** Far Eye's point: the waypoint or kindled shrine (same dimension, within 1,000) most in line with the look. */
    static @Nullable Vec3 farEyeTarget(ServerPlayer p) {
        // The Seeker's lesson dream: straight above the labyrinth.
        Vec3 lesson = dev.agartha.boss.DreamLessons.visionPoint(p);
        if (lesson != null) return lesson;
        ServerLevel level = p.level();
        VrilData data = Spells.data(p);
        List<BlockPos> points = new ArrayList<>();
        data.pruneWaypoints(level.getGameTime());
        for (long[] w : data.waypoints()) points.add(BlockPos.of(w[0]));
        String dim = level.dimension().identifier().toString();
        for (String key : data.kindledShrineKeys()) {
            int at = key.lastIndexOf('@');
            if (at > 0 && key.substring(0, at).equals(dim)) points.add(BlockPos.of(Long.parseLong(key.substring(at + 1))));
        }
        Vec3 look = p.getLookAngle();
        Vec3 best = null;
        double bestDot = -2;
        for (BlockPos pos : points) {
            Vec3 to = Vec3.atCenterOf(pos).subtract(p.getEyePosition());
            double d = to.length();
            if (d < 8 || d > (ten(p, "far_eye") ? FAR_EYE_RANGE_LEVELLED : FAR_EYE_RANGE)) continue;
            double dot = to.scale(1 / d).dot(look);
            if (dot > bestDot) {
                bestDot = dot;
                best = Vec3.atCenterOf(pos);
            }
        }
        return best;
    }

    private static void farEye(SpellCast cast, ServerPlayer p) {
        Vec3 point = farEyeTarget(p);
        if (point == null) return;
        int ticks = ticks(cast.magnitude(), cast) * (ten(p, "far_eye") ? 2 : 1);
        // Far Eye 5: what lives around the viewpoint glows while you watch.
        if (five(p, "far_eye")) {
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class,
                    new net.minecraft.world.phys.AABB(point, point).inflate(FAR_EYE_GLOW_RADIUS), e -> e != p)) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
            }
        }
        if (dev.agartha.boss.DreamLessons.visionPoint(p) != null) GlyphEvents.startFreeVision(p, point, ticks);
        else GlyphEvents.startVision(p, point.add(0, 3, 0), ticks);
    }

    static final double FAR_EYE_GLOW_RADIUS = 24;
    /** Far Eye's reach in blocks, and with level 10. */
    static final double FAR_EYE_RANGE = 1000, FAR_EYE_RANGE_LEVELLED = 3000;

    /** Truesight's ping: how far it sees through stone, and how long the outlines hold, before and
     *  after level 5; level 10's lasting sight re-pings every {@link #TRUESIGHT_REPING} ticks. */
    public static final int TRUESIGHT_RADIUS = 16, TRUESIGHT_RADIUS_LEVELLED = 32;
    public static final int TRUESIGHT_PING = 8, TRUESIGHT_PING_LEVELLED = 15 * 20, TRUESIGHT_REPING = 3 * 20;

    /**
     * Truesight: a short ping that outlines ores, chests and barrels through the stone around the
     * caster. Level 5 sees twice as far, holds the outlines longer and makes creatures glow; level
     * 10 turns it into a lasting sight that pings again every few seconds while it holds, for
     * {@link GlyphEvents#TOGGLE_UPKEEP} Vril a second (cast again to end it).
     */
    private static void truesight(SpellCast cast, ServerPlayer p) {
        if (p.hasEffect(AgarthaMagic.TRUESIGHT)) {
            p.removeEffect(AgarthaMagic.TRUESIGHT);
            return;
        }
        if (ten(p, "truesight")) {
            int d = Math.min(ticks(cast.magnitude(), cast), 60 * 20);
            p.addEffect(new MobEffectInstance(AgarthaMagic.TRUESIGHT, d, 0, false, false, true));
        }
        truesightPing(p);
    }

    /** One Truesight ping around {@code p}. */
    static void truesightPing(ServerPlayer p) {
        ServerLevel level = p.level();
        boolean five = five(p, "truesight");
        int radius = five ? TRUESIGHT_RADIUS_LEVELLED : TRUESIGHT_RADIUS;
        int hold = ten(p, "truesight") ? TRUESIGHT_REPING + 10 : five ? TRUESIGHT_PING_LEVELLED : TRUESIGHT_PING;
        List<BlockPos> found = scan(level, p.blockPosition(), radius, s -> s.is(Tags.Blocks.ORES)
                || s.is(Tags.Blocks.CHESTS) || s.is(Tags.Blocks.BARRELS));
        found.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(p.position())));
        Highlights.show(level, found, hold);
        if (five) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                    e -> e != p)) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, hold, 0, false, false));
            }
        }
        level.playSound(null, p.blockPosition(), AgarthaSounds.cue("spell.reveal"), SoundSource.PLAYERS, 0.5F, 1F);
    }

    /** Blocks within {@code r} of {@code c} matching {@code test}, skipping sections that can't hold one. */
    static List<BlockPos> scan(ServerLevel level, BlockPos c, int r, java.util.function.Predicate<BlockState> test) {
        List<BlockPos> out = new ArrayList<>();
        int r2 = r * r;
        for (int sx = SectionPos.blockToSectionCoord(c.getX() - r); sx <= SectionPos.blockToSectionCoord(c.getX() + r); sx++) {
            for (int sz = SectionPos.blockToSectionCoord(c.getZ() - r); sz <= SectionPos.blockToSectionCoord(c.getZ() + r); sz++) {
                if (!level.hasChunk(sx, sz)) continue;
                LevelChunk chunk = level.getChunk(sx, sz);
                for (int sy = SectionPos.blockToSectionCoord(Math.max(level.getMinY(), c.getY() - r));
                        sy <= SectionPos.blockToSectionCoord(Math.min(level.getMaxY(), c.getY() + r)); sy++) {
                    int index = level.getSectionIndexFromSectionY(sy);
                    if (index < 0 || index >= chunk.getSections().length) continue;
                    LevelChunkSection section = chunk.getSection(index);
                    if (section.hasOnlyAir() || !section.maybeHas(test)) continue;
                    for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                        BlockState s = section.getBlockState(x, y, z);
                        if (!test.test(s)) continue;
                        BlockPos pos = new BlockPos((sx << 4) + x, (sy << 4) + y, (sz << 4) + z);
                        if (pos.distSqr(c) <= r2) out.add(pos);
                    }
                }
            }
        }
        return out;
    }

    // ---- Pathless and Seeker: Dispel ----

    private static final List<Holder<MobEffect>> SPELL_EFFECTS = List.of(AgarthaMagic.WARD, AgarthaMagic.LANTERN_GLOW,
            AgarthaMagic.MENDING, AgarthaMagic.GLIDE, AgarthaMagic.STRIDE, AgarthaMagic.BLESSING, AgarthaMagic.BANE,
            AgarthaMagic.FEAR, AgarthaMagic.LURE, AgarthaMagic.SLUMBER, AgarthaMagic.SILENCE, AgarthaMagic.LAST_LIGHT,
            AgarthaMagic.HOVER, AgarthaMagic.WATERSTRIDE, AgarthaMagic.VEIL, AgarthaMagic.MARKED, AgarthaMagic.EDGE,
            AgarthaMagic.TRUESIGHT);

    private static void dispel(ServerLevel level, @Nullable ServerPlayer c, LivingEntity t) {
        int undone = 0;
        for (Holder<MobEffect> effect : SPELL_EFFECTS) if (t.removeEffect(effect)) undone++;
        if (t.getPersistentData().contains(Thralls.OWNER)) undone++;
        Thralls.release(level, t);
        if (t instanceof dev.agartha.entity.VrilSteed steed) {
            steed.discard();
            undone++;
        }
        for (SpellConstruct construct : level.getEntitiesOfClass(SpellConstruct.class, t.getBoundingBox().inflate(1.5))) {
            construct.fade();
            undone++;
        }
        dispelled(c, t, undone);
    }

    public static final float DISPEL_REFUND = 3F;
    public static final int DISPEL_SILENCE_TICKS = 5 * 20;

    /** Dispel 5 returns Vril for each thing undone; Dispel 10 silences an enemy it reached. */
    private static void dispelled(@Nullable ServerPlayer c, @Nullable LivingEntity t, int undone) {
        if (c == null) return;
        if (undone > 0 && five(c, "dispel")) {
            VrilData data = Spells.data(c);
            data.setVril(Math.min(data.maxVril(), data.vril() + DISPEL_REFUND * undone));
            Spells.sync(c);
        }
        if (t != null && t != c && !Spells.isAlly(c, t) && ten(c, "dispel")) {
            t.addEffect(new MobEffectInstance(AgarthaMagic.SILENCE, DISPEL_SILENCE_TICKS, 0));
        }
    }

    private static void dispelArea(SpellCast cast, Vec3 center, double radius) {
        ServerLevel level = cast.level();
        ServerPlayer c = cast.liveCaster();
        for (SpellConstruct construct : level.getEntitiesOfClass(SpellConstruct.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(radius))) {
            java.util.UUID owner = construct.caster();
            boolean friendly = owner != null && (owner.equals(cast.casterId())
                    || (c != null && level.getPlayerByUUID(owner) instanceof Player op && Spells.isAlly(c, op)));
            if (!friendly) {
                construct.fade();
                dispelled(c, null, 1);
            }
        }
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(center, center).inflate(radius))) {
            boolean friend = t.getUUID().equals(cast.casterId()) || (c != null && Spells.isAlly(c, t));
            int undone = 0;
            for (Holder<MobEffect> effect : SPELL_EFFECTS) {
                boolean harmful = effect.value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL;
                if (friend == harmful && t.removeEffect(effect)) undone++;
            }
            if (!friend) {
                if (t.getPersistentData().contains(Thralls.OWNER)) undone++;
                Thralls.release(level, t);
            }
            dispelled(c, friend ? null : t, undone);
        }
        ringParticles(level, center, radius, "dispel");
    }
}
