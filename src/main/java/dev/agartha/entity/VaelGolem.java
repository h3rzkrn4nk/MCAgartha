package dev.agartha.entity;

import dev.agartha.npc.HamletRaids;
import dev.agartha.npc.VaelNpc;
import dev.agartha.registry.AgarthaBlocks;
import dev.agartha.registry.AgarthaSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The defender a Vael settlement wakes when raiders come ({@link HamletRaids}). It climbs out of the ground, fights whatever
 * threatens the villagers and sinks back into the earth when the raid is over. It belongs to the villagers: no player can hurt it.
 */
public final class VaelGolem extends AbstractGolem implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle"), WALK = RawAnimation.begin().thenLoop("move.walk"),
            STRIKE = RawAnimation.begin().thenPlay("attack.strike"), RISE = RawAnimation.begin().thenPlayAndHold("misc.rise"),
            SINK = RawAnimation.begin().thenPlayAndHold("misc.sink");
    private static final byte STANDING = 0, RISING = 1, SINKING = 2;
    private static final EntityDataAccessor<Byte> GROUND = SynchedEntityData.defineId(VaelGolem.class, EntityDataSerializers.BYTE);
    /** How long it takes to climb out of the ground or sink into it. */
    public static final int GROUND_TICKS = 40;
    public static final int BASE_HEALTH = 120, HEALTH_PER_TIER = 30;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int groundTicks;

    public VaelGolem(EntityType<? extends VaelGolem> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        // It can't swim, so it goes round.
        setPathfindingMalus(PathType.WATER, -1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, BASE_HEALTH).add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROUND, STANDING);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(2, new MoveTowardsTargetGoal(this, 0.9, 32));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false,
                target -> target instanceof Enemy && !(target instanceof Creeper)));
    }

    /** Sets it on its way out of the ground, with the strength a raid of this level calls for. */
    public void rise(int tier) {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(BASE_HEALTH + HEALTH_PER_TIER * (tier - 1));
        setHealth(getMaxHealth());
        ground(RISING);
    }

    /** Climbs out of the ground at another place, as it is. */
    public void riseAgain() {
        ground(RISING);
    }

    /** Sinks into the ground and is gone. */
    public void sink() {
        if (entityData.get(GROUND) != SINKING) ground(SINKING);
    }

    private void ground(byte state) {
        entityData.set(GROUND, state);
        groundTicks = GROUND_TICKS;
        getNavigation().stop();
        setTarget(null);
        playSound(voice("rise"), 1.4F, state == RISING ? 0.8F : 0.6F);
    }

    /** Whether it stands on the ground, neither climbing out of it nor sinking into it. */
    public boolean standing() {
        return entityData.get(GROUND) == STANDING;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || !standing();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (!standing()) {
            if (groundTicks % 4 == 0) {
                BlockState below = level.getBlockState(getOnPos());
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? AgarthaBlocks.VAEL_STONE.get().defaultBlockState() : below),
                        getX(), getY() + 0.1, getZ(), 24, 0.7, 0.1, 0.7, 0.1);
            }
            if (--groundTicks > 0) return;
            if (entityData.get(GROUND) == SINKING) discard();
            else entityData.set(GROUND, STANDING);
        } else if (tickCount % 20 == 0 && !HamletRaids.called(level, this)) {
            sink();
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return !standing() || source.is(DamageTypeTags.IS_FALL) || source.getEntity() instanceof Player || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player || target instanceof VaelNpc || target instanceof VaelGolem) && super.canAttack(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("act", "strike");
        playSound(voice("strike"), 1, 0.9F);
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity living)
            target.push(0, 0.35 * Math.max(0, 1 - living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0);
        return hurt;
    }

    /** It walks past the villagers it guards: whoever cowers in its way would hold it up. */
    @Override
    public void push(Entity other) {
        if (!(other instanceof VaelNpc)) super.push(other);
    }

    @Override
    protected void doPush(Entity other) {
        if (!(other instanceof VaelNpc)) super.doPush(other);
    }

    /** Its arms are long: without this it stops just short of whoever stands in a corner. */
    @Override
    protected AABB getAttackBoundingBox() {
        return super.getAttackBoundingBox().inflate(0.9, 0, 0.9);
    }

    @Override
    protected int decreaseAirSupply(int air) {
        return air;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** 1.21.1 does not save a mob's home, as 26.1.2 does. Without it the golem would sink after a reload. */
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!hasRestriction()) return;
        tag.putLong("home", getRestrictCenter().asLong());
        tag.putInt("home_radius", (int) getRestrictRadius());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("home")) restrictTo(BlockPos.of(tag.getLong("home")), tag.getInt("home_radius"));
    }

    private static SoundEvent voice(String sound) {
        return AgarthaSounds.voice("vael_golem", sound);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return voice("death");
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(voice("step"), 0.8F, 0.9F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VaelGolem>(this, "move", 5, test -> test.setAndContinue(test.isMoving() ? WALK : IDLE)));
        // Without a blend, or it would stand there for a moment before it starts to climb.
        controllers.add(new AnimationController<VaelGolem>(this, "ground", 0, test -> switch (entityData.get(GROUND)) {
            case RISING -> test.setAndContinue(RISE);
            case SINKING -> test.setAndContinue(SINK);
            default -> PlayState.STOP;
        }));
        controllers.add(new AnimationController<VaelGolem>(this, "act", 2, test -> PlayState.STOP).triggerableAnim("strike", STRIKE));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
