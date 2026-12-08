package dev.agartha.effect;

import dev.agartha.registry.AgarthaMagic;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Vril mob effects. Ward (Keeper tier 2) cuts incoming damage; Mending is the Heal spell's healing;
 * Glide (Wayfarer) slows a fall and drifts the glider where they look;
 * Lantern Glow marks a self-cast Light (so it shows, with its time left, among the player's effects);
 * Touched marks corruption stage one and has no behaviour of its own (its whispers and overlay are
 * client-side). Icons come from
 * {@code textures/mob_effect/<id>.png}.
 */
public final class VrilEffects {
    /** Damage taken under Ward, per amplifier 0. */
    public static final float WARD_FACTOR = 0.75F;

    private VrilEffects() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VrilEffects::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(VrilEffects::tickGlide);
    }

    /**
     * Glide, each tick on both sides. A player moves themselves, so the client slows the fall of
     * its own player and drifts them where they look; the server, which never sees that motion
     * change, forgives the fall instead. Grounded, swimming, flying or riding gliders are left alone.
     * In the Astral only a Glide cast in the Wayfarer lesson (marked ambient) carries.
     */
    public static void tickGlide(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        var glide = player.getEffect(AgarthaMagic.GLIDE);
        if (glide == null || player.level().dimension().equals(dev.agartha.boss.DreamEncounterManager.ASTRAL)
                && !glide.isAmbient()) return;
        if (player.onGround() || player.isInWater()
                || player.isFallFlying() || player.getAbilities().flying || player.isPassenger()) {
            return;
        }
        if (!player.level().isClientSide()) {
            player.resetFallDistance();
            return;
        }
        if (!player.isLocalPlayer()) return;
        net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
        // The effect's amplifier is the caster's Glide Mastery rank.
        int rank = glide.getAmplifier();
        double fall = dev.agartha.vril.SpellLevels.glideFallSpeed(rank, player.isShiftKeyDown());
        double maxDrift = dev.agartha.vril.SpellLevels.glideMaxDrift(rank);
        if (motion.y >= -fall) return;
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        double lx = look.x, lz = look.z, len = Math.sqrt(lx * lx + lz * lz);
        double dx = motion.x, dz = motion.z;
        if (len > 1.0E-4) {
            dx += lx / len * dev.agartha.vril.VrilBalance.GLIDE_DRIFT;
            dz += lz / len * dev.agartha.vril.VrilBalance.GLIDE_DRIFT;
        }
        double across = Math.sqrt(dx * dx + dz * dz);
        if (across > maxDrift) {
            dx *= maxDrift / across;
            dz *= maxDrift / across;
        }
        player.setDeltaMovement(dx, -fall, dz);
        player.resetFallDistance();
    }

    /** A mob effect with no tick behaviour. */
    public static final class Marker extends MobEffect {
        public Marker(MobEffectCategory category, int color) {
            super(category, color);
        }
    }

    /** Heal spell: 1 health every {@link #INTERVAL} ticks (Regeneration II's pace), halved per amplifier. */
    public static final class Mending extends MobEffect {
        public static final int INTERVAL = 25;

        public Mending(MobEffectCategory category, int color) {
            super(category, color);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            int interval = INTERVAL >> Math.min(amplifier, 4);
            return interval <= 0 || duration % interval == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            if (entity.getHealth() < entity.getMaxHealth()) entity.heal(1.0F);
            return true;
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        MobEffectInstance ward = event.getEntity().getEffect(AgarthaMagic.WARD);
        if (ward == null || event.getSource().is(DamageTypeTags.BYPASSES_EFFECTS)) return;
        event.setAmount(event.getAmount() * wardFactor(ward.getAmplifier()));
    }

    /** Damage multiplier under Ward: 0.75 at amplifier 0, 0.6 at 1, never below 0.5. */
    public static float wardFactor(int amplifier) {
        return Math.max(0.5F, WARD_FACTOR - 0.15F * Math.max(0, amplifier));
    }
}
