package dev.agartha.entity.dinosaur;

import dev.agartha.entity.wildlife.LandWildlife;
import dev.agartha.entity.wildlife.SeaWildlife;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Make room for a passing hunter without starting a prolonged panic. */
public final class KeepDistanceGoal extends Goal {
    private final PathfinderMob animal;
    private Dinosaur hunter;
    private Path escape;
    private int nextCheck;
    private int until;

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof PathfinderMob mob)) return;
        if (mob instanceof Dinosaur d) {
            if (d.kind().manner != DinosaurKind.Manner.DEFENSIVE) return;
        } else if (mob instanceof LandWildlife small && small.kind().small()) {
            return; // They have their own ways of escaping.
        } else if (!(mob instanceof LandWildlife || mob instanceof SeaWildlife || mob.getType().is(Dinosaur.PREY))) return;
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof KeepDistanceGoal)) {
            mob.goalSelector.addGoal(3, new KeepDistanceGoal(mob));
        }
    }

    private KeepDistanceGoal(PathfinderMob animal) {
        this.animal = animal;
        setFlags(EnumSet.of(Flag.MOVE));
        nextCheck = animal.tickCount + animal.getRandom().nextInt(20);
    }

    private boolean free() {
        return animal.getTarget() == null && !animal.isLeashed() && !animal.isPassenger() && !animal.isVehicle();
    }

    @Override public boolean canUse() {
        if (animal.tickCount < nextCheck || !free()) return false;
        nextCheck = animal.tickCount + 20;
        double nearest = 49;
        hunter = null;
        for (var d : animal.level().getEntitiesOfClass(Dinosaur.class, animal.getBoundingBox().inflate(7, 4, 7))) {
            double distance = animal.distanceToSqr(d);
            if (distance >= nearest || !d.isAlive() || d.isBaby() || d.kind().manner != DinosaurKind.Manner.HUNTER
                    || !d.canChase(animal) || animal instanceof Dinosaur prey && !d.kind().hunts(prey.kind())
                    || !animal.getSensing().hasLineOfSight(d)) continue;
            nearest = distance;
            hunter = d;
        }
        if (hunter == null) return false;
        Vec3 away = animal.position().subtract(hunter.position()).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 3; i++) {
            Vec3 to = animal.isInWater()
                    ? animal.position().add(away.yRot((animal.getRandom().nextFloat() - .5F) * 1.6F).scale(5))
                    : LandRandomPos.getPosAway(animal, 6, 2, hunter.position());
            if (to == null || to.distanceTo(hunter.position()) < Math.sqrt(nearest) + 2) continue;
            BlockPos pos = BlockPos.containing(to);
            if (animal.isInWater() && !animal.level().getFluidState(pos).is(FluidTags.WATER)) continue;
            escape = animal.getNavigation().createPath(pos, 0);
            if (escape != null && escape.canReach()) return true;
        }
        hunter = null;
        return false;
    }

    @Override public void start() {
        until = animal.tickCount + 45;
        animal.getNavigation().moveTo(escape, 1.12);
    }

    @Override public boolean canContinueToUse() {
        return free() && animal.tickCount < until && hunter.isAlive() && animal.distanceToSqr(hunter) < 100
                && !animal.getNavigation().isDone();
    }

    @Override public void stop() {
        animal.getNavigation().stop();
        nextCheck = animal.tickCount + 50 + animal.getRandom().nextInt(30);
        hunter = null;
        escape = null;
    }
}
