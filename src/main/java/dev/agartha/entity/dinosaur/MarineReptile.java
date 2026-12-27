package dev.agartha.entity.dinosaur;

import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.TryFindWaterGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/** A reptile of Agartha's seas. It never leaves the water; washed ashore, it struggles and slowly suffocates.
 *  Under water it breathes by {@code #minecraft:can_breathe_under_water}, like the shore kinds. */
public class MarineReptile extends Dinosaur {
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");
    private static final RawAnimation STRANDED = RawAnimation.begin().thenLoop("misc.stranded");

    public MarineReptile(EntityType<? extends MarineReptile> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0.0F);
        moveControl = new SmoothSwimmingMoveControl(this, 50, kind().size == 1 ? 12 : 5, 0.1F, 0.1F, false);
        lookControl = new ShoreDinosaur.SwimmingLook(this);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(0, new TryFindWaterGoal(this));
    }

    @Override
    protected void addWanderGoal(int priority) {
        goalSelector.addGoal(priority, new RandomSwimmingGoal(this, 1.0, 15));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && isInWater()) {
            ShoreDinosaur.swim(this, input);
            calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    @Override
    protected boolean canChase(LivingEntity target) {
        return target.isInWater();
    }

    /** Prey that climbs out has got away. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && !target.isInWater() && tickCount % 20 == 0) setTarget(null);
    }

    @Override
    public void baseTick() {
        int air = getAirSupply();
        super.baseTick();
        if (level().isClientSide || !isAlive()) return;
        if (isInWater()) {
            setAirSupply(getMaxAirSupply());
            return;
        }
        setAirSupply(air - 1);
        if (getAirSupply() <= -20) {
            setAirSupply(0);
            hurt(damageSources().drown(), 2.0F);
        }
    }

    @Override
    public int getMaxAirSupply() {
        return 1200;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    /** Like other sea life they come and go with the players, unless one was fed. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return true;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        boolean food = isFood(player.getItemInHand(hand));
        InteractionResult result = super.mobInteract(player, hand);
        if (food && result.consumesAction()) setPersistenceRequired();
        return result;
    }

    @Override
    protected RawAnimation locomotion(boolean moving, boolean running) {
        if (!isInWater()) return STRANDED;
        return moving && !running ? SWIM : super.locomotion(moving, running);
    }
}
