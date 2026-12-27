package dev.agartha.entity.dinosaur;

import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/** A dinosaur of the water's edge: it walks the shore, swims well, and goes back and forth between the two. */
public class ShoreDinosaur extends Dinosaur {
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");

    public ShoreDinosaur(EntityType<? extends ShoreDinosaur> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0.0F);
        moveControl = new SmoothSwimmingMoveControl(this, 40, 15, 0.1F, 1.0F, false);
        lookControl = new SwimmingLook(this);
    }

    @Override
    protected void addWanderGoal(int priority) {
        goalSelector.addGoal(priority, new ShoreStrollGoal());
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && isInWater()) {
            swim(this, input);
            calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    /** Keeps the pitch the move control swims by: vanilla levels it every tick, and nothing could dive steeply. */
    static final class SwimmingLook extends LookControl {
        SwimmingLook(Dinosaur dinosaur) {
            super(dinosaur);
        }

        @Override
        protected boolean resetXRotOnTick() {
            return !mob.isInWater();
        }
    }

    /** Level swimming, at the speed attribute's blocks a tick (see the move controls' 0.1). */
    static void swim(Dinosaur dinosaur, Vec3 input) {
        if (input.lengthSqr() > 1.0E-5) dinosaur.moveRelative(dinosaur.getSpeed(), input.normalize());
        dinosaur.move(MoverType.SELF, dinosaur.getDeltaMovement());
        dinosaur.setDeltaMovement(dinosaur.getDeltaMovement().scale(0.9));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Water is no obstruction. */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    @Override
    protected RawAnimation locomotion(boolean moving, boolean running) {
        return isInWater() && !onGround() ? SWIM : super.locomotion(moving, running);
    }

    /** Picks a spot on land or in the water, whichever it is not in more often than not. */
    private final class ShoreStrollGoal extends RandomStrollGoal {
        ShoreStrollGoal() {
            super(ShoreDinosaur.this, 1.0, 90);
        }

        @Override
        protected @Nullable Vec3 getPosition() {
            boolean toWater = isInWater() == (random.nextInt(5) < 2);
            for (int attempt = 0; attempt < 12; attempt++) {
                int x = Mth.floor(getX()) + random.nextInt(33) - 16, z = Mth.floor(getZ()) + random.nextInt(33) - 16;
                BlockPos column = new BlockPos(x, blockPosition().getY(), z);
                if (!level().hasChunkAt(column)) continue;
                BlockPos top = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (Math.abs(top.getY() - getY()) > 7) continue;
                if (level().getFluidState(top.below()).is(FluidTags.WATER) != toWater) continue;
                BlockPos goal = toWater ? top.below(1 + random.nextInt(2)) : top;
                if (toWater && !level().getFluidState(goal).is(FluidTags.WATER)) goal = top.below();
                Vec3 feet = Vec3.atBottomCenterOf(goal);
                if (level().noCollision(ShoreDinosaur.this, getBoundingBox().move(feet.subtract(position())))) return feet;
            }
            return super.getPosition();
        }
    }
}
