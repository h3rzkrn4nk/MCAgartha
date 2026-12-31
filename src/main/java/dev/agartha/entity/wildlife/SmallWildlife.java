package dev.agartha.entity.wildlife;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import dev.agartha.entity.wildlife.WildlifeKind.Way;
import dev.agartha.quest.AdventureProgress;
import dev.agartha.registry.AgarthaSounds;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Birds, butterflies and other small animals. Birds hop about on the ground and fly from perch to perch, circle above the
 * shore or wade, as their {@link Way} says; they take off together when someone comes too close. Each wears the
 * {@link Plumage} of the biome it lives in.
 */
public class SmallWildlife extends LandWildlife {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("move.fly");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");
    private static final EntityDataAccessor<Integer> PLUMAGE =
            SynchedEntityData.defineId(SmallWildlife.class, EntityDataSerializers.INT);
    /** How near a walking player may come before it takes off; half as near when sneaking. */
    private static final double SHY = 6;

    private final MoveControl groundControl = moveControl;
    private final PathNavigation groundNavigation = navigation;
    private final MoveControl airControl;
    private final PathNavigation airNavigation;
    private boolean aloft;
    /** Set when something frightens it: where from. */
    private @Nullable Vec3 fright;
    /** When it last folded its wings: it glides down before it flies again. */
    private int landed;

    public SmallWildlife(EntityType<? extends SmallWildlife> type, Level level) {
        super(type, level);
        boolean hovers = kind().way == Way.HOVER;
        airControl = kind().way.flies ? new FlyingMoveControl(this, hovers ? 20 : 10, hovers) : groundControl;
        if (kind().way.flies) {
            var flying = new FlyingPathNavigation(this, level);
            flying.setCanFloat(true);
            airNavigation = flying;
        } else {
            airNavigation = groundNavigation;
        }
        if (kind().way == Way.WADE || kind().way == Way.SOAR || kind().way == Way.WADDLE) setPathfindingMalus(PathType.WATER, 0);
        if (hovers) setAloft(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PLUMAGE, 0);
    }

    @Override
    protected void registerGoals() {
        Way way = kind().way;
        if (!way.flies) {
            super.registerGoals();
            if (way == Way.WADDLE) goalSelector.addGoal(4, new BatheGoal());
            return;
        }
        // A heron stands in the water it fishes in.
        if (way != Way.WADE) goalSelector.addGoal(0, new FloatGoal(this));
        if (way == Way.HOVER) {
            goalSelector.addGoal(1, new HoverGoal());
        } else {
            goalSelector.addGoal(1, new FlightGoal());
            goalSelector.addGoal(5, way == Way.WADE ? new WadeGoal() : way == Way.SOAR
                    ? new RandomStrollGoal(this, 1.0, 60) : new WaterAvoidingRandomStrollGoal(this, 1.0));
        }
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, this::isFood, false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // ---- Flight ----

    @Override
    protected boolean flies() {
        return kind().way.flies;
    }

    private void setAloft(boolean aloft) {
        this.aloft = aloft;
        navigation.stop();
        navigation = aloft ? airNavigation : groundNavigation;
        moveControl = aloft ? airControl : groundControl;
        if (!aloft) setNoGravity(false);
    }

    private void takeOff() {
        if (aloft) return;
        setAloft(true);
        setDeltaMovement(getDeltaMovement().add(0, 0.32, 0));
        onFlap();
    }

    /** Startles this one and its kind around it. */
    private void frighten(Vec3 from) {
        for (var other : level().getEntitiesOfClass(SmallWildlife.class, getBoundingBox().inflate(8, 5, 8), near -> near.getType() == getType())) {
            if (!other.isLeashed()) other.fright = from;
        }
        if (!isLeashed()) fright = from;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || !flies() || (tickCount + getId()) % 5 != 0 || fright != null || isLeashed()) return;
        // A hummingbird is bold and a butterfly has no eye for people.
        if (kind().way == Way.HOVER || aloft) return;
        Player near = level().getNearestPlayer(this, SHY);
        if (near == null || near.isSpectator() || near.isCrouching() && distanceToSqr(near) > SHY * SHY / 4
                || isFood(near.getMainHandItem()) || isFood(near.getOffhandItem()) || !getSensing().hasLineOfSight(near)) return;
        frighten(near.position());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && flies()) frighten(source.getSourcePosition() == null ? position() : source.getSourcePosition());
        return hurt;
    }

    @Override
    protected float getFlyingSpeed() {
        return flies() ? kind().flight * (fright == null ? 1 : 1.3F) : super.getFlyingSpeed();
    }

    @Override
    public boolean isFlying() {
        return flies() && !onGround() && !isInWater();
    }

    @Override
    protected void onFlap() {
        // Owls fly without a sound; small wings are not heard either.
        if (kind().width >= 0.45F && kind().way != Way.NIGHT)
            playSound(AgarthaSounds.cue("entity.great_canopy_bird.flap"), 0.35F, 1.2F + random.nextFloat() * 0.2F);
    }

    /** A place to land in the direction of {@code way} (any, if null), {@code near} to {@code far} blocks away. */
    private @Nullable BlockPos landing(@Nullable Vec3 way, int near, int far) {
        BlockPos fallback = null;
        // Songbirds also come down to look for seeds.
        boolean forage = kind().way == Way.PERCH && way == null && random.nextInt(5) < 2;
        for (int i = 0; i < 20; i++) {
            double angle = way == null ? random.nextDouble() * Mth.TWO_PI
                    : Math.atan2(way.z, way.x) + (random.nextDouble() - 0.5) * 2.4;
            double distance = near + random.nextDouble() * (far - near);
            int x = Mth.floor(getX() + Math.cos(angle) * distance), z = Mth.floor(getZ() + Math.sin(angle) * distance);
            if (!level().hasChunk(x >> 4, z >> 4)) continue;
            BlockPos spot = new BlockPos(x, level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
            if (Math.abs(spot.getY() - getY()) > 12) {
                spot = new BlockPos(x, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                if (Math.abs(spot.getY() - getY()) > 12) continue;
            }
            BlockState ground = level().getBlockState(spot.below());
            boolean water = ground.getFluidState().is(FluidTags.WATER);
            boolean good = switch (kind().way) {
                case WADE -> water && level().getBlockState(spot.below(2)).isSolid();
                case SOAR -> true;
                default -> !water && forage != (ground.getBlock() instanceof LeavesBlock || ground.is(BlockTags.LOGS));
            };
            if (ground.getFluidState().is(FluidTags.LAVA) || water && !good) continue;
            if (good) return water && kind().way == Way.WADE ? spot.below() : spot;
            fallback = spot;
        }
        return fallback;
    }

    /** Off the ground, across to the next perch, down again. Gulls circle a while first. */
    private final class FlightGoal extends Goal {
        private int time, circling;
        private @Nullable Vec3 centre;
        private double angle, radius, height, turn;

        FlightGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (isLeashed() || isPassenger()) return false;
            if (fright != null) return true;
            if (isBaby()) return false;
            // Over an edge, or blown off its perch.
            if (!onGround() && !isInWater()) return tickCount - landed > 80;
            int every = switch (kind().way) {
                case NIGHT -> AdventureProgress.isNight(((ServerLevel) level()).getOverworldClockTime()) ? 160 : 1800;
                case WADE -> 700;
                case SOAR -> 600;
                default -> 300;
            };
            return random.nextInt(reducedTickDelay(every)) == 0;
        }

        @Override
        public void start() {
            time = 0;
            circling = 0;
            boolean frightened = fright != null;
            Vec3 away = frightened ? position().subtract(fright).horizontal() : null;
            if (away != null && away.lengthSqr() < 0.01) away = null;
            takeOff();
            if (kind().way == Way.SOAR) {
                circling = 200 + random.nextInt(400);
                radius = 7 + random.nextDouble() * 8;
                turn = random.nextBoolean() ? 1 : -1;
                angle = random.nextDouble() * Mth.TWO_PI;
                Vec3 to = away == null ? new Vec3(random.nextGaussian(), 0, random.nextGaussian()) : away;
                centre = position().add(to.normalize().scale(radius + 4));
                height = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(centre.x), Mth.floor(centre.z)) + 7 + random.nextInt(9);
                height = Math.min(height, getY() + 24);
                return;
            }
            head(away, frightened ? 8 : 5);
        }

        private void head(@Nullable Vec3 away, int near) {
            BlockPos to = landing(away, near, 14);
            if (to != null) navigation.moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1.0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (!aloft || isLeashed() || isPassenger()) return false;
            if (circling > 0) return true;
            // Down, or nowhere left to go: then it glides to the ground below.
            return time < 400 && !navigation.isDone() && (time < 20 || !onGround() || navigation.isInProgress());
        }

        @Override
        public void tick() {
            time++;
            if (circling <= 0) return;
            if (--circling == 0) {
                head(null, 4);
                time = 0;
                return;
            }
            if (horizontalCollision) height = Math.min(height + 0.4, getY() + 12);
            angle += turn * 0.28 / radius;
            moveControl.setWantedPosition(centre.x + Math.cos(angle) * radius, height + Math.sin(angle * 2) * 1.2,
                    centre.z + Math.sin(angle) * radius, 1.0);
        }

        @Override
        public void stop() {
            fright = null;
            circling = 0;
            landed = tickCount;
            setAloft(false);
        }
    }

    /** From flower to flower, standing in the air before each. Butterflies also settle. */
    private final class HoverGoal extends Goal {
        private int wait;

        HoverGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (isLeashed()) return false;
            return fright != null || navigation.isDone() && --wait <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            return navigation.isInProgress();
        }

        @Override
        public void start() {
            Vec3 to = fright != null ? null : flower();
            if (to == null) {
                double angle = random.nextDouble() * Mth.TWO_PI, far = 3 + random.nextDouble() * 6;
                int x = Mth.floor(getX() + Math.cos(angle) * far), z = Mth.floor(getZ() + Math.sin(angle) * far);
                int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                double y = Math.abs(ground - getY()) > 10 ? getY() + random.nextInt(3) - 1 : ground + 1 + random.nextInt(4);
                to = new Vec3(x + 0.5, y, z + 0.5);
            }
            navigation.moveTo(to.x, to.y, to.z, fright == null ? 1.0 : 1.4);
        }

        private @Nullable Vec3 flower() {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int i = 0; i < 24; i++) {
                at.setWithOffset(blockPosition(), random.nextInt(15) - 7, random.nextInt(7) - 4, random.nextInt(15) - 7);
                if (level().getBlockState(at).is(BlockTags.FLOWERS)) return new Vec3(at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5);
            }
            return null;
        }

        @Override
        public void stop() {
            navigation.stop();
            fright = null;
            wait = reducedTickDelay(20 + random.nextInt(60));
            if (random.nextInt(kind() == WildlifeKind.GLIMMERWING ? 3 : 8) == 0) {
                setNoGravity(false);
                wait = reducedTickDelay(80 + random.nextInt(240));
            }
        }
    }

    /** Stands still a while, then takes a few steps, through shallow water if there is any near. */
    private final class WadeGoal extends RandomStrollGoal {
        WadeGoal() {
            super(SmallWildlife.this, 1.0, 140);
        }

        @Override
        protected @Nullable Vec3 getPosition() {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int i = 0; i < 30; i++) {
                at.setWithOffset(blockPosition(), random.nextInt(17) - 8, 0, random.nextInt(17) - 8);
                if (!level().hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
                at.setY(level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1);
                if (Math.abs(at.getY() - getY()) < 4 && level().getFluidState(at).is(FluidTags.WATER) && level().getBlockState(at.below()).isSolid())
                    return new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            }
            // In the water already: better stay than leave it.
            return isInWater() ? null : super.getPosition();
        }
    }

    /** Down to the water, about in it for a while, and out again. */
    private final class BatheGoal extends Goal {
        private int left, time;

        BatheGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (isBaby() || isLeashed() || !isInWater() && random.nextInt(reducedTickDelay(500)) != 0) return false;
            left = 200 + random.nextInt(500);
            time = 0;
            return head();
        }

        /** To water while the bath lasts, then to land. */
        private boolean head() {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int i = 0; i < 40; i++) {
                at.setWithOffset(blockPosition(), random.nextInt(33) - 16, 0, random.nextInt(33) - 16);
                if (!level().hasChunk(at.getX() >> 4, at.getZ() >> 4)) continue;
                at.setY(level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 1);
                if (Math.abs(at.getY() - getY()) > 5 || level().getFluidState(at).is(FluidTags.WATER) != left > 0) continue;
                if (navigation.moveTo(at.getX() + 0.5, left > 0 ? at.getY() : at.getY() + 1, at.getZ() + 0.5, 1.2)) return true;
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return time < 1600 && (left > 0 || isInWater());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            time++;
            if (isInWater()) left--;
            if (navigation.isDone() && !head() && !isInWater()) left = 0;
        }
    }

    // ---- Looks ----

    public int plumage() {
        return Mth.clamp(entityData.get(PLUMAGE), 0, Plumage.of(kind()).size() - 1);
    }

    public void setPlumage(int index) {
        entityData.set(PLUMAGE, index);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData group) {
        setPlumage(Plumage.pick(kind(), level.getBiome(blockPosition()), random));
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        AgeableMob young = super.getBreedOffspring(level, partner);
        if (young instanceof SmallWildlife small) {
            small.setPlumage(random.nextBoolean() && partner instanceof SmallWildlife other ? other.plumage() : plumage());
        }
        return young;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("plumage", Plumage.of(kind()).get(plumage()).name());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String name = input.getStringOr("plumage", "");
        List<Plumage> all = Plumage.of(kind());
        for (int i = 0; i < all.size(); i++) if (all.get(i).name().equals(name)) setPlumage(i);
    }

    // ---- Life ----

    /** They come and go with the players, unless someone looked after them. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return true;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean fed = isFood(stack);
        InteractionResult result = super.mobInteract(player, hand);
        if (fed && result.consumesAction()) setPersistenceRequired();
        return result;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        // Owls call at night.
        if (kind().way == Way.NIGHT && level() instanceof ServerLevel level && !AdventureProgress.isNight(level.getOverworldClockTime())) return null;
        return super.getAmbientSound();
    }

    @Override
    protected float getSoundVolume() {
        return kind().width < 0.45F ? 0.6F : 0.9F;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SmallWildlife>("move", 3, test -> {
            SmallWildlife animal = test.animatable();
            if (animal.isFlying()) return test.setAndContinue(FLY);
            if (animal.kind().way == Way.WADDLE && animal.isInWater()) return test.setAndContinue(SWIM);
            double dx = animal.getX() - animal.xo, dz = animal.getZ() - animal.zo;
            return test.setAndContinue(dx * dx + dz * dz > 2.0E-5 || animal.onClimbable() ? MOVE : IDLE);
        }));
    }
}
