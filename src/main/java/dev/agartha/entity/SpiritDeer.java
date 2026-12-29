package dev.agartha.entity;

import dev.agartha.registry.AgarthaSounds;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import dev.agartha.Agartha;
import dev.agartha.quest.QuestEvents;
import dev.agartha.registry.AgarthaEntities;
import java.util.EnumSet;
import dev.agartha.registry.AgarthaMagic;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import dev.agartha.compat.ValueInput;
import dev.agartha.compat.ValueOutput;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * Spirit deer (design §10, Creature Roster): shy, rare Mistwood wildlife that flees from combat
 * and sprinting players. Fed by hand ({@link #FOOD}: Deepwheat or a Spirit Bloom), a deer trusts
 * that player for a while and leads them to the nearest Vael Wayshrine site ("The Deer's Path",
 * {@link QuestEvents#DEER_LED}), floating over drops, cliffs and water on a trail of light so it
 * never gets stuck on the way. Drops spirit hide and, rarely, a spirit bloom.
 */
public final class SpiritDeer extends PathfinderMob implements GeoEntity {
    /** Structures a deer may lead to. */
    public static final TagKey<Structure> LEADS_TO =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "spirit_deer_leads_to"));
    /** What a deer eats from a player's hand: {@code #agartha:spirit_deer_food}. */
    public static final TagKey<Item> FOOD =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "spirit_deer_food"));
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation GUIDE = RawAnimation.begin().thenLoop("move.guide");
    private static final RawAnimation EAT = RawAnimation.begin().thenPlay("misc.feed");
    private static final RawAnimation RUN = RawAnimation.begin().thenLoop("move.run");
    /** How far (chunks) a deer looks for a site to lead to: about 512 blocks. */
    private static final int SEARCH_CHUNKS = 32;
    /** How long (ticks) a fed deer trusts its feeder before it sets out: 5 minutes. Once it leads,
     *  it keeps leading until it arrives or the player drops far behind. */
    public static final int TRUST_TICKS = 6000;
    /** Floating speed while leading (blocks a tick; a walking player makes about 0.22, sprinting
     *  0.28): fast while the follower keeps close, slower as they fall back, waiting past 10 blocks. */
    public static final double LEAD_SPEED = 0.42, LEAD_SPEED_FAR = 0.24;
    /** How high (blocks) a leading deer floats above the ground or water. */
    private static final double FLOAT_HEIGHT = 0.6;
    /** Natural spawns: one attempt in {@code SPAWN_CHANCE} succeeds, and never within
     *  {@code SPAWN_SPACING} blocks of another deer (they are the only creature in their biomes,
     *  so the spawn weight alone can't make them rare). */
    public static final int SPAWN_CHANCE = 3;
    public static final double SPAWN_SPACING = 48.0;
    /** A leading deer that has not moved half a block in this many ticks turns to light and
     *  passes through what holds it, for at least {@code PHASE_TICKS}. */
    private static final int STUCK_TICKS = 20, PHASE_TICKS = 30;
    /** Whether the deer is passing through blocks (synced: drawn see-through). */
    private static final EntityDataAccessor<Boolean> PHASING =
            SynchedEntityData.defineId(SpiritDeer.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** The site this deer leads to (x, z; y unused), found once, or null if none was near. */
    private @Nullable BlockPos site;
    private boolean siteSearched;
    /** The player who fed this deer, and until when it trusts them (game time). */
    private @Nullable UUID trusted;
    private long trustedUntil;
    /** The player this deer is leading right now, who it never flees from. */
    private @Nullable Player leading;

    public SpiritDeer(EntityType<? extends SpiritDeer> type, Level level) {
        super(type, level);
        this.xpReward = 1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    /**
     * Natural spawns: on solid ground in daylight-bright places, rarely ({@link #SPAWN_CHANCE}),
     * and away from other deer ({@link #SPAWN_SPACING}). Spawn eggs and commands always work.
     */
    public static boolean checkSpawnRules(EntityType<? extends Mob> type, LevelAccessor level, MobSpawnType reason,
            BlockPos pos, RandomSource random) {
        if (!Mob.checkMobSpawnRules(type, level, reason, pos, random)) return false;
        if (MobSpawnType.ignoresLightRequirements(reason)) return true;
        if (level.getRawBrightness(pos, 0) <= 8) return false;
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return true;
        if (random.nextInt(SPAWN_CHANCE) != 0) return false;
        return level.getEntitiesOfClass(SpiritDeer.class, new net.minecraft.world.phys.AABB(pos).inflate(SPAWN_SPACING)).isEmpty();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASING, false);
    }

    /** Whether the deer is passing through blocks, drawn see-through. */
    public boolean isPhasing() {
        return entityData.get(PHASING);
    }

    private void setPhasing(boolean phasing) {
        entityData.set(PHASING, phasing);
        noPhysics = phasing;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PHASING.equals(key)) noPhysics = isPhasing();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.3));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 10.0F, 1.2, 1.3,
                entity -> entity instanceof Player player && !trusts(player)
                        && (player.isSprinting() || isHostileTo(player))));
        goalSelector.addGoal(3, new LeadGoal());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    /** A player who just hurt this deer is not someone to lead. */
    private boolean isHostileTo(Player player) {
        return getLastHurtByMob() == player && tickCount - getLastHurtByMobTimestamp() < 600;
    }

    private boolean trusts(Player player) {
        if (player == leading) return true;
        return trusted != null && trusted.equals(player.getUUID()) && level().getGameTime() < trustedUntil
                && !isHostileTo(player);
    }

    /** Feeding: a deer eats {@link #FOOD} from the hand and trusts the feeder for {@link #TRUST_TICKS}. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(FOOD) || isHostileTo(player)) {
            // Always answer, so a player knows what the deer wants (seeds look much like Deepwheat).
            // Only for an empty hand or something food-like: other items (name tags…) keep working.
            boolean offered = stack.isEmpty() || stack.is(FOOD) || stack.has(net.minecraft.core.component.DataComponents.FOOD)
                    || BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(
                            ResourceLocation.fromNamespaceAndPath(Agartha.MOD_ID, "deepwheat_seeds"));
            if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || !offered) {
                return super.mobInteract(player, hand);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(Component.translatable(isHostileTo(player)
                        ? "message.agartha.spirit_deer.shies" : "message.agartha.spirit_deer.sniffs"), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (level() instanceof ServerLevel level) {
            stack.consume(1, player);
            triggerAnim("feed", "eat");
            // Every feeding looks afresh from where the deer stands now (it may have wandered).
            siteSearched = false;
            trusted = player.getUUID();
            trustedUntil = level.getGameTime() + TRUST_TICKS;
            heal(2.0F);
            getNavigation().stop();
            getLookControl().setLookAt(player, 30.0F, 30.0F);
            playSound(SoundEvents.GOAT_EAT, 1.0F, 1.4F);
            level.sendParticles(ParticleTypes.HEART, getX(), getY() + getBbHeight() + 0.3, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
            if (player instanceof ServerPlayer serverPlayer) {
                // "Follow it" only when it will lead: the same test as LeadGoal.canUse.
                BlockPos target = site(level);
                String message = target == null ? "message.agartha.spirit_deer.fed_no_site"
                        : horizontalDistance(target) < LEAD_FROM ? "message.agartha.spirit_deer.fed_at_site"
                        : "message.agartha.spirit_deer.fed";
                serverPlayer.sendSystemMessage(Component.translatable(message));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Wildlife, not a monster: a deer stays when players go far away, as vanilla animals do. */
    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    /** Deer land softly; a leading deer floats and never falls. */
    @Override
    public boolean causeFallDamage(float fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return AgarthaEntities.SPIRIT_DEER_AMBIENT.get();
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return AgarthaEntities.SPIRIT_DEER_HURT.get();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return AgarthaEntities.SPIRIT_DEER_DEATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueOutput output = new ValueOutput(tag, registryAccess());
        super.addAdditionalSaveData(tag);
        output.storeNullable("trusted", UUIDUtil.CODEC, trusted);
        output.putLong("trusted_until", trustedUntil);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        ValueInput input = new ValueInput(tag, registryAccess());
        super.readAdditionalSaveData(tag);
        trusted = input.read("trusted", UUIDUtil.CODEC).orElse(null);
        trustedUntil = input.getLongOr("trusted_until", 0L);
        // A deer saved mid-lead (floating, perhaps inside a block) lands when loaded.
        setNoGravity(false);
        setPhasing(false);
    }

    private static double surface(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    /** A deer this close (blocks) to its site has nowhere to lead. */
    private static final double LEAD_FROM = 10.0;

    private double horizontalDistance(BlockPos target) {
        double dx = target.getX() + 0.5 - getX(), dz = target.getZ() + 0.5 - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * The nearest site to lead to (a structure lookup, never while generating): searched at each
     * feeding, and once more if the deer was reloaded while it still trusts its feeder.
     */
    private @Nullable BlockPos site(ServerLevel level) {
        if (!siteSearched) {
            siteSearched = true;
            var found = level.findNearestMapStructure(LEADS_TO, blockPosition(), SEARCH_CHUNKS, false);
            site = found == null ? null : new BlockPos(found.getX(), 0, found.getZ());
        }
        return site;
    }

    /**
     * Leads the player who fed it toward the nearest site, floating a little above the ground (or
     * water) so drops, cliffs and rivers don't stop it, and waiting whenever they fall behind.
     * Reports {@link QuestEvents#DEER_LED} when deer and player arrive together.
     */
    private final class LeadGoal extends Goal {
        private @Nullable Player follower;
        private int waiting;
        /** Where the deer was {@link #STUCK_TICKS} ago, ticks since, and phasing ticks left. */
        private @Nullable Vec3 checkpoint;
        private int sinceCheckpoint, phaseLeft;

        LeadGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (!(level() instanceof ServerLevel level) || trusted == null || tickCount % 10 != 0) return false;
            Player player = level.getPlayerByUUID(trusted);
            if (player == null || !trusts(player) || player.isSpectator() || player.distanceTo(SpiritDeer.this) > 16.0) {
                return false;
            }
            BlockPos target = site(level);
            if (target == null || horizontalDistance(target) < LEAD_FROM) return false;
            follower = player;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            // Trust may run out on a long road: a deer that has set out finishes the lead.
            return follower != null && follower.isAlive() && !follower.isSpectator() && !isHostileTo(follower)
                    && waiting < 600 && site != null;
        }

        @Override
        public void start() {
            leading = follower;
            waiting = 0;
            checkpoint = null;
            sinceCheckpoint = 0;
            phaseLeft = 0;
            getNavigation().stop();
            setNoGravity(true);
        }

        @Override
        public void stop() {
            follower = null;
            leading = null;
            if (isPhasing()) {
                setPhasing(false);
                // Never leave the deer inside a block: lift it onto the surface above.
                if (!level().noCollision(SpiritDeer.this) && level() instanceof ServerLevel level) {
                    setPos(getX(), surface(level, getX(), getZ()) + 0.1, getZ());
                }
            }
            setNoGravity(false);
            resetFallDistance();
            setDeltaMovement(getDeltaMovement().multiply(0.3, 1.0, 0.3));
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (follower == null || site == null || !(level() instanceof ServerLevel level)) return;
            if (horizontalDistance(site) < 6.0) {
                if (follower.distanceTo(SpiritDeer.this) < 16.0 && follower instanceof ServerPlayer player) {
                    QuestEvents.fire(player, QuestEvents.DEER_LED);
                }
                trusted = null;
                follower = null;
                return;
            }
            setXxa(0);
            setZza(0);
            setSpeed(0);
            double behind = follower.distanceTo(SpiritDeer.this);
            Vec3 toward = new Vec3(site.getX() + 0.5 - getX(), 0, site.getZ() + 0.5 - getZ()).normalize();
            double speed = behind < 6.0 ? LEAD_SPEED : LEAD_SPEED_FAR;
            if (behind > 10.0) {
                // Hover and look back until the player catches up.
                speed = 0.0;
                getLookControl().setLookAt(follower, 30.0F, 30.0F);
                waiting++;
            } else {
                waiting = 0;
                float yaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0F;
                setYRot(Mth.rotLerp(0.3F, getYRot(), yaw));
                yBodyRot = yHeadRot = getYRot();
            }
            // Float at a steady height over whatever is below and just ahead (ground or water).
            double aheadX = getX() + toward.x * 2.0, aheadZ = getZ() + toward.z * 2.0;
            double ground = Math.max(surface(level, getX(), getZ()), surface(level, aheadX, aheadZ));
            double rise = Math.clamp((ground + FLOAT_HEIGHT - getY()) * 0.25, -0.25, 0.35);
            if (horizontalCollision && speed > 0) rise = 0.35;
            setDeltaMovement(toward.x * speed, rise, toward.z * speed);
            resetFallDistance();
            unstick(level, speed > 0);
            if (tickCount % 3 == 0) {
                level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.2, getZ(), 1, 0.25, 0.1, 0.25, 0.0);
            }
        }

        /**
         * Caught under an overhang or in a crevice (moving, but not half a block in a second), the
         * deer turns to light and passes through for {@link #PHASE_TICKS}, until it is clear.
         */
        private void unstick(ServerLevel level, boolean moving) {
            if (isPhasing()) {
                if (--phaseLeft <= 0 && level.noCollision(SpiritDeer.this)) {
                    setPhasing(false);
                    checkpoint = null;
                }
                return;
            }
            if (!moving) {
                checkpoint = null;
                return;
            }
            if (checkpoint == null) {
                checkpoint = position();
                sinceCheckpoint = 0;
                return;
            }
            if (++sinceCheckpoint < STUCK_TICKS) return;
            double dx = getX() - checkpoint.x, dz = getZ() - checkpoint.z;
            if (dx * dx + dz * dz < 0.25) {
                setPhasing(true);
                phaseLeft = PHASE_TICKS;
                level.sendParticles(AgarthaMagic.SPELL_LIGHT.get(), getX(), getY() + 0.7, getZ(), 12, 0.4, 0.5, 0.4, 0.02);
                playSound(AgarthaSounds.cue("entity.spirit_deer.phase"), 0.8F, 1F);
            }
            checkpoint = position();
            sinceCheckpoint = 0;
        }
    }

    // ---- GeckoLib ----

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<SpiritDeer>(this, "move", 4, test -> {
            if (isNoGravity()) return test.setAndContinue(GUIDE);
            if (!test.isMoving()) return test.setAndContinue(IDLE);
            return test.setAndContinue(test.getAnimatable().getDeltaMovement().horizontalDistanceSqr() > 0.02 ? RUN : WALK);
        }));
        controllers.add(new AnimationController<SpiritDeer>(this, "feed", 2, test -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("eat", EAT));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
