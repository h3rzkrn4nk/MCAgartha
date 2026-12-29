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
 * The Vril Steed (design §8): a bound spirit called with {@code Self · Steed} (Wayfarer tier 2).
 * Only its summoner rides it. It draws {@link VrilBalance#STEED_UPKEEP_PER_SECOND} Vril a second
 * from them and fades when that runs dry, when they go too far, leave or die, or when they cast
 * the spell again. It is never saved: a new cast calls a new steed, so it can't be lost.
 */
public final class VrilSteed extends PathfinderMob implements PlayerRideableJumping, GeoEntity {
    /** The least time between two hoofbeats. */
    private static final int STEP_TICKS = 6;
    private int lastStep;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("move.run");

    private static final RawAnimation LEAP = RawAnimation.begin().thenPlayAndHold("move.leap");
    private static final RawAnimation WATER = RawAnimation.begin().thenLoop("move.water");

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID owner;
    /** Steed 5: it runs on water as on the ground. Synced, because the rider's client moves it. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> WATER_WALKER =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    /** The form the Binding gave it: 0 stag, 1 cat, 2 serpent (synced for the model and animation rig). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> FORM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    /** Ticks left of the stag's Antler Charge (synced: the rider's client drives it). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> CHARGE =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.INT);
    /** The serpent is diving: water no longer holds it up (synced, so the server's move check agrees). */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DIVING =
            net.minecraft.network.syncher.SynchedEntityData.defineId(VrilSteed.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    /** The rider's dive keys on their own client: +1 rise (jump), -1 sink (Agartha Action), 0 hold depth. */
    public static int clientDiveInput;
    private final java.util.Set<UUID> chargeHits = new java.util.HashSet<>();
    private int airTicks;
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
        if (form == dev.agartha.vril.RitualResults.SERPENT) {
            var speed = steed.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(speed.getBaseValue() * VrilBalance.SERPENT_LAND_SPEED);
        }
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
        level.playSound(null, steed.blockPosition(), dev.agartha.registry.AgarthaSounds.voice("vril_steed", "summon"), SoundSource.NEUTRAL, 1.0F, 1.0F);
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
        builder.define(CHARGE, 0);
        builder.define(DIVING, false);
    }

    public int form() {
        return entityData.get(FORM);
    }

    public boolean diving() {
        return entityData.get(DIVING);
    }

    public int charge() {
        return entityData.get(CHARGE);
    }

    /** Tiger: it claws its way up any wall it runs into. */
    @Override
    public boolean onClimbable() {
        return form() == dev.agartha.vril.RitualResults.CAT && isVehicle() && horizontalCollision || super.onClimbable();
    }

    public boolean walksOnWater() {
        return entityData.get(WATER_WALKER);
    }

    /** Steed 5: water holds it up like ground. */
    @Override
    public boolean canStandOnFluid(net.minecraft.world.level.material.FluidState fluid) {
        return walksOnWater() && !diving() && fluid.is(net.minecraft.tags.FluidTags.WATER);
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
        if (walksOnWater() && isInWater() && !diving()) {
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x, Math.max(m.y, 0.12), m.z);
            if (level().getFluidState(blockPosition().above()).isEmpty()) jumping = false;
        }
        if (level() instanceof ServerLevel server) {
            // A steed loaded with its rider (who logged out riding it) has no summoner: it fades at once.
            if (owner == null || tickCount % 20 == 0) upkeep(server);
            abilityTick(server);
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
        if (diving() && isInWater() && isVehicle() && isControlledByLocalInstance()) {
            swim(input);
            return;
        }
        super.travel(input);
        Vec3 motion = getDeltaMovement();
        if (form() == dev.agartha.vril.RitualResults.STAG && isVehicle() && !onGround() && !isInWater()
                && (jumping || fallDistance > 1.0)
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
        // Serpent under water: its rider breathes and sees, and the dive draws more Vril.
        boolean under = diving() && isUnderWater();
        if (under) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WATER_BREATHING, 60, 0, true, false));
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.NIGHT_VISION, 260, 0, true, false));
        }
        if (player.getAbilities().instabuild) return;
        if (under && !Spells.data(player).spend(VrilBalance.SERPENT_DIVE_PER_SECOND)) {
            entityData.set(DIVING, false);
        }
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
        level.playSound(null, blockPosition(), dev.agartha.registry.AgarthaSounds.voice("vril_steed", "dismiss"), SoundSource.NEUTRAL, 0.8F, 1.0F);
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
        // Stag: the Antler Charge drives it straight on at a gallop no horse could hold.
        if (isControlledByLocalInstance() && charge() > 0) {
            Vec3 ahead = Vec3.directionFromRotation(0, getYRot()).scale(VrilBalance.STAG_CHARGE_SPEED);
            setDeltaMovement(ahead.x, getDeltaMovement().y, ahead.z);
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
        int form = form();
        // Serpent: out of the water it breaches, half again as high.
        boolean breach = form == dev.agartha.vril.RitualResults.SERPENT && level().getFluidState(
                net.minecraft.core.BlockPos.containing(getX(), getY() - 0.1, getZ())).is(net.minecraft.tags.FluidTags.WATER);
        float up = getJumpPower(amount) * (breach ? VrilBalance.SERPENT_BREACH_JUMP : 1F);
        // Tiger: a pounce, long and low.
        if (form == dev.agartha.vril.RitualResults.CAT) up *= 0.85F;
        setDeltaMovement(movement.x, up, movement.z);
        jumping = true;
        net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
        if (input.z > 0.0) {
            float sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
            float cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
            double push = form == dev.agartha.vril.RitualResults.CAT ? VrilBalance.TIGER_POUNCE_FORWARD : 0.4;
            setDeltaMovement(getDeltaMovement().add(-push * sin * amount, 0.0, push * cos * amount));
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
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return dev.agartha.registry.AgarthaSounds.voice("vril_steed", "ambient");
    }

    @Override
    public int getAmbientSoundInterval() {
        return 500;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return dev.agartha.registry.AgarthaSounds.voice("vril_steed", "hurt");
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return dev.agartha.registry.AgarthaSounds.voice("vril_steed", "death");
    }

    /** At a steed's speed the usual step for every block covered runs together, so hooves keep to a gallop. */
    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (tickCount - lastStep < STEP_TICKS && tickCount >= lastStep) return;
        lastStep = tickCount;
        playSound(dev.agartha.registry.AgarthaSounds.voice("vril_steed", "step"), 0.35F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public void handleStartJump(int jumpScale) {
        playSound(dev.agartha.registry.AgarthaSounds.voice("vril_steed", "jump"), 0.6F, 1.0F);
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

    // ---- Each form's own move (the Agartha Action key) ----

    /** The cooldown every form's move shares in the rider's Vril data (shown on the HUD). */
    public static final net.minecraft.resources.ResourceLocation ABILITY =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("agartha", "steed_ability");

    /**
     * The rider pressed the Agartha Action key: the stag charges, the tiger roars, the serpent dives
     * (on or in water). Each costs Vril and shares one cooldown. Server side.
     */
    public void action(ServerPlayer rider) {
        if (!(level() instanceof ServerLevel level) || getControllingPassenger() != rider
                || !rider.getUUID().equals(owner)) return;
        int form = form();
        boolean water = isInWater() || walksOnWater() && level.getFluidState(
                net.minecraft.core.BlockPos.containing(getX(), getY() - 0.1, getZ())).is(net.minecraft.tags.FluidTags.WATER);
        if (form == dev.agartha.vril.RitualResults.SERPENT && (diving() || !water)) return;
        if (form == dev.agartha.vril.RitualResults.STAG && charge() > 0) return;
        VrilData data = Spells.data(rider);
        long now = level.getGameTime();
        if (data.cooldownUntil(ABILITY) > now) return;
        if (!rider.getAbilities().instabuild && !data.spend(VrilBalance.STEED_ABILITY_COST[form])) {
            rider.displayClientMessage(Component.translatable("message.agartha.steed.no_vril"), true);
            return;
        }
        data.setCooldownUntil(ABILITY, now + VrilBalance.STEED_ABILITY_COOLDOWN[form]);
        Spells.sync(rider);
        switch (form) {
            case dev.agartha.vril.RitualResults.CAT -> roar(level, rider);
            case dev.agartha.vril.RitualResults.SERPENT -> {
                entityData.set(DIVING, true);
                level.playSound(null, blockPosition(), dev.agartha.registry.AgarthaSounds.voice("vril_steed", "dive"), SoundSource.NEUTRAL, 1F, 1F);
                level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.5, getZ(), 30, 0.8, 0.2, 0.8, 0.1);
            }
            default -> {
                entityData.set(CHARGE, VrilBalance.STAG_CHARGE_TICKS);
                chargeHits.clear();
                level.playSound(null, blockPosition(), dev.agartha.registry.AgarthaSounds.voice("vril_steed", "charge"), SoundSource.NEUTRAL, 1F, 1F);
            }
        }
    }

    private void abilityTick(ServerLevel level) {
        if (!(getControllingPassenger() instanceof ServerPlayer rider)) {
            entityData.set(CHARGE, 0);
            entityData.set(DIVING, false);
            return;
        }
        int charge = charge();
        if (charge > 0) {
            entityData.set(CHARGE, charge - 1);
            if (charge % 3 == 0) level.sendParticles(AgarthaMagic.SPELL_WARD.get(), getX(), getY() + 1.4, getZ(),
                    6, 0.5, 0.3, 0.5, 0.02);
            for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.6),
                    e -> e != rider && e != this && dev.agartha.item.AbilityWeaponItem.hostile(rider, e)
                            && !chargeHits.contains(e.getUUID()))) {
                chargeHits.add(hit.getUUID());
                hit.hurt(damageSources().playerAttack(rider), VrilBalance.STAG_CHARGE_DAMAGE);
                Vec3 away = hit.position().subtract(position());
                hit.knockback(1.2, -away.x, -away.z);
            }
        }
        if (diving() && !isInWater()) entityData.set(DIVING, false);
        // Tiger: a pounce that lands beside a foe strikes it.
        if (form() == dev.agartha.vril.RitualResults.CAT) {
            if (!onGround()) airTicks++;
            else {
                if (airTicks >= 8) pounce(level, rider);
                airTicks = 0;
            }
        }
    }

    private void pounce(ServerLevel level, ServerPlayer rider) {
        for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(VrilBalance.TIGER_POUNCE_REACH),
                e -> e != rider && e != this && dev.agartha.item.AbilityWeaponItem.hostile(rider, e))) {
            if (hit.hurt(damageSources().playerAttack(rider), VrilBalance.TIGER_POUNCE_DAMAGE)) {
                hit.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 1), rider);
                level.sendParticles(ParticleTypes.CRIT, hit.getX(), hit.getY(0.6), hit.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
            }
        }
    }

    private void roar(ServerLevel level, ServerPlayer rider) {
        Vec3 from = position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(VrilBalance.TIGER_ROAR_RADIUS),
                e -> e != this && dev.agartha.item.AbilityWeaponItem.hostile(rider, e)
                        && e.distanceTo(this) <= VrilBalance.TIGER_ROAR_RADIUS)) {
            if (dev.agartha.item.AbilityWeaponItem.boss(e)) continue;
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(AgarthaMagic.FEAR, VrilBalance.TIGER_ROAR_TICKS, 0), rider);
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WEAKNESS, VrilBalance.TIGER_ROAR_TICKS, 0), rider);
            e.getPersistentData().putDouble(dev.agartha.vril.GlyphEvents.FEAR_X, from.x);
            e.getPersistentData().putDouble(dev.agartha.vril.GlyphEvents.FEAR_Y, from.y);
            e.getPersistentData().putDouble(dev.agartha.vril.GlyphEvents.FEAR_Z, from.z);
            if (e instanceof net.minecraft.world.entity.Mob mob) mob.setTarget(null);
        }
        level.playSound(null, blockPosition(), dev.agartha.registry.AgarthaSounds.voice("vril_steed", "roar"), SoundSource.NEUTRAL, 1.2F, 1F);
        level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
    }

    /** Serpent under water: it swims where the rider looks; jump rises, the Agartha Action key sinks. */
    private void swim(Vec3 input) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        Vec3 side = new Vec3(ahead.z, 0, -ahead.x);
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.9;
        Vec3 move = ahead.scale(input.z * speed).add(side.scale(input.x * speed * 0.5))
                .add(0, clientDiveInput * 0.18, 0);
        setDeltaMovement(getDeltaMovement().scale(0.5).add(move.scale(0.5)));
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<VrilSteed>(this, "move", 4, test -> {
            boolean water = isInWater() || (walksOnWater() && level().getFluidState(
                    net.minecraft.core.BlockPos.containing(getX(), getY() - 0.1, getZ()))
                    .is(net.minecraft.tags.FluidTags.WATER));
            if (!onGround() && !water) return test.setAndContinue(LEAP);
            if (!test.isMoving()) return test.setAndContinue(IDLE);
            if (water) return test.setAndContinue(WATER);
            return test.setAndContinue(isVehicle() ? RUN : WALK);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
