package dev.agartha.vril;

import dev.agartha.registry.AgarthaSounds;
import dev.agartha.entity.SpellEye;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import dev.agartha.registry.AgarthaMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The lasting side of the phase 6 glyphs: what their status effects do each tick and to damage,
 * toggles' upkeep (Hover, Truesight), Far Eye's vision, and putting a player right on login.
 */
public final class GlyphEvents {
    public static final String EDGE_BONUS = "agartha.edge";
    public static final String FEAR_X = "agartha.fear_x", FEAR_Y = "agartha.fear_y", FEAR_Z = "agartha.fear_z";
    /** When and from what height a leap began ({@link #startLeap}). */
    private static final String SKYSTEP = "agartha.skystep", SKYSTEP_Y = "agartha.skystep_y";
    /** A leap is over after this long, so one that ended in water spares no later fall. */
    private static final int LEAP_TICKS = 100;
    public static final String RIFTING = "agartha.rifting";
    private static final String VISION = "agartha.far_eye";
    public static final float BANE_FACTOR = 1.25F, MARKED_FACTOR = 1.25F, SLUMBER_WAKE_FACTOR = 1.5F;
    public static final float BLESSING_VRIL = 0.5F, TOGGLE_UPKEEP = 1F, HOVER_BREAK_DAMAGE = 4F;
    /** Specials: Mark 5's factor on the marker's own blows; Hover 5's upkeep; Edge 10's mending per hit. */
    public static final float MARKER_FACTOR = 1.25F, HOVER_UPKEEP_LEVELLED = 0.5F, EDGE_HEAL = 1F;
    /** Last Light: the healing it leaves, and with level 5; level 10's repelling burst. */
    public static final float LAST_LIGHT_HEAL = 6F, LAST_LIGHT_HEAL_LEVELLED = 10F;
    public static final double LAST_LIGHT_BURST = 4;

    private GlyphEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onFall);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onChangeTarget);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onEffectExpired);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onEffectApplicable);
        NeoForge.EVENT_BUS.addListener(GlyphEvents::onLogin);
    }

    // ---- Damage ----

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;
        // Shadowstep: nothing touches the caster while it lasts (except what ignores all invulnerability).
        if (target.hasEffect(AgarthaMagic.SHADOWSTEP) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            return;
        }
        float amount = event.getAmount();
        if (target.hasEffect(AgarthaMagic.BANE)) amount *= BANE_FACTOR;
        if (target.hasEffect(AgarthaMagic.MARKED) && event.getSource().is(DamageTypeTags.WITCH_RESISTANT_TO)) {
            amount *= MARKED_FACTOR;
        }
        if (target.hasEffect(AgarthaMagic.SLUMBER)) {
            amount *= SLUMBER_WAKE_FACTOR;
            target.removeEffect(AgarthaMagic.SLUMBER);
        }
        Entity attacker = event.getSource().getEntity();
        // Mark 5: whoever set the mark strikes the marked harder, with anything.
        if (attacker != null && target.hasEffect(AgarthaMagic.MARKED)
                && (target.getPersistentData().contains(GlyphEffects.MARKED_BY, net.minecraft.nbt.Tag.TAG_STRING) ? target.getPersistentData().getString(GlyphEffects.MARKED_BY) : "").equals(attacker.getUUID().toString())) {
            amount *= MARKER_FACTOR;
        }
        if (attacker instanceof LivingEntity living && living.hasEffect(AgarthaMagic.EDGE)) {
            float bonus = (living.getPersistentData().contains(EDGE_BONUS, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? living.getPersistentData().getFloat(EDGE_BONUS) : 2F);
            Entity direct = event.getSource().getDirectEntity();
            if (direct == attacker) amount += bonus;
            else if (direct instanceof AbstractArrow) amount *= 1F + 0.1F * bonus;
            if ((living.getPersistentData().contains(GlyphEffects.EDGE_HEAL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? living.getPersistentData().getBoolean(GlyphEffects.EDGE_HEAL) : false)) living.heal(EDGE_HEAL);
        }
        event.setAmount(amount);
        if (target instanceof ServerPlayer p && p.hasEffect(AgarthaMagic.HOVER) && amount > HOVER_BREAK_DAMAGE) endHover(p);
    }

    /** Last Light: the first killing blow leaves the caster standing at one heart, briefly unbreakable. */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || !e.hasEffect(AgarthaMagic.LAST_LIGHT)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        e.removeEffect(AgarthaMagic.LAST_LIGHT);
        // Last Light 5 heals more; Last Light 10 throws back and burns what stands close.
        int specials = (e.getPersistentData().contains(GlyphEffects.LAST_LIGHT_LEVEL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? e.getPersistentData().getInt(GlyphEffects.LAST_LIGHT_LEVEL) : 0);
        e.setHealth(1F);
        e.heal(specials >= 1 ? LAST_LIGHT_HEAL_LEVELLED : LAST_LIGHT_HEAL);
        e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4));
        if (specials >= 2 && e.level() instanceof ServerLevel level) {
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(LAST_LIGHT_BURST),
                    n -> n != e && n.isAlive() && !(n instanceof Player) && !(n.isAlliedTo(e)))) {
                near.knockback(1.2, e.getX() - near.getX(), e.getZ() - near.getZ());
                near.igniteForSeconds(3F);
                near.hurtMarked = true;
            }
        }
        if (e.level() instanceof ServerLevel level) {
            level.sendParticles(Spells.particleFor("light"), e.getX(), e.getY() + 1, e.getZ(), 40, 0.4, 0.8, 0.4, 0.1);
            level.playSound(null, e.blockPosition(), AgarthaSounds.cue("spell.rescue"), SoundSource.PLAYERS, 0.6F, 1F);
        }
    }

    private static void onFall(LivingFallEvent event) {
        LivingEntity e = event.getEntity();
        CompoundTag tag = e.getPersistentData();
        if (tag.contains(SKYSTEP)) {
            long age = e.level().getGameTime() - tag.getLong(SKYSTEP);
            double from = tag.contains(SKYSTEP_Y) ? tag.getDouble(SKYSTEP_Y) : e.getY();
            tag.remove(SKYSTEP);
            tag.remove(SKYSTEP_Y);
            if (age >= 0 && age <= LEAP_TICKS) event.setDistance((float) leapFall(event.getDistance(), from, e.getY()));
        }
        if (e.hasEffect(AgarthaMagic.HOVER)) event.setDamageMultiplier(0F);
    }

    /** A Skystep or launch pad throws {@code e} up from here: {@link #onFall} spares the fall back to this height. */
    static void startLeap(LivingEntity e) {
        CompoundTag tag = e.getPersistentData();
        tag.putLong(SKYSTEP, e.level().getGameTime());
        tag.putDouble(SKYSTEP_Y, e.getY());
    }

    /** What counts of a fall of {@code distance} after a leap from height {@code from}: only what lies below it. */
    static double leapFall(double distance, double from, double landing) {
        return Math.min(distance, Math.max(0, from - landing));
    }

    // ---- Minds: Veil, Thrall, Slumber, Fear, Lure ----

    private static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity mob = event.getEntity();
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (mob.level().isClientSide() || target == null) return;
        if (mob.hasEffect(AgarthaMagic.SLUMBER) || mob.hasEffect(AgarthaMagic.FEAR) || mob.hasEffect(AgarthaMagic.LURE)
                || (mob.hasEffect(AgarthaMagic.SILENCE) && (mob.getPersistentData().contains(GlyphEffects.SILENCE_DEAF, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? mob.getPersistentData().getBoolean(GlyphEffects.SILENCE_DEAF) : false))) {
            event.setCanceled(true);
        } else if (target.hasEffect(AgarthaMagic.VEIL) && mob.distanceToSqr(target) > 4 && mob.getLastHurtByMob() != target) {
            // Veiled: unnoticed unless right beside them, or they struck first.
            event.setCanceled(true);
        }
    }

    /** Fear and Lure send a mob away from, or toward, where the spell landed. */
    static void steer(PathfinderMob mob, Vec3 center, boolean lure) {
        Vec3 to = lure ? DefaultRandomPos.getPosTowards(mob, 8, 4, center, Math.PI / 2)
                : DefaultRandomPos.getPosAway(mob, 12, 6, center);
        if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, lure ? 1.0 : 1.3);
    }

    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if (mob.hasEffect(AgarthaMagic.SLUMBER)) {
            mob.getNavigation().stop();
            mob.setTarget(null);
            Vec3 m = mob.getDeltaMovement();
            mob.setDeltaMovement(0, Math.min(m.y, 0), 0);
            if (mob.tickCount % 30 == 0 && mob.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.NOTE, mob.getX(), mob.getY() + mob.getBbHeight() + 0.3, mob.getZ(), 1,
                        0, 0, 0, 0);
            }
            return;
        }
        boolean fear = mob.hasEffect(AgarthaMagic.FEAR);
        if ((fear || mob.hasEffect(AgarthaMagic.LURE)) && mob.tickCount % 10 == 0 && mob instanceof PathfinderMob pm) {
            CompoundTag tag = mob.getPersistentData();
            Vec3 center = new Vec3((tag.contains(FEAR_X, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble(FEAR_X) : mob.getX()), (tag.contains(FEAR_Y, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble(FEAR_Y) : mob.getY()),
                    (tag.contains(FEAR_Z, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble(FEAR_Z) : mob.getZ()));
            mob.setTarget(null);
            if (fear || mob.distanceToSqr(center) > 4) steer(pm, center, !fear);
        }
    }

    // ---- Players: toggles, blessing, scar, waypoints, Far Eye ----

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        tickVision(p);
        if (p.hasEffect(AgarthaMagic.HOVER)) p.resetFallDistance();
        if (p.hasEffect(AgarthaMagic.SHADOWSTEP) && now % 2 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.3, p.getZ(), 3, 0.25, 0.2, 0.25, 0.0);
        }
        if (now % 20 != 0) return;
        VrilData data = Spells.data(p);
        boolean dirty = false;
        boolean free = p.getAbilities().instabuild;
        var blessing = p.getEffect(AgarthaMagic.BLESSING);
        if (blessing != null) {
            // Bless 10 (amplifier 1) doubles the Vril.
            data.setVril(Math.min(data.maxVril(), data.vril() + BLESSING_VRIL * (blessing.getAmplifier() + 1)));
            dirty = true;
        }
        if (p.hasEffect(AgarthaMagic.HOVER)) {
            float upkeep = SpellLevels.has(p, "hover", SpellLevels.FIRST_SPECIAL) ? HOVER_UPKEEP_LEVELLED : TOGGLE_UPKEEP;
            if (!free && !data.spend(upkeep)) endHover(p);
            dirty = true;
        }
        if (p.hasEffect(AgarthaMagic.TRUESIGHT)) {
            // Only a level 10 Truesight lasts: it pings again every few seconds while it holds.
            if (!free && !data.spend(TOGGLE_UPKEEP)) {
                p.removeEffect(AgarthaMagic.TRUESIGHT);
            } else {
                if (now % GlyphEffects.TRUESIGHT_REPING == 0) GlyphEffects.truesightPing(p);
                // The unseen shows itself: invisible things nearby glow while Truesight holds.
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24),
                        e -> e != p && e.isInvisible())) {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
                }
            }
            dirty = true;
        }
        // Waterstride 10 (amplifier 1): striding over lava, the fire can't take hold.
        var stride = p.getEffect(AgarthaMagic.WATERSTRIDE);
        if (stride != null && stride.getAmplifier() >= 1 && (p.isInLava()
                || level.getFluidState(p.blockPosition().below()).is(net.minecraft.tags.FluidTags.LAVA))) {
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, false, false, true));
        }
        if (data.updateScar(now)) dirty = true;
        if (now % 200 == 0) {
            int before = data.waypoints().size();
            data.pruneWaypoints(now);
            if (data.waypoints().size() != before) dirty = true;
        }
        if (now % 40 == 0) {
            for (long[] w : data.waypoints()) {
                BlockPos pos = BlockPos.of(w[0]);
                if (pos.distSqr(p.blockPosition()) > 512 * 512) continue;
                for (int y = 0; y < 8; y++) {
                    level.sendParticles(p, ParticleTypes.END_ROD, true, pos.getX() + 0.5, pos.getY() + 1 + y * 0.6,
                            pos.getZ() + 0.5, 1, 0, 0, 0, 0);
                }
            }
        }
        if (dirty) Spells.sync(p);
    }

    /** Ends Hover; the caster drifts down on a short Glide. */
    public static void endHover(ServerPlayer p) {
        p.removeEffect(AgarthaMagic.HOVER);
        p.addEffect(new MobEffectInstance(AgarthaMagic.GLIDE, 100, 0, false, false, true));
    }

    private static void onEffectExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect().equals(AgarthaMagic.HOVER)
                && event.getEntity() instanceof ServerPlayer p) {
            p.addEffect(new MobEffectInstance(AgarthaMagic.GLIDE, 100, 0, false, false, true));
        }
    }

    /** Cleanse 10 keeps harmful effects off for a while; Stride 10 keeps Slowness off while it lasts;
     *  Shadowsight 5 keeps Darkness and Blindness off. */
    private static void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity e = event.getEntity();
        MobEffectInstance effect = event.getEffectInstance();
        if (e.level().isClientSide() || effect == null) return;
        long now = e.level().getGameTime();
        CompoundTag tag = e.getPersistentData();
        boolean harmful = effect.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL;
        if ((harmful && now < (tag.contains(GlyphEffects.CLEANSED_UNTIL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong(GlyphEffects.CLEANSED_UNTIL) : 0L))
                || (effect.is(MobEffects.MOVEMENT_SLOWDOWN) && now < (tag.contains(GlyphEffects.STRIDE_FREE_UNTIL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong(GlyphEffects.STRIDE_FREE_UNTIL) : 0L))
                || ((effect.is(MobEffects.DARKNESS) || effect.is(MobEffects.BLINDNESS))
                        && now < (tag.contains(GlyphEffects.SHADOWSIGHT_UNTIL, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong(GlyphEffects.SHADOWSIGHT_UNTIL) : 0L))) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Far Eye: the caster's sight moves to {@code point} for {@code ticks}; sneaking ends it. */
    static void startVision(ServerPlayer p, Vec3 point, int ticks) {
        startVision(p, point, ticks, 30F);
    }

    /** Far Eye's vision from {@code point}, looking down at {@code pitch} degrees. */
    static void startVision(ServerPlayer p, Vec3 point, int ticks, float pitch) {
        ServerLevel level = p.serverLevel();
        SpellEye eye = eye(p, point, ticks, pitch);
        if (eye == null) return;
        level.addFreshEntity(eye);
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", p.getX());
        tag.putDouble("y", p.getY());
        tag.putDouble("z", p.getZ());
        tag.putLong("until", level.getGameTime() + ticks);
        tag.putString("eye", eye.getUUID().toString());
        p.getPersistentData().put(VISION, tag);
        p.setInvulnerable(true);
        p.setCamera(eye);
    }

    private static @Nullable SpellEye eye(ServerPlayer p, Vec3 point, int ticks, float pitch) {
        SpellEye eye = AgarthaMagic.SPELL_EYE.get().create(p.serverLevel());
        if (eye == null) return null;
        eye.setPos(point.x, point.y, point.z);
        eye.setYRot(p.getYRot());
        eye.setXRot(pitch);
        eye.setup(new SpellCast(p.serverLevel(), p, p.getUUID(), "self", "far_eye", 0F, 0), 0F, ticks);
        return eye;
    }

    /**
     * The Seeker lesson's Far Eye: only the caster's sight moves, to straight above {@code point}.
     * The body stays where it is and keeps walking, glowing so it can be followed from up there.
     * The server's camera is left alone, because that would carry the body to the eye.
     */
    static void startFreeVision(ServerPlayer p, Vec3 point, int ticks) {
        if (p.getPersistentData().contains(VISION)) endVision(p);
        SpellEye eye = eye(p, point, ticks, 90F);
        if (eye == null) return;
        eye.freeTheBody();
        p.serverLevel().addFreshEntity(eye);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("free", true);
        tag.putLong("until", p.serverLevel().getGameTime() + ticks);
        tag.putString("eye", eye.getUUID().toString());
        p.getPersistentData().put(VISION, tag);
        p.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, false));
        p.connection.send(new ClientboundSetCameraPacket(eye));
    }

    private static void tickVision(ServerPlayer p) {
        CompoundTag tag = p.getPersistentData().getCompound(VISION);
        if (tag.isEmpty()) return;
        boolean free = (tag.contains("free", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getBoolean("free") : false);
        // A free vision also ends with the lesson it belongs to.
        boolean over = (free ? p.isShiftKeyDown() || dev.agartha.boss.DreamLessons.visionPoint(p) == null
                : p.getCamera() == p) || p.serverLevel().getGameTime() >= (tag.contains("until", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getLong("until") : 0L);
        if (over) endVision(p);
    }

    private static void endVision(ServerPlayer p) {
        CompoundTag tag = p.getPersistentData().getCompound(VISION);
        p.getPersistentData().remove(VISION);
        Entity camera = p.getCamera();
        p.setCamera(p);
        if (camera instanceof SpellEye eye) eye.discard();
        String eyeId = (tag.contains("eye", net.minecraft.nbt.Tag.TAG_STRING) ? tag.getString("eye") : "");
        if (!eyeId.isEmpty()) {
            Entity eye = p.serverLevel().getEntity(java.util.UUID.fromString(eyeId));
            if (eye != null) eye.discard();
        }
        if ((tag.contains("free", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getBoolean("free") : false)) {
            p.removeEffect(MobEffects.GLOWING);
            p.connection.send(new ClientboundSetCameraPacket(p));
            return;
        }
        p.setInvulnerable(false);
        if (tag.contains("x")) {
            p.teleportTo(p.serverLevel(), (tag.contains("x", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble("x") : p.getX()), (tag.contains("y", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble("y") : p.getY()),
                    (tag.contains("z", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? tag.getDouble("z") : p.getZ()), java.util.Set.of(), p.getYRot(), p.getXRot());
            p.resetFallDistance();
        }
    }

    /** A vision or rift cut short by logging out ends safely on the way back in. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.getPersistentData().contains(VISION)) endVision(p);
        if ((p.getPersistentData().contains(RIFTING, net.minecraft.nbt.Tag.TAG_ANY_NUMERIC) ? p.getPersistentData().getBoolean(RIFTING) : false)) {
            p.getPersistentData().remove(RIFTING);
            p.setInvulnerable(false);
        }
    }

    /** Silence: nothing may be cast. */
    public static boolean silenced(Player p) {
        return p.hasEffect(AgarthaMagic.SILENCE);
    }
}
