package dev.agartha.entity;

import dev.agartha.vril.Spells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Barrier: one panel of a wall of light, 1 wide and 3 high. Mobs can't pass and projectiles stop
 * against it; players walk through. It shatters once it has absorbed its strength in damage, or
 * when its time ends. Bosses break it in one hit.
 */
public final class SpellBarrier extends SpellConstruct {
    private float absorb;
    /** Barrier 10: the wall throws back and stings any mob that presses against it. */
    private boolean thorns;
    public static final float THORN_DAMAGE = 2F;

    public SpellBarrier(EntityType<? extends SpellBarrier> type, Level level) {
        super(type, level);
    }

    public void setAbsorb(float absorb) {
        this.absorb = absorb;
    }

    public void setThorns(boolean thorns) {
        this.thorns = thorns;
    }

    @Override
    protected void serverTick(ServerLevel level) {
        if (!thorns || tickCount % 10 != 0) return;
        for (net.minecraft.world.entity.Mob mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                getBoundingBox().inflate(0.6), m -> m.isAlive())) {
            mob.hurtServer(level, level.damageSources().magic(), THORN_DAMAGE);
            mob.knockback(0.8, getX() - mob.getX(), getZ() - mob.getZ());
            mob.hurtMarked = true;
        }
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return !(other instanceof Player) && !(other instanceof SpellConstruct);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        Entity attacker = source.getEntity();
        if (attacker instanceof Player) return false; // the caster's side
        if (attacker != null && attacker.getType().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) {
            fade();
            return true;
        }
        absorb -= damage;
        level.sendParticles(Spells.particleFor("ward"), getX(), getY() + 1.5, getZ(), 6, 0.3, 0.6, 0.3, 0.02);
        if (absorb <= 0F) fade();
        return true;
    }

    @Override
    protected void clientTick() {
        if (tickCount % 2 == 0) {
            level().addParticle(Spells.particleFor("ward"), getRandomX(0.6), getY() + random.nextDouble() * 3,
                    getRandomZ(0.6), 0, 0, 0);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("absorb", absorb);
        output.putBoolean("thorns", thorns);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        absorb = input.getFloatOr("absorb", 0F);
        thorns = input.getBooleanOr("thorns", false);
    }
}
