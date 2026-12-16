package dev.agartha.entity;

import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * A Hollowed with too much Vril left in it. It walks up close, swells for a second and a half and
 * bursts; getting out of reach or out of sight lets it settle again. The blast breaks blocks where
 * the mob griefing game rule allows, as a creeper's does.
 */
public final class HollowedCreeper extends Hollowed {
    private static final EntityDataAccessor<Boolean> SWELLING =
            SynchedEntityData.defineId(HollowedCreeper.class, EntityDataSerializers.BOOLEAN);
    private static final int FUSE_TICKS = 30;
    private static final double LIGHT_RANGE = 3.0, KEEP_RANGE = 6.0;
    private static final float BLAST = 3.0F;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation SWELL = RawAnimation.begin().thenPlayAndHold("attack.swell");

    private int fuse;

    public HollowedCreeper(EntityType<? extends HollowedCreeper> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Hollowed.createAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SWELLING, false);
    }

    @Override
    protected void equip(RandomSource random) {
    }

    /** It has no blow of its own: the approach is all the melee goal does for it. */
    @Override
    public boolean doHurtTarget(Entity target) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        LivingEntity target = getTarget();
        double range = fuse > 0 ? KEEP_RANGE : LIGHT_RANGE;
        boolean close = target != null && target.isAlive() && distanceToSqr(target) <= range * range
                && getSensing().hasLineOfSight(target);
        if (close) {
            if (fuse == 0) playSound(SoundEvents.CREEPER_PRIMED, 1.0F, 0.7F);
            fuse++;
            getNavigation().stop();
        } else if (fuse > 0) {
            fuse--;
        }
        entityData.set(SWELLING, close);
        if (fuse >= FUSE_TICKS) {
            dead = true;
            level.explode(this, getX(), getY(), getZ(), BLAST, Level.ExplosionInteraction.MOB);
            discard();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<HollowedCreeper>(this, "move", 4, test -> test.setAndContinue(
                entityData.get(SWELLING) ? SWELL : test.isMoving() ? WALK : IDLE)));
    }
}
