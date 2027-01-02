package dev.agartha.vril;

import dev.agartha.Agartha;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Beam (tier 2 Form): a channel of {@link #PULSES} pulses, one every half second, each paying
 * {@link #PULSE_COST} of the spell's cost. It ends when the focus leaves the caster's hand or Vril
 * runs dry. The caster moves slowly while channelling.
 */
public final class BeamChannels {
    public static final float PULSE_COST = 0.3F;
    public static final int PULSES = 8, PULSES_LEVELLED = 12, INTERVAL = 10;
    public static final double REACH = 16, REACH_LEVELLED_BONUS = 8, CHAIN_RADIUS = 4;
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(Agartha.MOD_ID, "beam_slow");

    private static final class Channel {
        final SpellCast cast;
        final ServerPlayer player;
        final Item focus;
        float pulseCost;
        int left = PULSES - 1;
        double reachBonus;
        double reachFactor = 1;
        long next;

        Channel(SpellCast cast, ServerPlayer player, Item focus, long next) {
            this.cast = cast;
            this.player = player;
            this.focus = focus;
            this.next = next;
        }
    }

    private static final Map<UUID, Channel> CHANNELS = new HashMap<>();

    private BeamChannels() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(BeamChannels::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> CHANNELS.clear());
    }

    /** Starts a channel: the first pulse goes off now (already paid by the cast). */
    public static void start(SpellCast cast, ServerPlayer p) {
        stop(p.getUUID());
        dev.agartha.item.VrilFocusItem.Kind kind = Spells.castingWith();
        // The channel holds while the focus it was cast with stays in hand (an off-hand Rod too).
        net.minecraft.world.item.Item focus = p.getMainHandItem().is(dev.agartha.registry.AgarthaMagic.VRIL_FOCUS)
                ? p.getMainHandItem().getItem() : p.getOffhandItem().getItem();
        Channel channel = new Channel(cast, p, focus, cast.level().getGameTime() + INTERVAL);
        channel.reachBonus = kind.beamReach();
        channel.reachFactor = kind.rangeFactor("beam");
        // Beam 10: a longer channel. The Rod channels 2 s at most.
        channel.left = kind.beamPulses(SpellLevels.has(p, "beam", SpellLevels.SECOND_SPECIAL) ? PULSES_LEVELLED : PULSES) - 1;
        CHANNELS.put(p.getUUID(), channel);
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        // Beam 5: the caster walks at full speed while channelling.
        if (speed != null && !speed.hasModifier(SLOW) && !SpellLevels.has(p, "beam", SpellLevels.FIRST_SPECIAL)) {
            speed.addTransientModifier(new AttributeModifier(SLOW, -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        pulse(channel);
    }

    /** Sets what each further pulse costs (the cast's cost, already scaled by {@link #PULSE_COST}). */
    public static void price(ServerPlayer p, float pulseCost) {
        Channel channel = CHANNELS.get(p.getUUID());
        if (channel != null) channel.pulseCost = pulseCost;
    }

    /** Ends {@code p}'s channel, if any (the burn-out cuts it off). */
    public static void stopFor(ServerPlayer p) {
        stop(p.getUUID());
    }

    public static boolean channelling(ServerPlayer p) {
        return CHANNELS.containsKey(p.getUUID());
    }

    private static void stop(UUID id) {
        Channel channel = CHANNELS.remove(id);
        if (channel == null) return;
        AttributeInstance speed = channel.player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOW);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (CHANNELS.isEmpty()) return;
        for (Channel c : List.copyOf(CHANNELS.values())) {
            ServerPlayer p = c.player;
            if (p.isRemoved() || !p.isAlive() || p.level() != c.cast.level()
                    || (!p.getMainHandItem().is(c.focus) && !p.getOffhandItem().is(c.focus))) {
                stop(p.getUUID());
                continue;
            }
            if (c.cast.level().getGameTime() < c.next) continue;
            VrilData data = Spells.data(p);
            if (c.pulseCost > 0F && !data.spend(c.pulseCost)) {
                stop(p.getUUID());
                continue;
            }
            Spells.sync(p);
            pulse(c);
            c.next += INTERVAL;
            if (--c.left <= 0) stop(p.getUUID());
        }
    }

    private static void pulse(Channel c) {
        ServerPlayer p = c.player;
        SpellCast cast = c.cast;
        ServerLevel level = cast.level();
        double reach = (REACH + c.reachBonus + (SpellLevels.has(p, "beam", SpellLevels.SECOND_SPECIAL) ? REACH_LEVELLED_BONUS : 0))
                * (cast.has(SpellCast.MOD_RANGE) ? 2 : 1) * c.reachFactor;
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getViewVector(1F).scale(reach));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 stopAt = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, stopAt,
                p.getBoundingBox().expandTowards(stopAt.subtract(eye)).inflate(1.0),
                e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator() && e != p, eye.distanceToSqr(stopAt));
        float strength = cast.magnitude() * GlyphEffects.BEAM_STRENGTH;
        Vec3 at = hit != null ? hit.getLocation() : stopAt;
        double length = at.distanceTo(eye);
        Vec3 dir = at.subtract(eye).normalize();
        for (double d = 1; d < length; d += 0.4) {
            Vec3 pt = eye.add(dir.scale(d));
            level.sendParticles(Spells.particleFor(cast.effect()), pt.x, pt.y - 0.2, pt.z, 2, 0.04, 0.04, 0.04, 0.005);
        }
        level.sendParticles(Spells.particleFor(cast.effect()), at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.04);
        if (GlyphEffects.damages(cast.effect(), cast.inverted())) dev.agartha.world.Coconuts.cross(level, eye, at, p);
        if (hit != null && hit.getEntity() instanceof LivingEntity target) {
            if (!GlyphEffects.mayHit(cast, target, false)) return;
            GlyphEffects.impact(cast, target, at, null, null, strength, p);
            if (cast.has(SpellCast.MOD_SPLIT)) chain(cast, p, target, strength);
        } else if (block.getType() == HitResult.Type.BLOCK) {
            Vec3 face = block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()).scale(0.3));
            GlyphEffects.impact(cast, null, face, block.getBlockPos(), block.getDirection(), strength, p);
        }
    }

    /** Split on a Beam: the pulse leaps on to two more targets near the first. */
    private static void chain(SpellCast cast, ServerPlayer p, LivingEntity first, float strength) {
        List<LivingEntity> hit = new ArrayList<>(List.of(first));
        LivingEntity from = first;
        for (int i = 0; i < 2; i++) {
            LivingEntity next = null;
            double best = CHAIN_RADIUS * CHAIN_RADIUS;
            for (LivingEntity e : cast.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(CHAIN_RADIUS),
                    e -> e.isAlive() && e != p && !hit.contains(e) && GlyphEffects.mayHit(cast, e, false))) {
                double d = e.distanceToSqr(from);
                if (d < best) {
                    best = d;
                    next = e;
                }
            }
            if (next == null) return;
            GlyphEffects.hitEntity(cast, next, next.getBoundingBox().getCenter(), strength, p);
            hit.add(next);
            from = next;
        }
    }
}
