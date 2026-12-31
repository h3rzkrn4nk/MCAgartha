package dev.agartha.entity.wildlife;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.registry.AgarthaWildlife;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TryFindWaterGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * Glow-jellyfish and dream rays: harmless, and gone when nobody is near, like fish. A jellyfish moves by strokes: its
 * bell closes and pushes it on, then opens while it glides. Both sides time them by the world's clock, so the clip
 * and the movement keep step.
 */
public class SeaWildlife extends WaterAnimal implements GeoEntity {
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");

    /** Length of the jellyfish's clip (2.2 s), and the share of it in which the bell closes. */
    static final int STROKE_TICKS = 44;
    private static final double STROKE = 0.28;

    private double stroke, strokeO;
    /** Client side: its average velocity over the last strokes, which it leans into. */
    private Vec3 drift = Vec3.ZERO, driftO = Vec3.ZERO;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public SeaWildlife(EntityType<? extends SeaWildlife> type, Level level) {
        super(type, level);
        moveControl = kind() == WildlifeKind.DREAM_RAY ? new SmoothSwimmingMoveControl(this, 60, 4, 0.1F, 0.1F, false)
                : new SmoothSwimmingMoveControl(this, 60, 6, 0.018F, 0.1F, false);
    }

    public final WildlifeKind kind() {
        return WildlifeKind.of(getType());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new TryFindWaterGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.8));
        goalSelector.addGoal(2, new RandomSwimmingGoal(this, 1.0, kind() == WildlifeKind.DREAM_RAY ? 5 : 15));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        dev.agartha.entity.CorruptedCreatures.tick(this);
        if (kind() != WildlifeKind.GLOW_JELLYFISH) return;
        // Each has its own beat.
        double now = level().getGameTime() + getId() * 17L % STROKE_TICKS;
        strokeO = stroke;
        stroke++;
        double late = now - stroke;
        if (!level().isClientSide() || Math.abs(late) > 10) {
            stroke = now;
            strokeO = now - 1;
        } else {
            // The client's clock is corrected every second: follow it without a jolt.
            stroke += late * 0.1;
        }
        driftO = drift;
        if (level().isClientSide()) drift = drift.lerp(new Vec3(getX() - xo, getY() - yo, getZ() - zo), 0.06);
    }

    /** How hard a jellyfish pushes at this point (0 to 1) of its stroke; 1 on average. */
    static double push(double phase) {
        if (phase >= STROKE) return 0;
        double wave = Math.sin(Math.PI * phase / STROKE);
        return 2 / STROKE * wave * wave;
    }

    private double phase(float partialTick) {
        return Mth.positiveModulo(Mth.lerp(partialTick, strokeO, stroke) / STROKE_TICKS, 1.0);
    }

    public Vec3 drift(float partialTick) {
        return driftO.lerp(drift, partialTick);
    }

    @Override
    public void travel(Vec3 input) {
        if (!isControlledByLocalInstance() || !isInWater()) {
            super.travel(input);
            return;
        }
        float speed = getSpeed();
        if (kind() == WildlifeKind.GLOW_JELLYFISH) speed *= (float) push(phase(1));
        if (input.lengthSqr() > 1.0E-5) moveRelative(speed, input.normalize());
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
        calculateEntityAnimation(false);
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
        controllers.add(kind() == WildlifeKind.GLOW_JELLYFISH ? new StrokeController(this)
                : new AnimationController<>(this, "move", 8, test -> test.setAndContinue(SWIM)));
    }

    /** Keeps a jellyfish's animation at the point of the stroke that moves it. */
    private static final class StrokeController extends AnimationController<SeaWildlife> {
        private float partialTick;

        StrokeController(SeaWildlife jellyfish) {
            super(jellyfish, "move", 0, test -> test.setAndContinue(SWIM));
        }

        @Override
        public void process(software.bernie.geckolib.model.GeoModel<SeaWildlife> model,
                software.bernie.geckolib.animation.AnimationState<SeaWildlife> state,
                java.util.Map<String, software.bernie.geckolib.cache.object.GeoBone> bones,
                java.util.Map<String, software.bernie.geckolib.animation.state.BoneSnapshot> snapshots, double seekTime,
                boolean crashWhenCantFindBone) {
            partialTick = state.getPartialTick();
            super.process(model, state, bones, snapshots, seekTime, crashWhenCantFindBone);
        }

        @Override
        protected double adjustTick(double tick) {
            boolean restarts = shouldResetTick;
            double adjusted = super.adjustTick(tick);
            return restarts ? adjusted : animatable.phase(partialTick) * STROKE_TICKS;
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
