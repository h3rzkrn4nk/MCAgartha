package dev.agartha.entity.wildlife;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import dev.agartha.registry.AgarthaWildlife;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TryFindWaterGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Glow-jellyfish and dream rays: harmless, and gone when nobody is near, like fish. */
public class SeaWildlife extends WaterAnimal implements GeoEntity {
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public SeaWildlife(EntityType<? extends SeaWildlife> type, Level level) {
        super(type, level);
        moveControl = new SmoothSwimmingMoveControl(this, 60, kind() == WildlifeKind.DREAM_RAY ? 4 : 10, 0.1F, 0.1F, false);
    }

    public final WildlifeKind kind() {
        return WildlifeKind.of(getType());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new TryFindWaterGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.8));
        goalSelector.addGoal(2, new RandomSwimmingGoal(this, 1.0, kind() == WildlifeKind.DREAM_RAY ? 5 : 40));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY) {
        if (input.lengthSqr() > 1.0E-5) moveRelative(getSpeed(), input.normalize());
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return kind().group;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return !hasCustomName();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return AgarthaWildlife.sound(kind(), "ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return AgarthaWildlife.sound(kind(), "hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return AgarthaWildlife.sound(kind(), "death");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SeaWildlife>("move", 8, test -> test.setAndContinue(SWIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
