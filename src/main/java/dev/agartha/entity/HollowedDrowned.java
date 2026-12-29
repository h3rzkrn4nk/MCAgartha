package dev.agartha.entity;

import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * A Hollowed that went down with its city. It swims, walks the sea floor and drags a swimmer
 * toward it with a current; on dry ground the current fails it. Spawns in dark water in the ocean
 * biomes of {@code #agartha:drowned_hollowed_biomes} and from Atlantis's spawners.
 */
public class HollowedDrowned extends Hollowed {
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("move.swim");
    private static final float TRIDENT_CHANCE = 0.15F;
    private static final int LASH_COOLDOWN = 100;
    private static final double LASH_MIN = 3.0, LASH_RANGE = 8.0, LASH_PULL = 0.8;
    /** One natural spawn attempt in this many succeeds: the ocean has no other monster to outweigh it. */
    private static final int WATER_SPAWN_CHANCE = 1200;
    /** The share of its speed it pushes with in water: about 1.2 blocks a second on the attack. The game rounds a push
     *  under 0.003 a tick down to nothing, so with much less it would never gather way and all but hang in the water. */
    static final float SWIM_PUSH = 0.25F;
    /** The gap at which it stops swimming at its target and strikes from there. */
    private static final double ARMS_LENGTH = 0.5;

    private int lash = LASH_COOLDOWN;

    public HollowedDrowned(EntityType<? extends HollowedDrowned> type, Level level) {
        super(type, level);
        this.moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.5F, 1.0F, false);
        setPathfindingMalus(PathType.WATER, 0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Hollowed.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    /** Water at the feet and below, and dark; a spawner asks neither. */
    public static boolean checkDrownedSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level,
            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (MobSpawnType.isSpawner(reason)) return true;
        if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getFluidState(pos.below()).is(FluidTags.WATER)) {
            return false;
        }
        if (!MobSpawnType.ignoresLightRequirements(reason) && !Monster.isDarkEnoughToSpawn(level, pos, random)) {
            return false;
        }
        boolean natural = reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION;
        return !natural || random.nextInt(WATER_SPAWN_CHANCE) == 0;
    }

    /** The rules above are the whole test: a monster's usual one turns it away from Atlantis's lanterns. */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    /** Water is no obstruction. */
    @Override
    public boolean checkSpawnObstruction(LevelReader level) {
        return level.isUnobstructed(this);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // It neither surfaces to float nor keeps its strolls out of the water.
        goalSelector.removeAllGoals(goal -> goal instanceof FloatGoal || goal instanceof WaterAvoidingRandomStrollGoal);
        goalSelector.addGoal(6, new RandomSwimmingGoal(this, 0.8, 40));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    public void travel(Vec3 input) {
        if (!isEffectiveAi() || !isInWater()) {
            super.travel(input);
            return;
        }
        moveRelative(getSpeed() * SWIM_PUSH, input);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
    }

    /** Within arm's reach it holds its place and faces its target; it would drift into it and turn on the spot. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target == null || !isInWater() || !getBoundingBox().inflate(ARMS_LENGTH).intersects(target.getBoundingBox())) return;
        getNavigation().stop();
        double dx = target.getX() - getX(), dz = target.getZ() - getZ();
        if (dx * dx + dz * dz > 0.04) {
            setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-dx, dz)), 10));
            setYBodyRot(getYRot());
        }
        getLookControl().setLookAt(target, 30, 30);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void equip(RandomSource random) {
        super.equip(random);
        if (random.nextFloat() < TRIDENT_CHANCE) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        // The violet silt it stirs up.
        if (isInWater() && tickCount % 6 == 0 && getDeltaMovement().lengthSqr() > 0.002) {
            level.sendParticles(ParticleTypes.WITCH, getX(), getY() + 0.4, getZ(), 2, 0.25, 0.2, 0.25, 0.0);
        }
        if (lash > 0) {
            lash--;
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isInWater() || !isInWater()) return;
        double distance = distanceTo(target);
        if (distance < LASH_MIN || distance > LASH_RANGE || !getSensing().hasLineOfSight(target)) return;
        lash(level, target);
    }

    /** The current lash: it drags {@code target} toward itself. */
    public void lash(ServerLevel level, LivingEntity target) {
        lash = LASH_COOLDOWN;
        Vec3 pull = position().subtract(target.position()).normalize().scale(LASH_PULL);
        target.push(pull.x, pull.y, pull.z);
        target.hurtMarked = true;
        Vec3 step = target.position().subtract(position()).scale(1.0 / 8);
        for (int i = 1; i < 8; i++) {
            Vec3 at = position().add(step.scale(i));
            level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 1.0, at.z, 3, 0.1, 0.1, 0.1, 0.0);
        }
        playSound(dev.agartha.registry.AgarthaSounds.voice("drowned_warden", "lash"), 0.6F, 1.0F);
        triggerAnim("current", "lash");
    }

    @Override
    protected RawAnimation locomotion(boolean moving) {
        return moving && isInWater() ? SWIM : super.locomotion(moving);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        super.registerControllers(controllers);
        controllers.add(new AnimationController<HollowedDrowned>(this, "current", 1, test -> PlayState.STOP)
                .triggerableAnim("lash", RawAnimation.begin().thenPlay("attack.lash")));
    }

    @Override
    protected String voiceName() {
        return "hollowed_drowned";
    }
}
