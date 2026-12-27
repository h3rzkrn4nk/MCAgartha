package dev.agartha.entity;

import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
        moveRelative(getSpeed() * 0.1F, input);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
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
        playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6F, 0.6F);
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
}
