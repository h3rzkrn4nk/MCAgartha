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
    private static final EntityDataAccessor<String> EFFECT =
            SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.STRING);

    private float magnitude;

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
    }

    public SpellBolt(ServerLevel level, LivingEntity owner, String effect, float magnitude) {
        super(AgarthaMagic.SPELL_BOLT.get(), owner.getX(), owner.getEyeY() - 0.1, owner.getZ(), level);
        setOwner(owner);
        entityData.set(EFFECT, effect);
        this.magnitude = magnitude;
    }

    public String effect() {
        return entityData.get(EFFECT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EFFECT, "");
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        if (level().isClientSide()) {
            Vec3 m = getDeltaMovement();
            for (int i = 0; i < 2; i++) {
                level().addParticle(Spells.particleFor(effect()), getX() - m.x * i * 0.5, getY() - m.y * i * 0.5,
                        getZ() - m.z * i * 0.5, 0.0, 0.0, 0.0);
            }
        } else if (tickCount >= LIFETIME) {
            release(null, position());
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!level().isClientSide()) {
            release(hit.getEntity() instanceof LivingEntity living ? living : null, hit.getLocation());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!level().isClientSide()) {
            // Step back off the face so a light lands in the air before it, not inside the block.
            Vec3 at = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.3));
            release(null, at);
        }
    }

    private void release(LivingEntity target, Vec3 at) {
        if (!(level() instanceof ServerLevel serverLevel) || isRemoved()) return;
        Entity owner = getOwner();
        Spells.applyBolt(serverLevel, this, owner instanceof LivingEntity living ? living : null, effect(),
                magnitude, target, at);
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.putString("effect", effect());
        output.putFloat("magnitude", magnitude);
    }

    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        entityData.set(EFFECT, input.getStringOr("effect", ""));
        magnitude = input.getFloatOr("magnitude", 0F);
    }
}
