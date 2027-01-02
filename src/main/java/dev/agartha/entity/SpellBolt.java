package dev.agartha.entity;

import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Spells;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A Projectile-form spell: a weightless mote of Vril that carries its effect to the first entity
 * or block it meets, or releases it where it fades. Drawn by particles only.
 */
public final class SpellBolt extends ThrowableProjectile {
    /** Flight time before the bolt fades, in ticks (about 48 blocks at cast speed). */
    public static final int LIFETIME = 30;
    /** Speed kept per tick by {@link ThrowableProjectile} in air and in water. */
    private static final double AIR_DRAG = 0.99, WATER_DRAG = 0.8;
    private static final EntityDataAccessor<String> EFFECT =
            SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.STRING);
    /** Projectile 10: the bolt curves toward enemies. Synced so the client steers its copy the same way. */
    private static final EntityDataAccessor<Boolean> HOMING =
            SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.BOOLEAN);

    private float magnitude;
    /** The caster's Projectile specials: 1 longer flight and piercing (level 5), 2 also homing (level 10). */
    private int rank;
    /** Whether the payload harms, so a levelled bolt pierces its first target. */
    private boolean harmful;
    /** Whether this bolt already went through one target. */
    private boolean pierced;
    /** The spell's Modifiers ({@link dev.agartha.vril.SpellCast} bits). */
    private int mods;
    private @javax.annotation.Nullable Entity firstHit;

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
    }

    public SpellBolt(ServerLevel level, LivingEntity owner, String effect, float magnitude) {
        super(AgarthaMagic.SPELL_BOLT.get(), owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), level);
        setOwner(owner);
        entityData.set(EFFECT, effect);
        this.magnitude = magnitude;
    }

    /** Applies the caster's Projectile specials ({@code SpellLevels.projectileTier}). */
    public void master(int rank, boolean harmful) {
        this.rank = rank;
        this.harmful = harmful;
        entityData.set(HOMING, rank >= 2);
    }

    /** Carries the spell's Modifiers to where the bolt lands. */
    public void carry(int mods) {
        this.mods = mods;
    }

    /** Whether the spell it carries does damage. */
    public boolean damages() {
        return dev.agartha.vril.GlyphEffects.damages(effect(), (mods & dev.agartha.vril.SpellCast.MOD_INVERT) != 0);
    }

    private int lifetime() {
        if ((mods & dev.agartha.vril.SpellCast.MOD_RANGE) != 0) return 60;
        return rank >= 1 ? dev.agartha.vril.SpellLevels.PROJECTILE_LIFETIME : LIFETIME;
    }

    public String effect() {
        return entityData.get(EFFECT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EFFECT, "");
        builder.define(HOMING, false);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    /** A bolt flies through water as through air: no currents or bubble columns push it. */
    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public void onInsideBubbleColumn(boolean dragDown) {}

    @Override
    public void onAboveBubbleCol(boolean dragDown) {}

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        // super.tick() moves the bolt, then applies the water drag, which would stop it after some six blocks.
        // Give it back its speed in air.
        if (isInWater()) setDeltaMovement(getDeltaMovement().scale(AIR_DRAG / WATER_DRAG));
        // Steered on both sides: the server decides what it hits, the client draws the same curve.
        if (entityData.get(HOMING)) home();
        if (level().isClientSide()) {
            Vec3 m = getDeltaMovement();
            for (int i = 0; i < 6; i++) {
                double back = i * 0.2;
                level().addParticle(Spells.particleFor(effect()), getX() - m.x * back + (random.nextDouble() - 0.5) * 0.12,
                        getY() - m.y * back + (random.nextDouble() - 0.5) * 0.12,
                        getZ() - m.z * back + (random.nextDouble() - 0.5) * 0.12, 0.0, 0.0, 0.0);
            }
            if (tickCount % 2 == 0) {
                level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, getX(), getY(), getZ(),
                        (random.nextDouble() - 0.5) * 0.04, (random.nextDouble() - 0.5) * 0.04, (random.nextDouble() - 0.5) * 0.04);
            }
        } else if (tickCount >= lifetime()) {
            release(null, position(), null, null);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!level().isClientSide()) {
            if (hit.getEntity() == firstHit) return;
            LivingEntity target = hit.getEntity() instanceof LivingEntity living ? living : null;
            if (rank >= 1 && harmful && !pierced && target != null
                    && level() instanceof ServerLevel serverLevel) {
                // The first target takes the whole payload; the bolt flies on with 60% for a second one.
                Entity owner = getOwner();
                dev.agartha.vril.GlyphEffects.boltImpact(serverLevel, this, owner instanceof LivingEntity l ? l : null,
                        effect(), magnitude, mods & ~dev.agartha.vril.SpellCast.MOD_LINGER, target, hit.getLocation(),
                        null, null);
                pierced = true;
                firstHit = target;
                magnitude *= dev.agartha.vril.SpellLevels.PIERCE_FACTOR;
                return;
            }
            release(target, hit.getLocation(), null, null);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!level().isClientSide()) {
            // Step back off the face so a light lands in the air before it, not inside the block.
            Vec3 at = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.3));
            release(null, at, hit.getBlockPos(), hit.getDirection());
        }
    }

    private void release(@javax.annotation.Nullable LivingEntity target, Vec3 at,
            @javax.annotation.Nullable net.minecraft.core.BlockPos block,
            @javax.annotation.Nullable net.minecraft.core.Direction face) {
        if (!(level() instanceof ServerLevel serverLevel) || isRemoved()) return;
        Entity owner = getOwner();
        LivingEntity caster = owner instanceof LivingEntity living ? living : null;
        String effect = effect();
        float strength = magnitude;
        int carried = mods;
        if ((carried & dev.agartha.vril.SpellCast.MOD_DELAY) != 0) {
            // Delay: the payload goes off three seconds after it lands, where it landed.
            serverLevel.sendParticles(Spells.particleFor(effect), at.x, at.y, at.z, 40, 0.25, 0.25, 0.25, 0.08);
            dev.agartha.vril.SpellScheduler.after(serverLevel, 60, () -> dev.agartha.vril.GlyphEffects.boltImpact(
                    serverLevel, this, caster, effect, strength, carried, target != null && target.isAlive() ? target : null,
                    target != null && target.isAlive() ? target.position() : at, block, face));
        } else {
            dev.agartha.vril.GlyphEffects.boltImpact(serverLevel, this, caster, effect, strength, carried, target, at,
                    block, face);
        }
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return target != firstHit && super.canHitEntity(target);
    }

    /** Projectile III: turns a little each tick toward the nearest enemy ahead. */
    private void home() {
        Vec3 motion = getDeltaMovement();
        double speed = motion.length();
        if (speed < 1.0E-4) return;
        Vec3 dir = motion.scale(1 / speed);
        Entity owner = getOwner();
        LivingEntity best = null;
        double bestAngle = Math.toRadians(dev.agartha.vril.SpellLevels.HOMING_CONE_DEGREES);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(dev.agartha.vril.SpellLevels.HOMING_RANGE),
                e -> e != owner && e != firstHit && e.isAlive() && e instanceof net.minecraft.world.entity.monster.Enemy)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(position());
            double angle = Math.acos(Math.clamp(to.normalize().dot(dir), -1, 1));
            if (angle < bestAngle) {
                bestAngle = angle;
                best = e;
            }
        }
        if (best == null) return;
        Vec3 want = best.getBoundingBox().getCenter().subtract(position()).normalize();
        double max = Math.toRadians(dev.agartha.vril.SpellLevels.HOMING_DEGREES_PER_TICK);
        double t = Math.min(1, max / Math.max(bestAngle, 1.0E-4));
        setDeltaMovement(dir.add(want.subtract(dir).scale(t)).normalize().scale(speed));
        // Send the new heading now rather than at the next position update.
        if (!level().isClientSide()) hurtMarked = true;
    }

    @Override
    public boolean hurt( DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putString("effect", effect());
        output.putFloat("magnitude", magnitude);
        output.putInt("mastery", rank);
        output.putBoolean("harmful", harmful);
        output.putBoolean("pierced", pierced);
        output.putInt("mods", mods);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        entityData.set(EFFECT, input.getStringOr("effect", ""));
        magnitude = input.getFloatOr("magnitude", 0F);
        rank = input.getIntOr("mastery", 0);
        harmful = input.getBooleanOr("harmful", false);
        pierced = input.getBooleanOr("pierced", false);
        mods = input.getIntOr("mods", 0);
    }
}
