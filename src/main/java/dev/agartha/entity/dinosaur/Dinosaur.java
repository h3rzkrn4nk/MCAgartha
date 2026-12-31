package dev.agartha.entity.dinosaur;

import dev.agartha.Agartha;
import dev.agartha.registry.AgarthaDinosaurs;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A dinosaur that lives on land, and the base of those that don't. What it is like comes from its
 * {@link DinosaurKind}: timid kinds keep away from people and hunters, plant eaters graze in herds and turn on
 * whoever hurts one of them, and hunters stalk players and, when they are hungry, smaller dinosaurs and animals.
 */
public class Dinosaur extends Animal implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("move.run");
    /** Ticks from the start of a strike to the moment it lands, as animated. */
    private static final int WINDUP = 7;
    /** The least time (ticks) a meal lasts a hunter, and at most twice that: until then it leaves animals alone. */
    private static final int FED = 12000;
    /** How often (one tick in so many) a hungry hunter looks about for prey. */
    private static final int LOOK_FOR_PREY = 300;
    /** The livestock, game and fish a hungry hunter takes besides smaller dinosaurs. */
    public static final TagKey<EntityType<?>> PREY = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "hunter_prey"));
    private static final int GRAZE_TICKS = 80, ROAR_COOLDOWN = 600;
    /** Kinds this large push through leaves that grew there; built hedges stand. */
    private static final int CRUSHES_LEAVES = 4;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int fed;
    private int roarCooldown;

    public Dinosaur(EntityType<? extends Dinosaur> type, Level level) {
        super(type, level);
        DinosaurKind kind = kind();
        this.xpReward = kind.manner == DinosaurKind.Manner.HUNTER ? kind.size * 3 : kind.size;
    }

    /** Looked up each time: the goals ask while the superclass is still being constructed. */
    public final DinosaurKind kind() {
        return DinosaurKind.of(getType());
    }

    public static AttributeSupplier.Builder createAttributes(DinosaurKind kind) {
        return Animal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, kind.stats.health())
                .add(Attributes.ARMOR, kind.stats.armor())
                .add(Attributes.ATTACK_DAMAGE, kind.stats.damage())
                .add(Attributes.ATTACK_KNOCKBACK, kind.stats.knockback())
                .add(Attributes.KNOCKBACK_RESISTANCE, kind.size >= 4 ? 0.8 : kind.size == 2 ? 0.2 : 0.0)
                .add(Attributes.MOVEMENT_SPEED, kind.gait.speed())
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, kind.size >= 4 ? 1.25 : 1.0);
    }

    // ---- Behavior ----

    @Override
    protected void registerGoals() {
        DinosaurKind kind = kind();
        double run = kind.gait.run();
        boolean timid = kind.manner == DinosaurKind.Manner.TIMID;
        if (kind.realm == DinosaurKind.Realm.LAND) goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, run) {
            @Override
            protected boolean shouldPanic() {
                // A grown fighter stands its ground, unless it burns or freezes.
                return super.shouldPanic() && (timid || isBaby() || isOnFire() || isFreezing());
            }
        });
        if (timid) {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 7.0F, 1.2, run,
                    entity -> entity instanceof Player player && !player.isCreative() && !player.isSpectator()
                            && !player.isDiscrete() && !isFood(player.getMainHandItem()) && !isFood(player.getOffhandItem())));
            goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Dinosaur.class, 10.0F, 1.2, run,
                    entity -> entity instanceof Dinosaur other && other.kind().hunts(kind)));
        } else {
            goalSelector.addGoal(2, new StrikeGoal(run));
        }
        goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        goalSelector.addGoal(4, new TemptGoal(this, 1.1, this::isFood, false));
        goalSelector.addGoal(5, new FollowParentGoal(this, 1.2));
        goalSelector.addGoal(6, new HerdGoal());
        if (kind.grazes()) goalSelector.addGoal(7, new GrazeGoal());
        addWanderGoal(8);
        if (kind.realm != DinosaurKind.Realm.WATER) {
            goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F + 2 * kind.size));
            goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        }

        if (timid) return;
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !isBaby() && super.canUse();
            }

            @Override
            protected void alertOther(Mob other, LivingEntity attacker) {
                // Every kind shares a class: only the herd answers.
                if (other.getType() == Dinosaur.this.getType() && !other.isBaby()) super.alertOther(other, attacker);
            }
        }.setAlertOthers());
        if (kind.manner == DinosaurKind.Manner.DEFENSIVE) dev.agartha.entity.CorruptedCreatures.addHostility(this, this::canChase);
        if (kind.manner != DinosaurKind.Manner.HUNTER) return;
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !isBaby() && canChase(target)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Dinosaur.class, LOOK_FOR_PREY, true, true,
                target -> !isBaby() && fed <= 0 && canChase(target)
                        && target instanceof Dinosaur prey && kind.hunts(prey.kind())));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Mob.class, LOOK_FOR_PREY, true, false,
                target -> !isBaby() && fed <= 0 && canChase(target) && isPrey(target)) {
            /** Only what it can walk or swim right up to: a fence keeps livestock safe, also from a bite over the top. */
            @Override
            protected void findTarget() {
                super.findTarget();
                if (target == null) return;
                Path path = getNavigation().createPath(target, 0);
                if (path == null || !path.canReach()) target = null;
            }
        });
    }

    protected void addWanderGoal(int priority) {
        goalSelector.addGoal(priority, new WaterAvoidingRandomStrollGoal(this, 1.0));
    }

    /** An animal it may take when hungry. Named and leashed ones belong to somebody. */
    private boolean isPrey(LivingEntity target) {
        return target.getType().is(PREY) && !target.hasCustomName() && !(target instanceof Mob mob && mob.isLeashed())
                && (kind().realm != DinosaurKind.Realm.LAND || !target.isInWater());
    }

    /** Whether it could follow {@code target} where it is. */
    protected boolean canChase(LivingEntity target) {
        return true;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        LivingEntity before = getTarget();
        super.setTarget(target);
        if (target != null && before == null && getTarget() == target && kind().roars() && roarCooldown <= 0 && !isBaby()) {
            roarCooldown = ROAR_COOLDOWN;
            triggerAnim("action", "roar");
            playSound(AgarthaDinosaurs.sound(kind(), "call"), 1.0F + kind().size * 0.4F, getVoicePitch());
        }
    }

    /** Heads reach out past the hitbox. */
    @Override
    protected AABB getAttackBoundingBox() {
        double reach = 0.25 * kind().size * getAgeScale();
        return super.getAttackBoundingBox().inflate(reach, 0.0, reach);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        // Plant eaters strike with horn, tail or skull.
        playSound(kind().diet == DinosaurKind.Diet.PLANTS ? dev.agartha.registry.AgarthaSounds.cue("entity.dinosaur.strike") : dev.agartha.registry.AgarthaSounds.cue("entity.dinosaur.bite"),
                getSoundVolume(), kind().size >= 4 ? 0.85F : 1.1F);
        if (target instanceof LivingEntity living && living.isDeadOrDying()) {
            fed = FED + random.nextInt(FED);
            heal(getMaxHealth() * 0.2F);
        }
        return hurt;
    }

    /** A hunter eats what it takes: its prey leaves no loot and no experience. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        boolean drops = super.killedEntity(level, victim);
        return drops && !(kind().manner == DinosaurKind.Manner.HUNTER && (victim instanceof Dinosaur || victim.getType().is(PREY)));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        dev.agartha.entity.CorruptedCreatures.tick(this);
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (fed > 0) fed--;
        if (roarCooldown > 0) roarCooldown--;
        if (horizontalCollision && kind().size >= CRUSHES_LEAVES && !isBaby() && !getNavigation().isDone()) crushLeaves(level);
    }

    private void crushLeaves(ServerLevel level) {
        if (!net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, this)) return;
        AABB box = getBoundingBox().inflate(0.3, 0.0, 0.3);
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)) level.destroyBlock(pos, false, this);
        }
    }

    // ---- Life ----

    /** It comes into the world with its last meal some way behind it, so that a pack isn't hungry all at once. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
            @Nullable SpawnGroupData group) {
        fed = random.nextInt(FED);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(kind().diet.food);
    }

    @Override
    public boolean canMate(Animal partner) {
        return partner.getType() == getType() && super.canMate(partner);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        AgeableMob young = (AgeableMob) getType().create(level);
        if (young != null) young.setPersistenceRequired();
        return young;
    }

    /** The great kinds hatch small. */
    @Override
    public float getAgeScale() {
        return isBaby() ? babyScale(kind()) : 1.0F;
    }

    public static float babyScale(DinosaurKind kind) {
        return kind.size >= 4 ? 0.35F : 0.5F;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return kind().range.herd();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        output.putInt("fed", fed);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        fed = input.getInt("fed");
    }

    // ---- Sounds ----

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return AgarthaDinosaurs.sound(kind(), "ambient");
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return AgarthaDinosaurs.sound(kind(), "hurt");
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return AgarthaDinosaurs.sound(kind(), "death");
    }

    @Override
    protected void usePlayerItem(Player player, InteractionHand hand, ItemStack stack) {
        playSound(AgarthaDinosaurs.EAT.get(), 0.8F, getVoicePitch());
        super.usePlayerItem(player, hand, stack);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200 + 40 * kind().size;
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F + 0.25F * kind().size;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (kind().size >= 4 && !isBaby()) playSound(AgarthaDinosaurs.STEP.get(), 0.12F * kind().size, kind().size == 5 ? 0.85F : 1.1F);
        else super.playStepSound(pos, state);
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Dinosaur>(this, "move", 5, test -> {
            Dinosaur dinosaur = test.getAnimatable();
            double dx = dinosaur.getX() - dinosaur.xo, dz = dinosaur.getZ() - dinosaur.zo, dy = dinosaur.getY() - dinosaur.yo;
            float speed = (float) Math.sqrt(dx * dx + dz * dz + (dinosaur.isInWater() ? dy * dy : 0));
            boolean running = speed > (dinosaur.kind().gait.walkPace() + dinosaur.kind().gait.runPace()) / 2;
            RawAnimation clip = dinosaur.locomotion(speed > 0.008F, running);
            float pace = clip == IDLE ? 0 : running ? dinosaur.kind().gait.runPace() : dinosaur.kind().gait.walkPace();
            // Little legs take more steps.
            test.setControllerSpeed(pace <= 0 ? 1.0F : Mth.clamp(speed / (pace * dinosaur.getAgeScale()), 0.6F, 2.0F));
            return test.setAndContinue(clip);
        }));
        AnimationController<Dinosaur> action = new AnimationController<Dinosaur>(this, "action", 3, test -> PlayState.STOP)
                .triggerableAnim("strike", RawAnimation.begin().thenPlay("attack.strike"));
        if (kind().roars()) action.triggerableAnim("roar", RawAnimation.begin().thenPlay("misc.roar"));
        if (kind().grazes()) action.triggerableAnim("graze", RawAnimation.begin().thenPlay("misc.graze"));
        controllers.add(action);
    }

    protected RawAnimation locomotion(boolean moving, boolean running) {
        return !moving ? IDLE : running ? RUN : WALK;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    // ---- Goals ----

    /** Melee whose blow lands when the animation does: step back in time and it misses. */
    private final class StrikeGoal extends MeleeAttackGoal {
        private int windup;
        private boolean charging;

        StrikeGoal(double speed) {
            super(Dinosaur.this, speed, true);
        }

        @Override
        public boolean canUse() {
            return !isBaby() && super.canUse();
        }

        @Override
        public void stop() {
            super.stop();
            charging = false;
            windup = 0;
        }

        @Override
        public void tick() {
            super.tick();
            LivingEntity target = getTarget();
            if (target == null || kind().manner != DinosaurKind.Manner.HUNTER) return;
            // Close quietly on distant prey. Commit to a charge once in striking distance.
            double rush = 7 + kind().body.width();
            if (distanceToSqr(target) < rush * rush) charging = true;
            if (distanceToSqr(target) > (rush + 5) * (rush + 5)) charging = false;
            getNavigation().setSpeedModifier(windup > 0 ? 0.45 : charging ? kind().gait.run() : 1.15);
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (windup > 0) {
                if (--windup == 0 && isWithinMeleeAttackRange(target) && getSensing().hasLineOfSight(target)) {
                    doHurtTarget(target);
                }
            } else if (canPerformAttack(target)) {
                resetAttackCooldown();
                triggerAnim("action", "strike");
                windup = WINDUP;
            }
        }
    }

    /** Wanders back when the rest of the herd has drifted off. */
    private final class HerdGoal extends Goal {
        private static final double NEAR = 9.0, FAR = 28.0;
        private Dinosaur companion;
        private Path route;
        private int refresh;
        private double spacing;

        HerdGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (kind().range.herd() < 2 || getTarget() != null || random.nextInt(reducedTickDelay(80)) != 0) return false;
            List<Dinosaur> herd = level().getEntitiesOfClass(Dinosaur.class, getBoundingBox().inflate(FAR, 8.0, FAR),
                    other -> other != Dinosaur.this && other.getType() == getType() && other.isAlive());
            companion = null;
            for (Dinosaur other : herd) {
                if (other.isBaby()) continue;
                if (companion == null || distanceToSqr(other) < distanceToSqr(companion)) companion = other;
            }
            double near = NEAR + getBbWidth();
            if (companion == null || distanceToSqr(companion) <= near * near) return false;
            spacing = getBbWidth() + 3 + random.nextDouble() * 2;
            route = getNavigation().createPath(companion, (int) spacing);
            return route != null && route.canReach();
        }

        @Override
        public void start() {
            getNavigation().moveTo(route, 1.1);
            refresh = tickCount + 20;
        }

        @Override
        public boolean canContinueToUse() {
            return companion.isAlive() && getTarget() == null && !getNavigation().isDone()
                    && distanceToSqr(companion) > spacing * spacing && distanceToSqr(companion) <= FAR * FAR;
        }

        @Override
        public void tick() {
            if (tickCount < refresh) return;
            refresh = tickCount + 20;
            if (route.getTarget().distSqr(companion.blockPosition()) < 9) return;
            Path next = getNavigation().createPath(companion, (int) spacing);
            if (next == null || !next.canReach()) {
                getNavigation().stop();
                return;
            }
            route = next;
            getNavigation().moveTo(route, 1.1);
        }

        @Override
        public void stop() {
            getNavigation().stop();
            companion = null;
            route = null;
        }
    }

    /** Stands and feeds for a few seconds. */
    private final class GrazeGoal extends Goal {
        private int left;

        GrazeGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return onGround() && !isInWater() && getTarget() == null && random.nextInt(reducedTickDelay(260)) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && getTarget() == null;
        }

        @Override
        public void start() {
            left = adjustedTickDelay(GRAZE_TICKS);
            getNavigation().stop();
            triggerAnim("action", "graze");
        }

        @Override
        public void tick() {
            left--;
        }
    }
}
