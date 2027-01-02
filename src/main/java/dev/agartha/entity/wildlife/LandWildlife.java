package dev.agartha.entity.wildlife;

import dev.agartha.registry.AgarthaWildlife;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import javax.annotation.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The wildlife that walks, climbs or flies. Every kind gives something to a gentle hand: its
 * {@link WildlifeKind#tool} takes a harvest that grows back, worth more over time than what it drops.
 */
public class LandWildlife extends Animal implements GeoEntity, FlyingAnimal {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("move.fly");
    private static final EntityDataAccessor<Boolean> CLIMBING =
            SynchedEntityData.defineId(LandWildlife.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until a harvest has grown back. */
    public static final int REGROW = 6000;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int regrow;

    public LandWildlife(EntityType<? extends LandWildlife> type, Level level) {
        super(type, level);
        if (kind() == WildlifeKind.GREAT_CANOPY_BIRD) moveControl = new FlyingMoveControl(this, 10, false);
    }

    /** Looked up each time: the goals ask while the superclass is still being constructed. */
    public final WildlifeKind kind() {
        return WildlifeKind.of(getType());
    }

    protected boolean flies() {
        return kind() == WildlifeKind.GREAT_CANOPY_BIRD;
    }

    private boolean climbs() {
        return kind() == WildlifeKind.CLOUD_SPINNER || kind() == WildlifeKind.COCONUT_CRAB;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMBING, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind().damage > 0) {
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.4, true) {
                @Override
                public boolean canUse() {
                    return !isBaby() && super.canUse();
                }
            });
            dev.agartha.entity.CorruptedCreatures.addHostility(this, target -> true);
            HurtByTargetGoal revenge = new HurtByTargetGoal(this) {
                @Override
                public boolean canUse() {
                    return !isBaby() && super.canUse();
                }

                @Override
                protected void alertOther(net.minecraft.world.entity.Mob other, net.minecraft.world.entity.LivingEntity attacker) {
                    // Every kind shares a class: only its own answer.
                    if (other.getType() == LandWildlife.this.getType() && !other.isBaby()) super.alertOther(other, attacker);
                }
            };
            targetSelector.addGoal(1, kind() == WildlifeKind.MOSS_BACKED_RIVER_BEAST ? revenge.setAlertOthers() : revenge);
        } else {
            goalSelector.addGoal(1, new PanicGoal(this, 1.5));
        }
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, this::isFood, false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(5, flies() ? new WaterAvoidingRandomFlyingGoal(this, 1.0) : new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 7.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (kind() == WildlifeKind.GREAT_CANOPY_BIRD) {
            var flying = new FlyingPathNavigation(this, level);
            flying.setCanFloat(true);
            return flying;
        }
        return climbs() ? new WallClimberNavigation(this, level) : super.createNavigation(level);
    }

    // ---- Moving ----

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && climbs()) entityData.set(CLIMBING, horizontalCollision);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        dev.agartha.entity.CorruptedCreatures.tick(this);
        if (!level().isClientSide() && regrow > 0) regrow--;
        Vec3 movement = getDeltaMovement();
        // Glides down on open wings.
        if (flies() && !onGround() && movement.y < 0) setDeltaMovement(movement.multiply(1.0, 0.6, 1.0));
    }

    @Override
    public boolean onClimbable() {
        return entityData.get(CLIMBING);
    }

    @Override
    protected boolean isFlapping() {
        return isFlying() && tickCount % 14 == 0;
    }

    @Override
    protected void onFlap() {
        playSound(dev.agartha.registry.AgarthaSounds.cue("entity.great_canopy_bird.flap"), 0.6F, 0.95F + random.nextFloat() * 0.1F);
    }

    @Override
    public boolean isFlying() {
        return flies() && !onGround();
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
        if (!flies() && !climbs() && kind() != WildlifeKind.GEODE_CRAWLER) super.checkFallDamage(ya, onGround, onState, pos);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        if (kind() != WildlifeKind.CLOUD_SPINNER || !state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, speedMultiplier);
    }

    // ---- The harvest ----

    public boolean readyForHarvest() {
        return regrow <= 0 && isAlive() && !isBaby();
    }

    /** Ticks until its harvest has grown back. Only the server counts them. */
    public int regrowTicks() {
        return Math.max(0, regrow);
    }

    private boolean takesHarvest(ItemStack stack) {
        return switch (kind().tool) {
            case NONE -> false;
            case BRUSH -> stack.canPerformAction(ItemAbilities.BRUSH_BRUSH);
            case SHEARS -> stack.canPerformAction(ItemAbilities.SHEARS_HARVEST);
            case PICKAXE -> stack.is(ItemTags.PICKAXES);
        };
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!takesHarvest(stack)) return super.mobInteract(player, hand);
        if (!(level() instanceof ServerLevel level)) return InteractionResult.CONSUME;
        if (!readyForHarvest()) return InteractionResult.PASS;
        regrow = REGROW;
        var loot = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, position())
                .withParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.GIFT);
        level.getServer().reloadableRegistries().getLootTable(kind().harvest()).getRandomItems(loot).forEach(this::spawnAtLocation);
        playSound(switch (kind().tool) {
            case BRUSH -> SoundEvents.ARMADILLO_BRUSH;
            case PICKAXE -> SoundEvents.AMETHYST_CLUSTER_BREAK;
            default -> SoundEvents.SHEEP_SHEAR;
        });
        gameEvent(GameEvent.ENTITY_INTERACT, player);
        stack.hurtAndBreak(1, player, getSlotForHand(hand));
        setPersistenceRequired();
        return InteractionResult.SUCCESS;
    }

    // ---- Life ----

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(kind().food);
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

    /** Cave life comes and goes with the players, as bats do; the rest stays. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return kind().home == WildlifeKind.Home.CAVE;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return kind().group;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        output.putInt("regrow", regrow);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        regrow = input.getInt("regrow");
    }

    // ---- Sounds and looks ----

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
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, test -> {
            LandWildlife animal = test.getAnimatable();
            if (animal.isFlying()) return test.setAndContinue(FLY);
            double dx = animal.getX() - animal.xo, dz = animal.getZ() - animal.zo;
            return test.setAndContinue(dx * dx + dz * dz > 1.0E-5 || animal.onClimbable() ? MOVE : IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
