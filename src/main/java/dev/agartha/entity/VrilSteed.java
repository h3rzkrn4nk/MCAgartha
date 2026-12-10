package dev.agartha.entity;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.registry.AgarthaEntities;
import dev.agartha.registry.AgarthaMagic;
import dev.agartha.vril.Spells;
import dev.agartha.vril.VrilBalance;
import dev.agartha.vril.VrilData;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * The Vril Steed (design §8): a stag of Vril called with {@code Self · Steed} (Wayfarer tier 2).
 * Only its summoner rides it. It draws {@link VrilBalance#STEED_UPKEEP_PER_SECOND} Vril a second
 * from them and fades when that runs dry, when they go too far, leave or die, or when they cast
 * the spell again. It is never saved: a new cast calls a new steed, so it can't be lost.
 */
public final class VrilSteed extends PathfinderMob implements PlayerRideableJumping, GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("move.run");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID owner;
    /** Steed 5: it runs on water as on the ground. Synced, because the rider's client moves it. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> WATER_WALKER =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    /** The form the Binding gave it: 0 stag, 1 cat, 2 serpent (synced, for its colour). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> FORM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    private float playerJumpPendingScale;
    private boolean jumping;

    public VrilSteed(EntityType<? extends VrilSteed> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, VrilBalance.STEED_SPEED)
                .add(Attributes.JUMP_STRENGTH, 0.85)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SAFE_FALL_DISTANCE, 12.0);
    }

    /**
     * {@code Self · Steed}: calls the caster's steed under them. (A cast while a steed of theirs is
     * out only sends it away, for free: {@code Spells} checks {@link #dismissAll} first.)
     */
    public static void summon(ServerLevel level, ServerPlayer player) {
        dismissAll(level, player);
        if (player.isPassenger()) player.stopRiding();
        VrilSteed steed = AgarthaEntities.VRIL_STEED.get().create(level);
        if (steed == null) return;
        steed.owner = player.getUUID();
        steed.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0F);
        steed.yHeadRot = steed.yBodyRot = player.getYRot();
        dev.agartha.vril.SpellLevels.steedSummoned(steed, player);
        int form = dev.agartha.vril.Spells.data(player).steedForm();
        steed.entityData.set(FORM, form);
        // The serpent runs on water; the cat is quicker and leaps higher (the Binding, Rituals.md).
        steed.entityData.set(WATER_WALKER, dev.agartha.vril.SpellLevels.steedWalksOnWater(player)
                || form == dev.agartha.vril.RitualResults.SERPENT);
        if (form == dev.agartha.vril.RitualResults.CAT) {
            var speed = steed.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(speed.getBaseValue() * 1.15);
            var jump = steed.getAttribute(Attributes.JUMP_STRENGTH);
            if (jump != null) jump.setBaseValue(jump.getBaseValue() * 1.2);
        }
        if (!level.addFreshEntity(steed)) return;
        player.startRiding(steed);
        level.sendParticles(AgarthaMagic.SPELL_WARD.get(), steed.getX(), steed.getY() + 0.8, steed.getZ(),
                40, 0.6, 0.6, 0.6, 0.05);
        level.playSound(null, steed.blockPosition(), SoundEvents.ALLAY_AMBIENT_WITH_ITEM, SoundSource.NEUTRAL, 1.0F, 0.6F);
    }

    /** Fades every steed {@code player} summoned that is within reach; returns how many. */
    public static int dismissAll(ServerLevel level, ServerPlayer player) {
        int count = 0;
        for (VrilSteed steed : level.getEntitiesOfClass(VrilSteed.class,
                player.getBoundingBox().inflate(VrilBalance.STEED_LEASH_RANGE * 2),
                s -> player.getUUID().equals(s.owner))) {
            steed.fade(null);
            count++;
        }
        return count;
    }

    /**
     * Never written to the world: a steed lives only while its summoner is near. (The type can't
     * be {@code noSave}, because vanilla refuses riders on entity types that can't be saved.)
     */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATER_WALKER, false);
        builder.define(FORM, 0);
    }

    public int form() {
        return entityData.get(FORM);
    }

    public boolean walksOnWater() {
        return entityData.get(WATER_WALKER);
    }

    /** Steed 5: water holds it up like ground. */
    @Override
    public boolean canStandOnFluid(net.minecraft.world.level.material.FluidState fluid) {
        return walksOnWater() && fluid.is(net.minecraft.tags.FluidTags.WATER);
    }

    public @Nullable UUID owner() {
        return owner;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    public void tick() {
        super.tick();
        if (onGround()) jumping = false;
        // A water-walking steed that slipped under the surface bobs back up onto it.
        if (walksOnWater() && isInWater()) {
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x, Math.max(m.y, 0.12), m.z);
            if (level().getFluidState(blockPosition().above()).isEmpty()) jumping = false;
        }
        if (level() instanceof ServerLevel server) {
            // A steed loaded with its rider (who logged out riding it) has no summoner: it fades at once.
            if (owner == null || tickCount % 20 == 0) upkeep(server);
        } else if (random.nextInt(3) == 0) {
            level().addParticle(AgarthaMagic.SPELL_WARD.get(), getRandomX(0.6), getRandomY(), getRandomZ(0.6),
                    0, 0.02, 0);
        }
    }

    /**
     * Ridden and in the air after a jump or a drop, the steed glides: it sinks no faster than
     * {@link VrilBalance#STEED_GLIDE_FALL_SPEED} while the rider steers it on. (Runs on the side
     * that moves it: the rider's client.)
     */
    @Override
    public void travel(Vec3 input) {
        super.travel(input);
        Vec3 motion = getDeltaMovement();
        if (isVehicle() && !onGround() && !isInWater() && (jumping || fallDistance > 1.0)
                && motion.y < -VrilBalance.STEED_GLIDE_FALL_SPEED) {
            setDeltaMovement(motion.x, -VrilBalance.STEED_GLIDE_FALL_SPEED, motion.z);
            if (level().isClientSide() && random.nextInt(2) == 0) {
                level().addParticle(AgarthaMagic.SPELL_WARD.get(), getRandomX(0.8), getY() + 0.1, getRandomZ(0.8),
                        0, -0.02, 0);
            }
        }
    }

    /** One second of upkeep: the summoner pays, or the steed fades. */
    private void upkeep(ServerLevel level) {
        Player summoner = owner == null ? null : level.getPlayerByUUID(owner);
        if (!(summoner instanceof ServerPlayer player) || !player.isAlive()
                || player.distanceToSqr(this) > VrilBalance.STEED_LEASH_RANGE * VrilBalance.STEED_LEASH_RANGE) {
            fade(null);
            return;
        }
        if (player.getAbilities().instabuild) return;
        // Leyline stride (Wayfarer 5): the Steed runs free on a leyline.
        if (player instanceof ServerPlayer sp && dev.agartha.vril.PathPassives.freeSteed(sp)) return;
        VrilData data = Spells.data(player);
        if (!data.spend(dev.agartha.vril.SpellLevels.steedUpkeep(player))) {
            data.setVril(0F);
            Spells.sync(player);
            fade(player);
            return;
        }
        Spells.sync(player);
    }

    /** Sends the steed away in a burst of light; tells {@code exhausted} it ran out of their Vril. */
    private void fade(@Nullable ServerPlayer exhausted) {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        level.sendParticles(AgarthaMagic.SPELL_WARD.get(), getX(), getY() + 0.8, getZ(), 30, 0.5, 0.6, 0.5, 0.05);
        level.playSound(null, blockPosition(), SoundEvents.ALLAY_DEATH, SoundSource.NEUTRAL, 0.8F, 0.6F);
        if (exhausted != null) exhausted.displayClientMessage(Component.translatable("message.agartha.steed.faded"), true);
        ejectPassengers();
        discard();
    }

    // ---- Riding (as a horse, without taming, saddle or inventory) ----

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive() || isVehicle()) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            if (!player.getUUID().equals(owner)) return InteractionResult.PASS;
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player rider ? rider : super.getControllingPassenger();
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        passenger.setYRot(getViewYRot(0.0F));
        passenger.setXRot(getViewXRot(0.0F));
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput) {
        super.tickRidden(controller, riddenInput);
        Vec2 rotation = new Vec2(controller.getXRot() * 0.5F, controller.getYRot());
        setRot(rotation.y, rotation.x);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (isControlledByLocalInstance() && onGround()) {
            if (playerJumpPendingScale > 0.0F && !jumping) executeRidersJump(playerJumpPendingScale, riddenInput);
            playerJumpPendingScale = 0.0F;
        }
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
        float sideways = controller.xxa * 0.5F;
        float forward = controller.zza;
        if (forward <= 0.0F) forward *= 0.25F;
        return new Vec3(sideways, 0.0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player controller) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    private void executeRidersJump(float amount, Vec3 input) {
        Vec3 movement = getDeltaMovement();
        setDeltaMovement(movement.x, getJumpPower(amount), movement.z);
        jumping = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
        if (input.z > 0.0) {
            float sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
            float cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
            setDeltaMovement(getDeltaMovement().add(-0.4F * sin * amount, 0.0, 0.4F * cos * amount));
        }
    }

    @Override
    public void onPlayerJump(int jumpAmount) {
        int charge = Math.max(0, jumpAmount);
        playerJumpPendingScale = charge >= 90 ? 1.0F : 0.4F + 0.4F * charge / 90.0F;
    }

    @Override
    public boolean canJump() {
        return true;
    }

    @Override
    public void handleStartJump(int jumpScale) {
        playSound(SoundEvents.HORSE_JUMP, 0.4F, 1.4F);
    }

    @Override
    public void handleStopJump() {
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        if (passenger instanceof LivingEntity living) living.yBodyRot = yBodyRot;
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VrilSteed>(this, "move", 4, test -> {
            if (!test.isMoving()) return test.setAndContinue(IDLE);
            return test.setAndContinue(test.getAnimatable().isVehicle() ? RUN : WALK);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
