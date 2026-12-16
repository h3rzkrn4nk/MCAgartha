package dev.agartha.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.level.Level;

/** A Hollowed that kept the words and lost the sense of them: it throws Shadow bolts from range. */
public final class HollowedCaster extends Hollowed implements RangedAttackMob {
    private static final float BOLT_DAMAGE = 5F;
    private static final int CAST_INTERVAL = 50;

    public HollowedCaster(EntityType<? extends HollowedCaster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Hollowed.createAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected Goal combatGoal() {
        return new RangedAttackGoal(this, 1.0, CAST_INTERVAL, 14.0F);
    }

    @Override
    protected void equip(RandomSource random) {
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(level() instanceof ServerLevel level)) return;
        SpellBolt bolt = new SpellBolt(level, this, "shadow", BOLT_DAMAGE);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        // Slow enough to step aside from.
        bolt.shoot(dx, target.getY(0.5) - bolt.getY(), dz, 0.9F, 3F);
        level.addFreshEntity(bolt);
        triggerAnim("attack", "cast");
        playSound(SoundEvents.EVOKER_CAST_SPELL, 0.8F, 0.8F);
    }
}
